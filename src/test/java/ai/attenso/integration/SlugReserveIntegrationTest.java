package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.inscription.DemandeInscription;
import ai.attenso.inscription.ReponseInscription;
import ai.attenso.inscription.ServiceInscription;
import ai.attenso.inscription.Slug;
import ai.attenso.facturation.Palier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * L'inscription ne distribue jamais un slug de démonstration.
 *
 * <p>Le slug est dérivé du NOM saisi. Un garage qui s'inscrit sous « Demo
 * Garage » obtenait donc {@code demo-garage} — le slug même que la commande de
 * réinitialisation accepte de vider. Le jour où un opérateur relance la
 * démonstration, ce vrai client perd ses tickets, son agenda et sa veille, et
 * rien dans les journaux ne signale autre chose qu'une réinitialisation réussie.
 *
 * <p>Ce n'est pas une faille exploitable à distance : la commande demande trois
 * verrous côté opérateur. C'est un piège, et il se désamorce du côté de
 * l'inscription — la seule porte par laquelle un vrai locataire peut acquérir
 * un de ces slugs.
 */
class SlugReserveIntegrationTest extends SocleIntegration {

	@Autowired
	ServiceInscription inscriptions;

	@Autowired
	ai.attenso.paiement.PasserelleFausse passerelle;

	@BeforeEach
	void reparerLaPasserelle() {
		passerelle.reparer();
	}

	private ReponseInscription inscrire(String nom, String metier) {
		return inscriptions.inscrire(new DemandeInscription(nom,
				nom.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]", "") + "@exemple.fr",
				"un-mot-de-passe-assez-long", Palier.COMPTOIR.name(), false, true, metier));
	}

	/**
	 * Sur {@code RESERVES} et non sur une liste recopiée : une démonstration
	 * ajoutée plus tard est gardée sans qu'on y pense. C'est la leçon du
	 * {@code demo-atelier} ajouté en décembre — le slug vivait dans une
	 * variable d'exploitation, la réservation dans le code, et rien ne les
	 * reliait.
	 */
	@Test
	@DisplayName("aucun slug réservé n'est servi à l'inscription")
	void aucunSlugReserveNEstServiALInscription() {
		for (String reserve : Slug.RESERVES) {
			// Le nom qui dérive vers ce slug. Sans réservation, Slug.depuis le
			// rend exactement : c'est tout le problème, et c'est ce que la
			// première assertion établit avant de l'interdire.
			String nom = reserve.replace('-', ' ');

			assertThat(Slug.depuis(nom))
					.as("« %s » dérive bien vers le slug réservé", nom)
					.isEqualTo(reserve);

			assertThat(inscrire(nom, "garage").slug())
					.as("un vrai locataire ne doit jamais porter le slug effaçable « %s »",
							reserve)
					.isNotEqualTo(reserve);
		}
	}

	@Test
	@DisplayName("un nom voisin reste servi tel quel")
	void unNomVoisinResteServiTelQuel() {
		// La réservation est une liste close : elle ne doit pas déborder sur les
		// noms qui commencent pareil, sinon elle renommerait des clients
		// légitimes sans raison.
		ReponseInscription reponse = inscrire("Demo Dupont", "garage");

		assertThat(reponse.slug()).isEqualTo("demo-dupont");
	}
}
