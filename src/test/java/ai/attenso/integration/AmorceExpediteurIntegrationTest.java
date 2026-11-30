package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ai.attenso.amorce.AmorceClinique;
import ai.attenso.amorce.ProprietesAmorce;
import ai.attenso.priorite.MotifDao;
import ai.attenso.securite.GenerateurReference;
import ai.attenso.tenant.TenantRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;

/**
 * La proposition de nom d'expéditeur suit le métier amorcé.
 *
 * <p>Quand le nom d'expéditeur demandé est mal formé, l'amorce refuse de
 * démarrer et propose un nom tiré de la raison sociale. Ce tri raye les mots
 * d'enseigne du métier — et les deux métiers n'ont pas la même liste.
 * « Carrosserie » ne distingue aucun garage de son voisin ; chez un
 * vétérinaire, au contraire, c'est ce qui distingue.
 *
 * <p>Le défaut gardé ici est précis : l'amorce passait {@code VETERINAIRE} en
 * dur, sous un commentaire disant qu'elle « n'installe pas de garage » — ce que
 * la PR #53 a rendu faux. Un garagiste recevait donc la proposition calculée
 * avec la liste du vétérinaire.
 *
 * <p>Les deux cas sont gardés ensemble, et c'est volontaire : le premier seul
 * passerait aussi avec {@code GARAGE} codé en dur à la place. Il faut les deux
 * pour prouver que le métier est <em>lu</em>.
 */
class AmorceExpediteurIntegrationTest extends SocleIntegration {

	/** Deux caractères : la forme en exige trois. Donc refusé, donc proposition. */
	private static final String EXPEDITEUR_MAL_FORME = "AB";

	@Autowired
	TenantRepository tenants;

	@Autowired
	GenerateurReference jetons;

	@Autowired
	MotifDao motifs;

	@Autowired
	ai.attenso.agenda.AgendaDao agenda;

	@Autowired
	ai.attenso.agenda.ServiceAgenda serviceAgenda;

	@Autowired
	ai.attenso.carnet.CarnetDao carnets;

	private void amorcer(String slug, String nom, String metier) {
		ProprietesAmorce proprietes = new ProprietesAmorce(true, false, slug, nom,
				"accueil@" + slug + ".attenso.test", "mdp-de-demonstration-de-test",
				null, null, EXPEDITEUR_MAL_FORME, false, metier);
		new AmorceClinique(proprietes, tenants, applicatif, motsDePasse, jetons, motifs,
				agenda, serviceAgenda, carnets, horloge)
				.run(new DefaultApplicationArguments(new String[0]));
	}

	@Test
	@DisplayName("un garage ne reçoit pas un mot d'enseigne de garage comme proposition")
	void unGarageNeRecoitPasUnMotDeGarage() {
		assertThatThrownBy(() -> amorcer("garage-carrosserie-dupont", "Carrosserie Dupont",
				"garage"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Proposition : « Dupont »")
				.as("« Carrosserie » est le mot d'enseigne : le proposer ne distingue rien")
				.hasMessageNotContaining("Carrosserie");
	}

	@Test
	@DisplayName("un vétérinaire garde « Garage » quand c'est son nom de rue")
	void unVeterinaireGardeLeMotGarage() {
		assertThatThrownBy(() -> amorcer("clinique-du-garage", "Clinique du Garage",
				"veterinaire"))
				.isInstanceOf(IllegalArgumentException.class)
				.as("rayer « Garage » chez un vétérinaire ne laisse aucune proposition")
				.hasMessageContaining("Proposition : « Garage »");
	}
}
