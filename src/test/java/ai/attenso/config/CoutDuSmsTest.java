package ai.attenso.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le coût d'un SMS, et sa prose, disent la même chose.
 *
 * <p>Octopush a deux tarifs — 6,1 centimes en pack prépayé, 4,5 en abonnement —
 * et c'est le contrat en cours qui décide lequel vaut. La valeur portait
 * 4,5 alors que le dossier recommande de DÉMARRER en prépayé : le coût était
 * sous-estimé de 35 %, et la marge affichée par la vue Mesure plus belle que la
 * vraie. Personne ne l'avait vu, parce que le commentaire était juste — il
 * disait bien « le tarif d'abonnement » — mais que personne n'avait relié cette
 * phrase au contrat réellement souscrit.
 *
 * <p>Cette garde ne sait pas quel contrat tu as signé, et ne peut pas le
 * savoir. Elle garde la seule chose qui soit vérifiable ici : que le chiffre
 * déclaré « EN VIGUEUR » dans le commentaire soit bien celui que porte la
 * propriété. Changer l'un sans l'autre la fait rougir.
 */
class CoutDuSmsTest {

	private static final Path REGLAGES = Path.of("src/main/resources/application.properties");

	@Test
	@DisplayName("la valeur du coût est celle que son commentaire déclare en vigueur")
	void laValeurSuitSaProse() throws Exception {
		String fichier = Files.readString(REGLAGES, StandardCharsets.UTF_8);

		Matcher declare = Pattern.compile("^# EN VIGUEUR : ([0-9.]+)$", Pattern.MULTILINE)
				.matcher(fichier);
		assertThat(declare.find())
				.as("aucune ligne « # EN VIGUEUR : » : le commentaire ne dit plus quel "
						+ "tarif s'applique, et la valeur redevient invérifiable")
				.isTrue();

		Matcher valeur = Pattern.compile(
				"^attenso\\.sms\\.cout-centimes-par-segment=([0-9.]+)$", Pattern.MULTILINE)
				.matcher(fichier);
		assertThat(valeur.find()).as("le coût du SMS est absent du fichier").isTrue();

		assertThat(valeur.group(1))
				.as("la propriété porte %s alors que son commentaire déclare %s en "
						+ "vigueur : l'un des deux a changé sans l'autre, et c'est la "
						+ "marge affichée qui ment", valeur.group(1), declare.group(1))
				.isEqualTo(declare.group(1));
	}
}
