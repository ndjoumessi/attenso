package ai.attenso.amorce;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La migration qui porte la grâce des trois démonstrations à trente minutes.
 *
 * <p>Elle corrige des lignes EXISTANTES, donc rien dans une base de test ne
 * peut la mettre en défaut : un test d'intégration n'a aucune démonstration
 * d'avant à rattraper. Ce qui se vérifie, c'est ce qu'elle VISE — et ce
 * qu'elle ne vise pas.
 *
 * <p>La garde lit l'ORDRE seul, commentaires retirés. Le commentaire de la
 * migration nomme {@code demo-essai} et {@code demo%} pour expliquer pourquoi
 * ils sont exclus : juger le fichier entier la rendrait rouge sur sa propre
 * explication. Même parade que celle appliquée aux gardes qui comptaient une
 * ligne d'{@code import} pour un usage.
 */
class GraceDemonstrationMigreeTest {

	private static final Path MIGRATION =
			Path.of("src/main/resources/db/migration/V25__grace_demonstration.sql");

	/** L'ordre SQL seul : du premier {@code UPDATE} à la fin du fichier. */
	private static String ordre() throws Exception {
		String fichier = Files.readString(MIGRATION, StandardCharsets.UTF_8);
		int debut = fichier.indexOf("UPDATE tenant");
		assertThat(debut)
				.as("la migration ne porte plus d'UPDATE : elle a été renommée ou "
						+ "réécrite sans que cette garde le sache")
				.isNotNegative();
		return fichier.substring(debut);
	}

	@Test
	@DisplayName("elle nomme exactement les démonstrations connues, ni une de plus ni une de moins")
	void nommeExactementLesDemonstrationsConnues() throws Exception {
		List<String> nommes = new ArrayList<>();
		Matcher slug = Pattern.compile("'([a-z][a-z0-9-]*)'").matcher(ordre());
		while (slug.find()) {
			nommes.add(slug.group(1));
		}

		// Une de plus serait une vraie clinique à qui on donne une demi-heure de
		// grâce — « demo-essai » existe en production et est une vraie
		// inscription. Une de moins serait une démonstration qui garde la ligne
		// « appelé » deux minutes.
		assertThat(nommes).containsExactlyInAnyOrderElementsOf(
				RejeuDemonstration.SLUGS_DE_DEMONSTRATION);
	}

	@Test
	@DisplayName("elle pose trente minutes, et jamais par préfixe")
	void poseTrenteMinutesEtJamaisParPrefixe() throws Exception {
		String ordre = ordre();

		// 1800 en clair, et non la constante : citer
		// RejeuDemonstration.GRACE_DEMONSTRATION_SECONDES rendrait cette garde
		// verte au moment même où quelqu'un la ramènerait à 180.
		assertThat(ordre).as("la grâce posée").contains("delai_grace_secondes = 1800");
		// Un LIKE 'demo%' attraperait « demo-essai ». La liste est close, et
		// c'est tout l'objet de la garde précédente.
		assertThat(ordre).as("jamais par préfixe").doesNotContainIgnoringCase("like");
	}
}
