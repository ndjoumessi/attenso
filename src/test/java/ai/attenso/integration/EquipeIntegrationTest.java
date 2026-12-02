package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.attenso.courriel.ServiceCourriel;
import ai.attenso.equipe.MembreEquipe;
import ai.attenso.equipe.ResultatInvitation;
import ai.attenso.equipe.ServiceEquipe;
import ai.attenso.tenant.ContexteTenant;
import ai.attenso.tenant.ServiceTenant;
import ai.attenso.utilisateur.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Les comptes du personnel.
 *
 * <p>Jusqu'ici une clinique n'avait qu'un compte : l'ASV et le vétérinaire
 * partageaient le même mot de passe, et un départ de salarié obligeait à tout
 * réinitialiser.
 */
@AutoConfigureMockMvc
@Import(EquipeIntegrationTest.Config.class)
class EquipeIntegrationTest extends SocleIntegration {

	/** Boîte aux lettres en mémoire : aucun courriel ne part en test. */
	static class Boite implements ServiceCourriel {

		final List<String> destinataires = new ArrayList<>();

		/**
		 * Mise à faux pour jouer un transport qui refuse.
		 *
		 * <p>Sans ce levier, aucun test ne pouvait atteindre le chemin
		 * « le courriel n'est pas parti » : la boîte factice disait toujours
		 * oui, et le défaut — un succès sec rendu au gérant alors que le
		 * journal portait « lien non envoyé » — n'était visible qu'en
		 * production.
		 */
		boolean reussite = true;

		@Override
		public boolean envoyer(String destinataire, String sujet, String corps) {
			destinataires.add(destinataire);
			return reussite;
		}

		@Override
		public boolean actif() {
			return true;
		}
	}

	@TestConfiguration
	static class Config {

		@Bean
		@Primary
		Boite boite() {
			return new Boite();
		}
	}

	private static final String MDP = "un-mot-de-passe-assez-long";

	@Autowired
	MockMvc http;

	@Autowired
	ServiceEquipe equipe;

	@Autowired
	ServiceTenant cliniques;

	@Autowired
	Boite boite;

	@Autowired
	tools.jackson.databind.ObjectMapper json;

	private UUID tenantId;

	private UUID gerantId;

	@BeforeEach
	void installer() {
		boite.destinataires.clear();
		boite.reussite = true;
		tenantId = creerClinique("clinique-equipe", "Clinique de l'Équipe", 2, 180);
		gerantId = creerUtilisateur(tenantId, "gerant@equipe.fr", MDP, Role.GERANT);
	}

	private String connecter(String email, String motDePasse) throws Exception {
		String corps = http.perform(post("/api/connexion")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"slug":"clinique-equipe","email":"%s","motDePasse":"%s"}
								""".formatted(email, motDePasse)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return json.readTree(corps).get("jeton").asText();
	}

	// --- Inviter --------------------------------------------------------

	@Test
	@DisplayName("un compte invité reçoit un lien et ne peut pas encore se connecter")
	void leCompteInviteAttendSonLien() {
		ResultatInvitation resultat = ContexteTenant.avec(tenantId,
				() -> equipe.inviter(cliniques.parId(tenantId), "Asv@Equipe.FR",
						Role.ACCUEIL));
		MembreEquipe invite = resultat.membre();

		assertThat(invite.email()).isEqualTo("asv@equipe.fr");
		assertThat(resultat.courrielParti())
				.as("la boîte factice accepte : l'issue rendue doit le dire")
				.isTrue();
		// Le gérant a besoin de voir CE drapeau : un compte créé mais jamais
		// ouvert ressemble en tout point à un compte qui marche.
		assertThat(invite.aChoisiSonMotDePasse()).isFalse();
		assertThat(boite.destinataires).containsExactly("asv@equipe.fr");
	}

	@Test
	@DisplayName("aucun mot de passe ne peut ouvrir un compte en attente d'invitation")
	void aucunMotDePasseNOuvreUnCompteEnAttente() throws Exception {
		ContexteTenant.executer(tenantId,
				() -> equipe.inviter(cliniques.parId(tenantId), "asv@equipe.fr",
						Role.ACCUEIL));

		// Le marqueur posé à la place de l'empreinte n'est pas une empreinte
		// valable : rien ne peut y correspondre, pas même lui-même.
		// Un mot de passe vide est refusé plus tôt, par la validation du
		// formulaire : ce n'est pas ce qu'on teste ici.
		for (String essai : new String[] { MDP, "!invitation-en-attente" }) {
			http.perform(post("/api/connexion").contentType(MediaType.APPLICATION_JSON)
							.content("""
									{"slug":"clinique-equipe","email":"asv@equipe.fr",
									 "motDePasse":"%s"}
									""".formatted(essai)))
					.andExpect(status().isUnauthorized());
		}
	}

	@Test
	@DisplayName("deux fois la même adresse est refusée")
	void deuxFoisLaMemeAdresse() throws Exception {
		String jeton = connecter("gerant@equipe.fr", MDP);
		inviterParHttp(jeton, "asv@equipe.fr", "ACCUEIL").andExpect(status().isCreated());

		inviterParHttp(jeton, "ASV@equipe.fr", "GERANT").andExpect(status().isConflict());
	}

	private org.springframework.test.web.servlet.ResultActions inviterParHttp(String jeton,
			String email, String role) throws Exception {
		return http.perform(post("/api/equipe").header("Authorization", "Bearer " + jeton)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"%s","role":"%s"}
						""".formatted(email, role)));
	}

	// --- Renvoyer l'invitation -------------------------------------------

	/**
	 * Une invitation perdue doit pouvoir repartir.
	 *
	 * <p><strong>Ce qui manquait, et pourquoi c'était sans issue.</strong> La
	 * page des comptes AFFICHE « invitation en attente » — le drapeau existe et
	 * le gérant le voit — mais n'offrait aucun geste. Réinviter la même adresse
	 * rend {@code 409} avec le conseil « réactivez son compte », qui ne
	 * s'applique PAS ici : le compte est déjà actif, il n'a simplement jamais
	 * reçu ou jamais ouvert son lien. Le gérant était donc coincé : un constat
	 * sans remède.
	 *
	 * <p>Le lien d'invitation EST un lien de réinitialisation — {@code inviter}
	 * passe par {@code ServiceReinitialisation}. Renvoyer, c'est le redemander.
	 */
	@Test
	@DisplayName("le gérant peut renvoyer une invitation restée en attente")
	void leGerantPeutRenvoyerUneInvitationEnAttente() throws Exception {
		String jeton = connecter("gerant@equipe.fr", MDP);
		MembreEquipe invite = ContexteTenant.avec(tenantId,
				() -> equipe.inviter(cliniques.parId(tenantId), "asv@equipe.fr",
						Role.ACCUEIL)).membre();
		boite.destinataires.clear();

		http.perform(post("/api/equipe/" + invite.id() + "/renvoyer")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.courrielParti").value(true));

		assertThat(boite.destinataires)
				.as("le lien doit repartir à la même adresse")
				.containsExactly("asv@equipe.fr");
	}

	/**
	 * Le chemin que personne ne regardait : le transport refuse.
	 *
	 * <p>Mesuré le 2026-12-02 sur l'environnement local, avant correctif :
	 * {@code ERROR … lien non envoyé} au journal, {@code 204} sur le fil, rien
	 * à l'écran. Le gérant cliquait « Renvoyer l'invitation » — c'est-à-dire le
	 * geste qu'on fait précisément quand on soupçonne que le courriel n'est pas
	 * arrivé — et recevait une deuxième réponse muette.
	 *
	 * <p>Le compte reste ouvert et le lien valable : ce n'est pas un échec du
	 * geste, donc pas une erreur. C'est un succès qui PORTE la nuance.
	 */
	@Test
	@DisplayName("un courriel qui ne part pas est dit au gérant, sur les deux chemins")
	void unCourrielQuiNePartPasEstDitAuGerant() throws Exception {
		String jeton = connecter("gerant@equipe.fr", MDP);
		boite.reussite = false;

		String corps = http.perform(post("/api/equipe")
						.header("Authorization", "Bearer " + jeton)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"asv@equipe.fr","role":"ACCUEIL"}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.courrielParti").value(false))
				.andReturn().getResponse().getContentAsString();

		// Le compte EXISTE : rendre une erreur aurait poussé le gérant à
		// recommencer, pour s'entendre dire que l'adresse est déjà prise.
		UUID invite = UUID.fromString(json.readTree(corps).get("membre").get("id")
				.asText());
		http.perform(post("/api/equipe/" + invite + "/renvoyer")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.courrielParti").value(false));
	}

	/**
	 * Et pas sur un compte qui a déjà son mot de passe.
	 *
	 * <p>Ce serait une réinitialisation déclenchée par un tiers : le gérant
	 * couperait l'accès d'une collègue sans qu'elle l'ait demandé. Le geste
	 * n'existe que pour « l'invitation n'est jamais arrivée ».
	 */
	@Test
	@DisplayName("renvoyer est refusé sur un compte déjà ouvert")
	void renvoyerEstRefuseSurUnCompteDejaOuvert() throws Exception {
		String jeton = connecter("gerant@equipe.fr", MDP);
		boite.destinataires.clear();

		http.perform(post("/api/equipe/" + gerantId + "/renvoyer")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isConflict());

		assertThat(boite.destinataires)
				.as("aucun lien ne doit partir")
				.isEmpty();
	}

	// --- Droits ---------------------------------------------------------

	@Test
	@DisplayName("l'accueil n'a pas accès aux comptes, le gérant oui")
	void seulLeGerantGereLesComptes() throws Exception {
		creerUtilisateur(tenantId, "asv@equipe.fr", MDP, Role.ACCUEIL);

		http.perform(get("/api/equipe")
						.header("Authorization", "Bearer " + connecter("asv@equipe.fr", MDP)))
				.andExpect(status().isForbidden());
		http.perform(get("/api/equipe")
						.header("Authorization", "Bearer " + connecter("gerant@equipe.fr", MDP)))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("l'accueil n'atteint ni la facturation ni l'export complet")
	void lAccueilNAtteintPasCeQuiRelevaDeLAcheteur() throws Exception {
		creerUtilisateur(tenantId, "asv@equipe.fr", MDP, Role.ACCUEIL);
		String asv = connecter("asv@equipe.fr", MDP);
		String gerant = connecter("gerant@equipe.fr", MDP);

		// L'export emporte TOUT, numéros compris, dans un fichier qui sort de
		// la clinique. Il n'a pas à être à portée de clic de quiconque tient
		// le comptoir un après-midi.
		for (String route : new String[] { "/api/facturation", "/api/export/complet" }) {
			http.perform(get(route).header("Authorization", "Bearer " + asv))
					.andExpect(status().isForbidden());
			http.perform(get(route).header("Authorization", "Bearer " + gerant))
					.andExpect(status().isOk());
		}
	}

	@Test
	@DisplayName("le tableau de bord reste ouvert à l'accueil")
	void leTableauDeBordResteOuvert() throws Exception {
		creerUtilisateur(tenantId, "asv@equipe.fr", MDP, Role.ACCUEIL);

		// Ce sont des chiffres du jour, utiles à qui fait avancer la file :
		// tout verrouiller aurait été aussi faux que ne rien verrouiller.
		http.perform(get("/api/tableau-de-bord")
						.header("Authorization", "Bearer " + connecter("asv@equipe.fr", MDP)))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("désactiver un compte annule son invitation en cours")
	void laDesactivationAnnuleLInvitation() throws Exception {
		String gerant = connecter("gerant@equipe.fr", MDP);
		inviterParHttp(gerant, "partie@equipe.fr", "ACCUEIL")
				.andExpect(status().isCreated());
		UUID invitee = ContexteTenant.avec(tenantId, () -> equipe.lister(tenantId)).stream()
				.filter(membre -> membre.email().equals("partie@equipe.fr"))
				.findFirst().orElseThrow().id();

		http.perform(post("/api/equipe/" + invitee + "/desactiver")
						.header("Authorization", "Bearer " + gerant))
				.andExpect(status().isNoContent());

		// Sans ça, la personne garderait un lien valable sept jours : elle ne
		// pourrait pas se connecter, mais elle POSERAIT son mot de passe, et
		// une réactivation ouvrirait le compte sur un secret qu'elle est seule
		// à connaître.
		assertThat(proprietaire.queryForObject("""
				SELECT count(*) FROM reinitialisation
				WHERE utilisateur_id = ? AND utilise_le IS NULL
				""", Integer.class, invitee)).isZero();
	}

	// --- Le garde du dernier gérant --------------------------------------

	@Test
	@DisplayName("le dernier gérant ne peut être ni rétrogradé ni désactivé")
	void leDernierGerantEstProtege() throws Exception {
		String jeton = connecter("gerant@equipe.fr", MDP);

		// Sans ce garde, une clinique se verrouille dehors en un clic : plus
		// personne pour inviter, ni pour gérer l'abonnement.
		http.perform(post("/api/equipe/" + gerantId + "/role")
						.header("Authorization", "Bearer " + jeton)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\":\"ACCUEIL\"}"))
				.andExpect(status().isConflict());
		http.perform(post("/api/equipe/" + gerantId + "/desactiver")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isConflict());
	}

	@Test
	@DisplayName("avec un second gérant, le premier peut se retirer")
	void avecUnSecondGerantLePremierPeutPartir() throws Exception {
		String jeton = connecter("gerant@equipe.fr", MDP);
		UUID second = creerUtilisateur(tenantId, "second@equipe.fr", MDP, Role.GERANT);

		http.perform(post("/api/equipe/" + gerantId + "/desactiver")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isNoContent());

		assertThat(ContexteTenant.avec(tenantId, () -> equipe.lister(tenantId)))
				.filteredOn(MembreEquipe::actif)
				.extracting(MembreEquipe::id).containsExactly(second);
	}

	// --- La révocation ---------------------------------------------------

	@Test
	@DisplayName("désactiver un compte ferme sa session tout de suite")
	void desactiverFermeLaSession() throws Exception {
		UUID asv = creerUtilisateur(tenantId, "asv@equipe.fr", MDP, Role.ACCUEIL);
		String jetonAsv = connecter("asv@equipe.fr", MDP);
		http.perform(get("/api/file").header("Authorization", "Bearer " + jetonAsv))
				.andExpect(status().isOk());

		http.perform(post("/api/equipe/" + asv + "/desactiver")
						.header("Authorization", "Bearer " + connecter("gerant@equipe.fr", MDP)))
				.andExpect(status().isNoContent());

		// Un départ de salarié ne doit pas laisser une session ouverte
		// jusqu'au soir.
		http.perform(get("/api/file").header("Authorization", "Bearer " + jetonAsv))
				.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("changer un rôle ferme aussi la session, car le rôle voyage dans le jeton")
	void changerLeRoleFermeLaSession() throws Exception {
		UUID second = creerUtilisateur(tenantId, "second@equipe.fr", MDP, Role.GERANT);
		String jetonSecond = connecter("second@equipe.fr", MDP);
		http.perform(get("/api/equipe").header("Authorization", "Bearer " + jetonSecond))
				.andExpect(status().isOk());

		http.perform(post("/api/equipe/" + second + "/role")
						.header("Authorization", "Bearer " + connecter("gerant@equipe.fr", MDP))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\":\"ACCUEIL\"}"))
				.andExpect(status().isNoContent());

		// Sans l'invalidation, la rétrogradation ne prendrait effet qu'à
		// l'expiration du jeton — jusqu'à douze heures plus tard, alors qu'on
		// rétrograde précisément pour retirer un droit maintenant.
		http.perform(get("/api/equipe").header("Authorization", "Bearer " + jetonSecond))
				.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("un compte réactivé peut se reconnecter")
	void unCompteReactivePeutRevenir() throws Exception {
		UUID asv = creerUtilisateur(tenantId, "asv@equipe.fr", MDP, Role.ACCUEIL);
		String jetonGerant = connecter("gerant@equipe.fr", MDP);
		http.perform(post("/api/equipe/" + asv + "/desactiver")
						.header("Authorization", "Bearer " + jetonGerant))
				.andExpect(status().isNoContent());

		http.perform(post("/api/equipe/" + asv + "/reactiver")
						.header("Authorization", "Bearer " + jetonGerant))
				.andExpect(status().isNoContent());

		http.perform(get("/api/file")
						.header("Authorization", "Bearer " + connecter("asv@equipe.fr", MDP)))
				.andExpect(status().isOk());
	}

	// --- Cloisonnement ---------------------------------------------------

	@Test
	@DisplayName("un gérant ne voit que les comptes de SA clinique")
	void lesComptesSontCloisonnes() throws Exception {
		UUID autre = creerClinique("autre-clinique", "Autre", 2, 180);
		creerUtilisateur(autre, "gerant@autre.fr", MDP, Role.GERANT);

		String corps = http.perform(get("/api/equipe")
						.header("Authorization", "Bearer " + connecter("gerant@equipe.fr", MDP)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(corps).contains("gerant@equipe.fr").doesNotContain("gerant@autre.fr");
	}
}
