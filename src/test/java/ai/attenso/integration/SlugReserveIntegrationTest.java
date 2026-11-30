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

	@Test
	@DisplayName("un garage nommé « Demo Garage » n'obtient pas le slug de la démonstration")
	void unGarageNommeDemoGarageNObtientPasLeSlugReserve() {
		// Sans réservation, Slug.depuis rend exactement le slug que la
		// réinitialisation vide. C'est ce que ce test interdit.
		assertThat(Slug.depuis("Demo Garage"))
				.as("le nom dérive bien vers le slug réservé : c'est tout le problème")
				.isEqualTo("demo-garage");

		ReponseInscription reponse = inscrire("Demo Garage", "garage");

		assertThat(reponse.slug())
				.as("un vrai locataire ne doit jamais porter un slug effaçable")
				.isNotEqualTo("demo-garage");
	}

	@Test
	@DisplayName("une clinique nommée « Demo » n'obtient pas le slug de la démonstration")
	void uneCliniqueNommeeDemoNObtientPasLeSlugReserve() {
		ReponseInscription reponse = inscrire("Demo", null);

		assertThat(reponse.slug()).isNotEqualTo("demo");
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
