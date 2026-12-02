package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.attenso.tenant.Metier;
import ai.attenso.utilisateur.Role;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/**
 * Le geste qui remet la démonstration à l'heure, demandé depuis le tableau.
 *
 * <p><strong>Le défaut qu'il corrige, et pourquoi la tâche de nuit n'y
 * suffisait pas.</strong> La file semée est datée de l'instant du semis. À 3 h
 * 45, hors horaires, cet instant retombe sur l'ouverture plus la durée de la
 * file — 10 h 35 — et n'en bouge plus : à 16 h, le tableau montre une salle où
 * tout le monde attend depuis six heures. Rejouer pendant les horaires
 * corrigerait la date mais viderait la file sous les yeux de qui la regarde, ce
 * que {@code HeureDuRejeuTest} interdit. D'où un geste, déclenché par celui qui
 * montre le produit, juste avant de le montrer.
 *
 * <p>La DATATION elle-même n'est pas éprouvée ici : elle l'est déjà sur une
 * horloge injectée, à la minute, par {@code AmorceDemonstrationIntegrationTest}
 * (« la file de 11 h est celle de 11 h »). Ce qui se garde ici, c'est qui peut
 * déclencher le rejeu, sur quoi, et ce que le refus laisse intact.
 *
 * <p>{@code attenso.amorce.delai-grace-secondes} vaut délibérément autre chose
 * que la grâce des cliniques créées par ces tests : c'est ce décalage qui rend
 * visible un geste qui imposerait la grâce de la configuration.
 */
@AutoConfigureMockMvc
@TestPropertySource(properties = {
		"attenso.amorce.active=true",
		"attenso.amorce.slug=demo",
		"attenso.amorce.metier=veterinaire",
		"attenso.amorce.nom=Clinique de démonstration",
		"attenso.amorce.email=accueil@demo.attenso.test",
		"attenso.amorce.mot-de-passe=mdp-de-demonstration-de-test",
		"attenso.amorce.delai-grace-secondes=42",
		"spring.datasource.hikari.maximum-pool-size=2",
		"spring.datasource.hikari.minimum-idle=1",
})
class RejeuALaDemandeIntegrationTest extends ReinitialisationBase {

	/**
	 * La grâce que les cliniques de ce test portent en base, en secondes.
	 *
	 * <p>Ni 180, le défaut du produit, ni 42, celui de la configuration
	 * ci-dessus. Les trois valeurs doivent différer : à 180, un geste qui
	 * appliquerait le DÉFAUT au lieu de la valeur de la clinique laisserait
	 * cette garde verte — la bonne réponse par coïncidence.
	 */
	private static final int GRACE_EN_BASE = 240;

	/** Celle que la configuration voudrait imposer. Jamais la bonne réponse ici. */
	private static final int GRACE_CONFIGUREE = 42;

	private static final String MDP = "mdp-de-test";

	@Autowired
	MockMvc http;

	@Autowired
	ObjectMapper json;

	private UUID creerDemonstration(String slug, Metier metier) {
		UUID id = creerClinique(slug, "Démonstration " + slug, 2, GRACE_EN_BASE);
		proprietaire.update("UPDATE tenant SET metier = ? WHERE id = ?", metier.valeurBase(), id);
		return id;
	}

	private String courrielDuGerant(UUID tenantId) {
		return "gerant@" + tenantId + ".test";
	}

	private String connecter(String slug, String email) throws Exception {
		String corps = http.perform(post("/api/connexion")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"slug":"%s","email":"%s","motDePasse":"%s"}
								""".formatted(slug, email, MDP)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return json.readTree(corps).get("jeton").asText();
	}

	private org.springframework.test.web.servlet.ResultActions rejouer(String jeton)
			throws Exception {
		return http.perform(post("/api/demonstration/rejouer")
				.header("Authorization", "Bearer " + jeton));
	}

	private long ticketsDuJour(UUID tenantId) {
		Long total = proprietaire.queryForObject("SELECT count(*) FROM ticket "
				+ "WHERE tenant_id = ? AND jour = current_date", Long.class, tenantId);
		return total == null ? 0 : total;
	}

	@Test
	@DisplayName("le gérant d'une démonstration la rejoue, et son compte survit")
	void leGerantRemetLaFileALHeure() throws Exception {
		UUID demo = creerDemonstration("demo", Metier.VETERINAIRE);
		ReinitialisationBase.Marqueur marqueur = chargerUneClinique(demo);
		String jeton = connecter("demo", courrielDuGerant(demo));

		String corps = rejouer(jeton).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(json.readTree(corps).get("slug").asText()).isEqualTo("demo");
		assertThat(existe("ticket", marqueur.ticket()))
				.as("le vieux ticket de la veille lointaine").isFalse();
		// Le défaut de production, dans sa forme exacte : une file du JOUR.
		assertThat(ticketsDuJour(demo)).as("la file du jour").isPositive();
		// Sans ça, le geste déconnecterait celui qui vient de le faire — et la
		// démonstration deviendrait inconnectable au pire moment possible.
		assertThat(existe("utilisateur", marqueur.utilisateur()))
				.as("le compte du gérant qui vient de cliquer").isTrue();
		http.perform(get("/api/compte").header("Authorization", "Bearer " + jeton))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("une vraie clinique est refusée en 409, et RIEN n'est touché")
	void uneVraieCliniqueEstRefusee() throws Exception {
		// « cerisiers » n'est pas un slug réservé : c'est une clinique qui
		// paie. Le bouton ne s'affiche pas chez elle, mais l'appel existe.
		UUID vraie = creerClinique("cerisiers", "Clinique des Cerisiers", 2, GRACE_EN_BASE);
		ReinitialisationBase.Marqueur marqueur = chargerUneClinique(vraie);
		Map<String, Long> avant = instantane(vraie);
		String jeton = connecter("cerisiers", courrielDuGerant(vraie));

		rejouer(jeton).andExpect(status().isConflict());

		assertThat(existe("ticket", marqueur.ticket()))
				.as("le ticket d'une vraie clinique").isTrue();
		assertThat(existe("animal", marqueur.animal())).as("son animal").isTrue();
		// Table par table : un effacement partiel passerait sous un seul compte.
		assertThat(instantane(vraie)).as("aucune table touchée").isEqualTo(avant);
	}

	@Test
	@DisplayName("l'accueil ne peut pas rejouer, même sur une démonstration")
	void laccueilNePeutPas() throws Exception {
		UUID demo = creerDemonstration("demo", Metier.VETERINAIRE);
		ReinitialisationBase.Marqueur marqueur = chargerUneClinique(demo);
		creerUtilisateur(demo, "comptoir@demo.test", MDP, Role.ACCUEIL);
		String jeton = connecter("demo", "comptoir@demo.test");

		// Le geste DÉTRUIT la file. Sur une démonstration ce n'est que du
		// décor, mais « le comptoir peut vider la clinique » est le mauvais
		// défaut à poser, et rien n'oblige à l'accorder.
		rejouer(jeton).andExpect(status().isForbidden());

		assertThat(existe("ticket", marqueur.ticket())).as("rien n'a bougé").isTrue();
	}

	@Test
	@DisplayName("aucune grâce imposée : la démonstration garde la sienne")
	void aucuneGraceImposee() throws Exception {
		UUID demo = creerDemonstration("demo", Metier.VETERINAIRE);
		chargerUneClinique(demo);

		rejouer(connecter("demo", courrielDuGerant(demo))).andExpect(status().isOk());

		// `attenso.amorce.delai-grace-secondes` ne vise qu'une INSTALLATION.
		// Aligner la grâce d'une clinique parce qu'on remet sa file à l'heure
		// serait un effet de bord que personne n'a demandé.
		assertThat(graceDe(demo)).as("la grâce de la clinique en base")
				.isEqualTo(GRACE_EN_BASE).isNotEqualTo(GRACE_CONFIGUREE);
		assertThat(graceDuTicketAppele(demo)).as("l'échéance du ticket appelé suit la clinique")
				.isEqualTo(GRACE_EN_BASE);
	}

	@Test
	@DisplayName("/api/compte dit laquelle est une démonstration, et c'est ce qui montre le bouton")
	void leDrapeauDitLaquelleEstUneDemonstration() throws Exception {
		UUID demo = creerDemonstration("demo", Metier.VETERINAIRE);
		chargerUneClinique(demo);
		UUID vraie = creerClinique("cerisiers", "Clinique des Cerisiers", 2, GRACE_EN_BASE);
		chargerUneClinique(vraie);

		assertThat(drapeauDemonstration(connecter("demo", courrielDuGerant(demo))))
				.as("une démonstration").isTrue();
		// Faux chez une vraie clinique : le drapeau n'autorise rien, mais un
		// bouton « remettre la file à l'heure » offert à qui paie serait lu
		// comme une promesse, et son appel serait refusé.
		assertThat(drapeauDemonstration(connecter("cerisiers", courrielDuGerant(vraie))))
				.as("une vraie clinique").isFalse();
	}

	private boolean drapeauDemonstration(String jeton) throws Exception {
		String corps = http.perform(get("/api/compte")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return json.readTree(corps).get("demonstration").asBoolean();
	}
}
