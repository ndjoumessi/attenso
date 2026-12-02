package ai.attenso.amorce;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.support.CronExpression;

/**
 * L'heure du rejeu quotidien, et la seule exigence qui compte.
 *
 * <p>Le rejeu EFFACE la file avant de la ressemer. Réglé à 10 h, il la ferait
 * disparaître sous les yeux d'un prospect en train de regarder la
 * démonstration : pendant un instant, la salle d'attente serait vide et
 * l'écran Mesure dirait {@code NON_MESURE} — exactement ce qu'il existe pour
 * corriger.
 *
 * <p>Cette garde lit la valeur EFFECTIVE, celle d'{@code application.properties},
 * et non le défaut de l'annotation : c'est la propriété qui gagne quand les
 * deux divergent. Même méthode que {@code VeilleCleBrevoTest}, pour la même
 * raison — garder la FRÉQUENCE et l'HEURE, pas l'orthographe du cron.
 */
class HeureDuRejeuTest {

	private static final Path PROPRIETES = Path.of("src/main/resources/application.properties");

	/** Première heure où une clinique peut recevoir : les plages du semis ouvrent à 9 h. */
	private static final int HEURE_OUVERTURE = 9;

	private static CronExpression cronDuRejeu() throws IOException {
		Matcher m = Pattern.compile(
				"^attenso\\.amorce\\.cron-rejeu=\\$\\{[A-Z_]+:([^}]+)}$", Pattern.MULTILINE)
				.matcher(Files.readString(PROPRIETES, StandardCharsets.UTF_8));
		assertThat(m.find())
				.as("aucune ligne « attenso.amorce.cron-rejeu » lue dans %s : le motif "
						+ "est cassé, ou la propriété a disparu — et cette garde "
						+ "passerait alors sur n'importe quelle heure", PROPRIETES)
				.isTrue();
		return CronExpression.parse(m.group(1));
	}

	@Test
	@DisplayName("le rejeu tombe la nuit, bien avant l'ouverture")
	void avantLOuverture() throws IOException {
		// Un vendredi quelconque, pour ne rien devoir au jour de la semaine.
		LocalDateTime prochain = cronDuRejeu().next(LocalDateTime.of(2027, 1, 1, 0, 0));
		assertThat(prochain).as("le cron ne se déclenche jamais").isNotNull();
		assertThat(prochain.getHour())
				.as("rejouer à %d h viderait la file sous les yeux d'un prospect",
						prochain.getHour())
				.isLessThan(HEURE_OUVERTURE);
	}

	@Test
	@DisplayName("le rejeu tombe CHAQUE nuit : une démonstration vieille d'un jour est déjà vide")
	void chaqueNuit() throws IOException {
		// La fréquence est la raison d'être de la tâche : le semis est relatif à
		// `LocalDate.now()`, donc une démonstration non rejouée cette nuit montre
		// la journée d'hier. Un cron hebdomadaire laisserait six jours de salle
		// vide — six septièmes du défaut mesuré le 2026-12-02.
		CronExpression cron = cronDuRejeu();
		LocalDateTime premier = cron.next(LocalDateTime.of(2027, 1, 1, 0, 0));
		LocalDateTime second = cron.next(premier);
		assertThat(second.toLocalDate()).as("deux déclenchements consécutifs")
				.isEqualTo(premier.toLocalDate().plusDays(1));
		assertThat(second.toLocalTime()).isEqualTo(premier.toLocalTime());
	}

	/**
	 * Le défaut de l'annotation et celui de la propriété doivent dire la même
	 * heure.
	 *
	 * <p>Deux défauts qui divergent, c'est une documentation qui ment : le
	 * javadoc de la tâche annonce 3 h 45, et un lecteur qui le croit se tromperait
	 * si la propriété disait autre chose. Et le jour où la ligne
	 * d'{@code application.properties} serait retirée, l'heure changerait sans
	 * qu'aucune garde ne bouge.
	 */
	@Test
	@DisplayName("les deux défauts, annotation et propriété, disent la même heure")
	void lesDeuxDefautsConcordent() throws IOException {
		Path source = Path.of("src/main/java/ai/attenso/amorce/TacheRejeuDemonstration.java");
		Matcher m = Pattern.compile(
				"@Scheduled\\(cron = \"\\$\\{attenso\\.amorce\\.cron-rejeu:([^}]+)}\"\\)")
				.matcher(Files.readString(source, StandardCharsets.UTF_8));
		assertThat(m.find()).as("aucun @Scheduled lu dans %s", source).isTrue();
		String dansLaPropriete = Pattern.compile(
				"^attenso\\.amorce\\.cron-rejeu=\\$\\{[A-Z_]+:([^}]+)}$", Pattern.MULTILINE)
				.matcher(Files.readString(PROPRIETES, StandardCharsets.UTF_8))
				.results().map(r -> r.group(1)).findFirst().orElse(null);
		assertThat(m.group(1)).isEqualTo(dansLaPropriete);
	}
}
