package ai.attenso.web;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.tenant.Metier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le métier voyage dans les liens, pour que le retour ramène au bon monde.
 *
 * <p>Le défaut : un garagiste sur {@code /garage} cliquait « Se connecter »,
 * puis « ← Attenso », et atterrissait sur le hub. Il avait perdu son monde en
 * deux clics, sur le chemin le plus emprunté d'une page de vente. Même chose
 * depuis les trois pages légales du pied.
 *
 * <p>Ces pages de destination sont les MÊMES pour tous les métiers : rien dans
 * la page ne peut dire d'où l'on vient. C'est donc le lien qui doit le porter,
 * et c'est ce que cette garde vérifie — sur le HTML CONSTRUIT, parce que la
 * propriété est ce qui part au navigateur, pas une façon de l'écrire. Un
 *`metier` oublié entre {@code PageDeMetier}, {@code Entete} et
 * {@code BandeLegale} ne casse rien : le lien part simplement nu.
 */
class RetourDuMetierTest {

	private static final Path CONSTRUIT = Path.of("src/main/resources/static/app");

	/**
	 * Les adresses publiques servies à l'identique à tous les métiers.
	 *
	 * <p>Elles seules ont besoin du paramètre. Une page de métier n'en a pas
	 * besoin pour pointer l'autre vitrine : son adresse dit déjà le monde.
	 */
	private static final List<String> COMMUNES = List.of(
			"/connexion", "/inscription", "/mentions-legales", "/cgv", "/confidentialite");

	private static String page(String nom) throws Exception {
		return Files.readString(CONSTRUIT.resolve(nom), StandardCharsets.UTF_8);
	}

	/**
	 * Les adresses internes citées par une page, telles qu'elles partent.
	 *
	 * <p>Le TIRET est accepté dans la valeur du métier — {@code [a-z-]*} et non
	 * {@code [a-z]*} — depuis le 2026-12-02. Sans lui,
	 * {@code ?metier=controle-technique} ne correspondait pas du tout, et les
	 * liens du chrome devenaient INVISIBLES à l'extracteur : la boucle sur
	 * {@code COMMUNES} passait alors à vide, et seul le garde-fou
	 * {@code hasSizeGreaterThan(4)} a signalé que l'extracteur ne lisait plus
	 * rien. Élargir lui fait voir strictement plus, donc ce n'est pas un
	 * affaiblissement.
	 */
	private static List<String> adresses(String html) {
		Matcher m = Pattern.compile("href=\"(/[a-z-]*(?:\\?metier=[a-z-]*)?)\"").matcher(html);
		return m.results().map((r) -> r.group(1)).toList();
	}

	@Test
	@DisplayName("chaque page de métier emporte son métier dans ses liens communs")
	void chaquePageDeMetierEmporteSonMetier() throws Exception {
		for (Metier metier : Metier.values()) {
			String nom = metier.valeurBase() + ".html";
			List<String> adresses = adresses(page(nom));
			assertThat(adresses)
					.as("%s : aucune adresse interne lue, l'extracteur est cassé", nom)
					.hasSizeGreaterThan(4);

			for (String commune : COMMUNES) {
				List<String> nues = adresses.stream().filter(commune::equals).toList();
				assertThat(nues)
						.as("%s cite « %s » sans son métier : le retour de cette page "
								+ "déposerait sur le hub, et le visiteur perdrait son "
								+ "monde en deux clics", nom, commune)
						.isEmpty();
			}
		}
	}

	/**
	 * Et le hub n'en porte AUCUN.
	 *
	 * <p>Sans cette moitié, la garde du haut serait satisfaite par un métier
	 * écrit en dur dans le chrome partagé — ce qui ferait de la page d'accueil
	 * la vitrine d'un seul métier, exactement ce que le déménagement vers
	 * `/veterinaire` avait servi à défaire.
	 */
	@Test
	@DisplayName("la page d'accueil n'annonce le métier de personne")
	void laPageDAccueilNAnnonceAucunMetier() throws Exception {
		List<String> adresses = adresses(page("vitrine.html"));
		assertThat(adresses)
				.as("vitrine.html : aucune adresse interne lue, l'extracteur est cassé")
				.hasSizeGreaterThan(2);
		assertThat(adresses.stream().filter((a) -> a.contains("?metier=")).toList())
				.as("le hub emporte un métier dans ses liens : il serait la vitrine "
						+ "d'un seul métier, ce que le déménagement a servi à défaire")
				.isEmpty();
	}
}
