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
 * La migration qui porte la grâce des trois démonstrations.
 *
 * <p>Elle corrige des lignes EXISTANTES, donc rien dans une base de test ne
 * peut la mettre en défaut : un test d'intégration n'a aucune démonstration
 * d'avant à rattraper. Ce qui se vérifie, c'est ce qu'elle VISE — et ce
 * qu'elle ne vise pas.
 *
 * <p><strong>Elle juge la DERNIÈRE migration de cette intention, nommée
 * ci-dessous.</strong> {@code V25} avait posé 1800 s en croyant allonger
 * depuis 180 ; les démonstrations portaient 3600 s, et {@code V26} les remet.
 * {@code V25} n'est plus gardée et c'est voulu : une migration déjà appliquée
 * en production ne se modifie pas, donc la garder n'empêcherait plus rien. Ce
 * qui doit être gardé est la valeur que la prochaine base recevra. Le jour où
 * une {@code V27} reprendra cette colonne, c'est {@link #MIGRATION} qu'il
 * faudra déplacer — une ligne, et cette garde suit.
 *
 * <p>La garde lit l'ORDRE seul, commentaires retirés. Le commentaire de la
 * migration nomme {@code demo-essai}, {@code demo%} et la valeur d'avant pour
 * expliquer d'où elle vient : juger le fichier entier la rendrait rouge sur sa
 * propre explication. Même parade que celle appliquée aux gardes qui
 * comptaient une ligne d'{@code import} pour un usage.
 */
class GraceDemonstrationMigreeTest {

	private static final Path MIGRATION = Path.of(
			"src/main/resources/db/migration/V26__grace_demonstration_une_heure.sql");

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

		// Une de plus serait une vraie clinique à qui on donne une heure de
		// grâce — « demo-essai » existe en production et est une vraie
		// inscription. Une de moins serait une démonstration restée à la valeur
		// que V25 avait posée par erreur.
		assertThat(nommes).containsExactlyInAnyOrderElementsOf(
				RejeuDemonstration.SLUGS_DE_DEMONSTRATION);
	}

	@Test
	@DisplayName("elle pose une heure, et jamais par préfixe")
	void poseUneHeureEtJamaisParPrefixe() throws Exception {
		String ordre = ordre();

		// 3600 en clair, et non la constante : citer
		// RejeuDemonstration.GRACE_DEMONSTRATION_SECONDES rendrait cette garde
		// verte au moment même où quelqu'un la rabaisserait.
		assertThat(ordre).as("la grâce posée").contains("delai_grace_secondes = 3600");
		// Un LIKE 'demo%' attraperait « demo-essai ». La liste est close, et
		// c'est tout l'objet de la garde précédente.
		assertThat(ordre).as("jamais par préfixe").doesNotContainIgnoringCase("like");
	}
}
