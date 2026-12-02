package ai.attenso.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NomExpediteurTest {

	@ParameterizedTest
	@ValueSource(strings = { "Cerisiers", "MonVeto", "ABC", "Vet12345678" })
	@DisplayName("3 à 11 caractères alphanumériques passent")
	void formesValides(String nom) {
		assertThat(NomExpediteur.valide(nom)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"AB",                // trop court
			"Veterinaires12",    // trop long
			"Cerisiers!",        // ponctuation
			"Mon Veto",          // espace
			"Cérisiers",         // accent
			"",
	})
	@DisplayName("tout le reste est refusé ICI, parce que l'API le « corrigerait » "
			+ "silencieusement au lieu de le refuser")
	void formesInvalides(String nom) {
		assertThat(NomExpediteur.valide(nom)).isFalse();
	}

	@Test
	void nullEstInvalide() {
		assertThat(NomExpediteur.valide(null)).isFalse();
	}

	@Test
	@DisplayName("propose le nom propre d'un centre, pas son enseigne")
	void proposeLeNomPropreEtNonLEnseigneDuControleTechnique() {
		assertThat(NomExpediteur.proposerDepuis("Centre de Contrôle Technique Dupont",
				Metier.CONTROLE_TECHNIQUE)).isEqualTo("Dupont");
	}

	/**
	 * Point de vigilance n° 5 du plan : une raison sociale tout entière
	 * générique.
	 *
	 * <p>Vérifié et non supposé : {@code proposerDepuis} rend {@code null}
	 * plutôt qu'une chaîne vide ou trop courte. Un expéditeur absent est géré
	 * par {@code ControleExpediteurs}, qui le journalise au démarrage ; un
	 * expéditeur invalide ne l'est pas, et partirait chez l'agrégateur.
	 */
	@Test
	@DisplayName("une raison sociale tout entière générique ne propose rien")
	void uneRaisonSocialeToutEntiereGeneriqueNeProposeRien() {
		String propose = NomExpediteur.proposerDepuis("Centre de Contrôle Technique",
				Metier.CONTROLE_TECHNIQUE);
		assertThat(propose).isNull();
	}

	@Test
	@DisplayName("la proposition retient le mot distinctif, pas « Clinique »")
	void propositionDepuisLaRaisonSociale() {
		assertThat(NomExpediteur.proposerDepuis("Clinique des Cerisiers", Metier.VETERINAIRE)).isEqualTo("Cerisiers");
		assertThat(NomExpediteur.proposerDepuis("Clinique Vétérinaire Novavet", Metier.VETERINAIRE))
				.isEqualTo("Novavet");
		assertThat(NomExpediteur.proposerDepuis("Cabinet du Docteur Marchand", Metier.VETERINAIRE))
				.isEqualTo("Marchand");
	}

	@Test
	@DisplayName("une proposition trop longue est tronquée, une impossible rend null")
	void bornesDeLaProposition() {
		assertThat(NomExpediteur.proposerDepuis("Clinique Transfiguration", Metier.VETERINAIRE))
				.isEqualTo("Transfigura");
		assertThat(NomExpediteur.proposerDepuis("Clinique Vétérinaire", Metier.VETERINAIRE)).isNull();
		assertThat(NomExpediteur.proposerDepuis(null, Metier.VETERINAIRE)).isNull();
	}

	/**
	 * Les mots d'enseigne rayés suivent le métier.
	 *
	 * <p>« Garage » ne distingue aucun garage de son voisin, exactement comme
	 * « Clinique » ne distingue aucune clinique. Mais chez un vétérinaire,
	 * « Garage » est au contraire ce qui distingue — une clinique installée rue
	 * du Garage le garde, et le rayer lui rendrait `null`, c'est-à-dire aucune
	 * proposition d'expéditeur SMS.
	 */
	@Test
	@DisplayName("les mots rayés sont ceux du métier, et pas ceux de l'autre")
	void lesMotsRayesSuiventLeMetier() {
		// Les exemples sont choisis pour que le mot d'enseigne soit PLUS LONG
		// que le mot distinctif. Écrits d'abord avec « Garage des Cerisiers »,
		// ils ne discriminaient rien : « Cerisiers » est plus long que
		// « Garage », donc la règle du mot le plus long rendait déjà la bonne
		// réponse, et retirer « garage » de la liste laissait le test VERT.
		assertThat(NomExpediteur.proposerDepuis("Garage Pico", Metier.GARAGE))
				.isEqualTo("Pico");
		assertThat(NomExpediteur.proposerDepuis("Carrosserie Nova", Metier.GARAGE))
				.isEqualTo("Nova");
		// Le point de vigilance : « Garage » n'est PAS générique chez un
		// vétérinaire, donc il est retenu.
		assertThat(NomExpediteur.proposerDepuis("Clinique du Garage", Metier.VETERINAIRE))
				.isEqualTo("Garage");
		// Et réciproquement : « Clinique » n'est pas un mot d'enseigne de
		// garage, donc un garage qui s'appellerait ainsi le garderait.
		assertThat(NomExpediteur.proposerDepuis("Garage de la Clinique", Metier.GARAGE))
				.isEqualTo("Clinique");
	}

	/**
	 * Les formes juridiques ne distinguent personne, dans aucun métier : les
	 * rayer des deux côtés est la seule réponse juste.
	 */
	@Test
	@DisplayName("les formes juridiques sont rayées dans tous les métiers")
	void lesFormesJuridiquesSontCommunes() {
		// Même exigence : la forme juridique doit être plus longue, ou aussi
		// longue, que le mot distinctif — à longueur égale c'est le premier
		// trouvé qui gagne, donc la forme juridique.
		for (Metier metier : Metier.values()) {
			assertThat(NomExpediteur.proposerDepuis("SELARL Nova", metier))
					.as("forme juridique non rayée en %s", metier)
					.isEqualTo("Nova");
			assertThat(NomExpediteur.proposerDepuis("SARL Pico", metier))
					.as("forme juridique non rayée en %s", metier)
					.isEqualTo("Pico");
		}
	}

	/**
	 * Le miroir : chaque métier de l'énuméré raye au moins son propre nom.
	 *
	 * <p>`ENSEIGNE` est une table indexée par métier, et rien ne garantissait
	 * qu'elle les couvre tous. Un métier ajouté sans entrée faisait un
	 * NullPointerException au DÉMARRAGE, dans `ControleExpediteurs`, pour tous
	 * les locataires — et aucun test ne l'aurait vu, puisque tous les tests
	 * existants nommaient leurs métiers à la main.
	 *
	 * <p>La propriété est écrite sur l'énuméré et non sur une liste recopiée :
	 * c'est ce qui l'a rendue vraie du troisième métier le jour où il est
	 * arrivé — le 2026-12-02 — sans que personne y touche. Elle vaudra pour le
	 * quatrième.
	 */
	@Test
	@DisplayName("chaque métier de l'énuméré raye son propre nom d'enseigne")
	void chaqueMetierRayeSonPropreNom() {
		for (Metier metier : Metier.values()) {
			String enseigne = metier.valeurBase() + " Pico";
			assertThat(NomExpediteur.proposerDepuis(enseigne, metier))
					.as("« %s » en %s : le métier ne raye pas son propre nom, "
							+ "donc il n'a pas d'entrée dans ENSEIGNE", enseigne, metier)
					.isEqualTo("Pico");
		}
	}

	/**
	 * Et la ceinture : même sans entrée, la proposition ne doit pas exploser.
	 * Un nom d'expéditeur mal rayé est un désagrément ; une application qui ne
	 * démarre plus arrête la file de tout le monde.
	 */
	@Test
	@DisplayName("une proposition ne lève jamais, quel que soit le métier")
	void unePropositionNeLeveJamais() {
		for (Metier metier : Metier.values()) {
			assertThat(NomExpediteur.proposerDepuis("Pradines et Fils", metier))
					.as("la proposition a levé en %s", metier)
					.isNotNull();
		}
	}
}
