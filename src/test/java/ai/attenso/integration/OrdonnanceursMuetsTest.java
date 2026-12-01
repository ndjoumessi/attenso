package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tout ordonnanceur réglable est repoussé à l'infini pendant les tests.
 *
 * <p><strong>Pourquoi cette garde existe, et ce qu'elle a coûté.</strong>
 * {@code attenso.supervision.periode} avait été oubliée du socle, alors que ses
 * deux sœurs de même forme y étaient. {@code Surveillance.controler()}
 * interroge {@code notification} et {@code ticket} — deux des six tables que
 * {@code viderLesTables} tronque. Toutes les soixante secondes, elle prenait un
 * verrou partagé pendant qu'un TRUNCATE demandait l'exclusif sur les six :
 * « deadlock detected ». Deux CI rouges en une heure le 2026-12-01, sur deux
 * PR et deux classes de tests différentes, aucune n'ayant de rapport avec le
 * code modifié.
 *
 * <p>Le coût réel n'est pas le temps perdu : c'est qu'une CI qui rougit sans
 * raison use la confiance qu'on lui porte, et qu'on finit par relancer sans
 * regarder. C'est ainsi qu'un vrai échec passe pour un hoquet.
 *
 * <p>Bornée aux ordonnanceurs RÉGLABLES. {@code DiffusionFile} bat toutes les
 * 25 secondes avec un délai écrit en dur : il ne touche aucune table — son
 * battement est purement en mémoire — et rien ne permettrait de le neutraliser
 * sans modifier le code de production.
 */
class OrdonnanceursMuetsTest {

	private static final Path SOCLE =
			Path.of("src/test/java/ai/attenso/integration/SocleIntegration.java");

	/**
	 * `@Scheduled(fixedDelayString = "${x}")` et `@Scheduled(cron = "${x}")`.
	 *
	 * <p>Le préfixe est facultatif, et ce n'est pas du zèle : une annotation
	 * pleinement qualifiée — `@org.springframework.scheduling.annotation
	 * .Scheduled(` — échappait au motif collé `@Scheduled(`. La mutation
	 * « un NOUVEL ordonnanceur apparaît » restait VERTE, c'est-à-dire que la
	 * garde ne gardait pas ce pour quoi elle existe.
	 */
	private static final Pattern REGLABLE = Pattern.compile(
			"@(?:[\\w.]*\\.)?Scheduled\\((?:fixedDelayString|cron)\\s*=\\s*\"\\$\\{([a-z0-9.-]+)");

	@Test
	@DisplayName("chaque ordonnanceur réglable est neutralisé par le socle")
	void chaqueOrdonnanceurEstNeutralise() throws IOException {
		String socle = Files.readString(SOCLE, StandardCharsets.UTF_8);
		List<String> trouves = new ArrayList<>();
		List<String> oublies = new ArrayList<>();

		try (Stream<Path> sources = Files.walk(Path.of("src/main/java"))) {
			for (Path source : sources.filter(f -> f.toString().endsWith(".java")).toList()) {
				Matcher m = REGLABLE.matcher(Files.readString(source, StandardCharsets.UTF_8));
				while (m.find()) {
					String propriete = m.group(1);
					trouves.add(propriete);
					if (!socle.contains("registre.add(\"" + propriete + "\"")) {
						oublies.add(propriete + "  (" + source.getFileName() + ")");
					}
				}
			}
		}

		assertThat(trouves)
				.as("aucun ordonnanceur réglable trouvé : le motif est cassé, et la "
						+ "garde passerait sur un projet qui n'en neutralise aucun")
				.isNotEmpty();
		assertThat(oublies)
				.as("ces ordonnanceurs tourneront PENDANT les tests d'intégration. "
						+ "S'ils touchent une table que `viderLesTables` tronque, le "
						+ "TRUNCATE entrera en blocage mortel avec eux")
				.isEmpty();
	}
}
