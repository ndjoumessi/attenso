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
 * Le bloc « éditeur » nomme les variables qu'on pose vraiment.
 *
 * <p>Deux lignes divergeaient : {@code forme-juridique} était adossée à
 * {@code ATTENSO_EDITEUR_FORME} et {@code directeur-publication} à
 * {@code ATTENSO_EDITEUR_DIRECTEUR}, alors que la production porte les noms
 * longs. Rien n'a cassé — la liaison souple de Spring mappe
 * {@code ATTENSO_EDITEUR_FORME_JURIDIQUE} sur la propriété sans passer par le
 * substituant, et les variables d'environnement priment sur ce fichier. C'est
 * précisément ce qui rend la divergence coûteuse : elle ne se voit PAS. Elle
 * s'est payée en relecture, le jour où il a fallu savoir pourquoi la
 * production affichait une forme juridique qu'aucune variable nommée ici ne
 * semblait alimenter.
 *
 * <p>Bornée au bloc « éditeur », délibérément. Ailleurs les noms divergent
 * pour de bonnes raisons — {@code attenso.paiement.cle} se pose par
 * {@code ATTENSO_STRIPE_CLE}, qui dit le prestataire — et une garde élargie
 * rougirait sur du code juste.
 */
class NomsDesVariablesEditeurTest {

	private static final Pattern LIGNE = Pattern.compile(
			"^attenso\\.editeur\\.([a-z-]+)=\\$\\{([A-Z_]+):}$", Pattern.MULTILINE);

	@Test
	@DisplayName("chaque propriété de l'éditeur cite la variable de son propre nom")
	void chaqueProprieteCiteSaVariable() throws Exception {
		String fichier = Files.readString(
				Path.of("src/main/resources/application.properties"),
				StandardCharsets.UTF_8);
		Matcher m = LIGNE.matcher(fichier);

		List<String> ecarts = new ArrayList<>();
		int lues = 0;
		while (m.find()) {
			lues++;
			String attendue = "ATTENSO_EDITEUR_"
					+ m.group(1).toUpperCase().replace('-', '_');
			if (!attendue.equals(m.group(2))) {
				ecarts.add(m.group(0) + " — attendu " + attendue);
			}
		}

		assertThat(lues)
				.as("aucune ligne « attenso.editeur.* » lue : le motif est cassé, "
						+ "et la garde passerait sur un fichier vide")
				.isEqualTo(12);
		assertThat(ecarts)
				.as("une propriété de l'éditeur cite une variable d'un autre nom : "
						+ "la liaison souple de Spring le rattrape en silence, donc "
						+ "le fichier ment sans que rien ne casse")
				.isEmpty();
	}
}
