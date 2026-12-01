package ai.attenso.config;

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
 * Les COMMUTATEURS : les réglages qui choisissent une implémentation.
 *
 * <p>Chacun doit citer la variable qui le pilote. {@code attenso.sms.expediteur}
 * était écrit EN DUR, seul de sa famille, alors que le transport du courriel et
 * le vérificateur HLR citaient tous deux la leur. La bascule fonctionnait quand
 * même — la liaison souple de Spring mappe la variable sur la propriété et fait
 * primer l'environnement sur ce fichier.
 *
 * <p><strong>C'est précisément ce qui la rendait coûteuse : elle marchait, et
 * rien ne la montrait.</strong> Quelqu'un lisant le fichier pour savoir comment
 * basculer le canal n'y trouvait aucune réponse. C'est la même leçon que
 * {@link NomsDesVariablesEditeurTest} a tirée des variables de l'éditeur, sur
 * une autre famille de réglages.
 *
 * <p>Bornée aux commutateurs, délibérément : ailleurs un réglage peut
 * légitimement n'avoir aucune variable — un coût contractuel, par exemple, se
 * change dans le fichier et nulle part ailleurs.
 */
class CommutateursTest {

	/** Les propriétés qui choisissent une implémentation, nommées une par une. */
	private static final List<String> COMMUTATEURS = List.of(
			"attenso.sms.expediteur",
			"attenso.hlr.verificateur",
			"attenso.courriel.transport");

	@Test
	@DisplayName("chaque commutateur cite la variable qui le pilote, avec un défaut")
	void chaqueCommutateurCiteSaVariable() throws Exception {
		String fichier = Files.readString(
				Path.of("src/main/resources/application.properties"),
				StandardCharsets.UTF_8);

		List<String> muets = new ArrayList<>();
		for (String commutateur : COMMUTATEURS) {
			Matcher ligne = Pattern.compile(
					"^" + Pattern.quote(commutateur) + "=(.*)$", Pattern.MULTILINE)
					.matcher(fichier);
			assertThat(ligne.find())
					.as("« %s » est absent du fichier : le motif est cassé, ou le "
							+ "commutateur a été renommé sans que cette garde le sache",
							commutateur)
					.isTrue();
			if (!ligne.group(1).matches("\\$\\{[A-Z_]+:[^}]*}")) {
				muets.add(commutateur + "=" + ligne.group(1));
			}
		}

		assertThat(muets)
				.as("un commutateur écrit en dur se bascule quand même, par la liaison "
						+ "souple de Spring — mais le fichier ne dit plus ce qui le "
						+ "pilote, et c'est invisible")
				.isEmpty();
	}
}
