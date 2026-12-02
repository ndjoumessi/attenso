package ai.attenso.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La valeur qu'un métier porte en base, et son unique orthographe.
 *
 * <p><strong>Pourquoi le tiret, et pourquoi une seule orthographe.</strong> La route d'une
 * vitrine est liée au nom de la constante : {@code lexique.test.js} exige
 * {@code vitrineDuMetier(metier) === '/' + metier}, en dérivant les noms de l'énuméré. Un
 * souligné donnerait donc l'adresse publique {@code /controle_technique}, et trois
 * extracteurs de gardes — {@code hub.test.js} sur les routes et sur les portes du héros,
 * {@code RetourDuMetierTest} sur les {@code href} — lisent {@code [a-z-]*} et ne le
 * reconnaîtraient pas.
 *
 * <p>Le tiret est donc rendu dès {@code valeurBase()}, ce qui laisse les trois extracteurs
 * intacts. Et {@code depuisBase} ne fait PAS le remplacement inverse : il compare à
 * {@code valeurBase()}, pour qu'une valeur n'ait qu'une orthographe. Un
 * {@code valueOf(valeur.toUpperCase().replace('-', '_'))} accepterait aussi
 * {@code controle_technique}, strictement refusé côté front et toléré côté serveur.
 */
class MetierTest {

	@Test
	@DisplayName("la valeur de base porte un tiret, jamais un souligné")
	void laValeurDeBasePorteUnTiretEtJamaisUnSouligne() {
		assertThat(Metier.CONTROLE_TECHNIQUE.valeurBase()).isEqualTo("controle-technique");
		assertThat(Metier.depuisBase("controle-technique"))
				.isEqualTo(Metier.CONTROLE_TECHNIQUE);
	}

	@Test
	@DisplayName("les deux métiers installés ne bougent pas")
	void lesDeuxMetiersInstallesNeBougentPas() {
		assertThat(Metier.VETERINAIRE.valeurBase()).isEqualTo("veterinaire");
		assertThat(Metier.GARAGE.valeurBase()).isEqualTo("garage");
		assertThat(Metier.depuisBase("veterinaire")).isEqualTo(Metier.VETERINAIRE);
		assertThat(Metier.depuisBase("garage")).isEqualTo(Metier.GARAGE);
	}

	/**
	 * Point de vigilance n° 1 du plan : une seule orthographe canonique.
	 *
	 * <p>Le souligné doit LEVER et non se normaliser en silence, sinon deux orthographes
	 * désignent une valeur.
	 */
	@Test
	@DisplayName("une valeur à souligné est inconnue, et depuisBase la refuse")
	void uneValeurASouligneEstInconnue() {
		assertThat(Metier.connu("controle_technique")).isEmpty();
		assertThatThrownBy(() -> Metier.depuisBase("controle_technique"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("chaque métier se relit depuis sa propre valeur de base")
	void chaqueMetierSeRelitDepuisSaValeurDeBase() {
		for (Metier metier : Metier.values()) {
			assertThat(Metier.depuisBase(metier.valeurBase()))
					.as("le métier « %s » ne se relit pas", metier.valeurBase())
					.isEqualTo(metier);
		}
	}

	/**
	 * La casse ne doit PAS avoir été perdue en durcissant {@code depuisBase}.
	 *
	 * <p>Le durcissement visait le souligné. L'ancienne forme —
	 * {@code valueOf(valeur.toUpperCase())} — acceptait « Garage » et
	 * « GARAGE », et trois appelants en dépendent : une inscription en ligne
	 * avec {@code metier: "Garage"} rendrait 400, un {@code ?metier=Garage}
	 * retomberait en silence sur vétérinaire — donc « Clinique » à 149 €
	 * montré à un garagiste — et {@code attenso.amorce.metier=Garage}
	 * arrêterait le démarrage.
	 *
	 * <p>Le souligné reste refusé : c'est une AUTRE orthographe, pas une autre
	 * casse.
	 */
	@Test
	@DisplayName("depuisBase reste insensible à la casse, et refuse toujours le souligné")
	void depuisBaseResteInsensibleALaCasse() {
		assertThat(Metier.depuisBase("Garage")).isEqualTo(Metier.GARAGE);
		assertThat(Metier.depuisBase("GARAGE")).isEqualTo(Metier.GARAGE);
		assertThat(Metier.depuisBase("Controle-Technique"))
				.isEqualTo(Metier.CONTROLE_TECHNIQUE);
		assertThat(Metier.connu("VETERINAIRE")).contains(Metier.VETERINAIRE);

		assertThatThrownBy(() -> Metier.depuisBase("Controle_Technique"))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
