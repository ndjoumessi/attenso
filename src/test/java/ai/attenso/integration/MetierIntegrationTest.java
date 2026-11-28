package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.attenso.tenant.Metier;
import ai.attenso.tenant.ServiceTenant;
import ai.attenso.utilisateur.Role;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/**
 * Le métier du locataire : la donnée qui décide des mots de l'interface.
 *
 * <p>La valeur par défaut n'est pas un détail de migration : sans elle, les
 * locataires installés avant cette colonne n'auraient plus de métier, et
 * l'interface ne saurait plus quoi leur dire.
 */
@AutoConfigureMockMvc
class MetierIntegrationTest extends SocleIntegration {

	private static final String MDP = "un-mot-de-passe-assez-long";

	@Autowired
	ServiceTenant cliniques;

	@Autowired
	MockMvc http;

	@Autowired
	ObjectMapper json;

	private String corpsConnexion(String slug, String email) throws Exception {
		return http.perform(post("/api/connexion")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"slug":"%s","email":"%s","motDePasse":"%s"}
								""".formatted(slug, email, MDP)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	@Test
	@DisplayName("un locataire existant est vétérinaire après la migration")
	void unLocataireExistantEstVeterinaire() {
		UUID id = creerClinique("metier-defaut", "Clinique", 2, 180);
		assertThat(cliniques.parId(id).metier()).isEqualTo(Metier.VETERINAIRE);
	}

	@Test
	@DisplayName("la base refuse un métier inconnu")
	void laBaseRefuseUnMetierInconnu() {
		UUID id = creerClinique("metier-refus", "Clinique", 2, 180);
		assertThatThrownBy(() -> proprietaire.update(
				"UPDATE tenant SET metier = 'boulangerie' WHERE id = ?", id))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("la page du comptoir reçoit le métier sans jeton")
	void laPageDuComptoirRecoitLeMetier() throws Exception {
		creerClinique("metier-comptoir", "Clinique", 2, 180);
		String corps = http.perform(get("/t/metier-comptoir/clinique"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(json.readTree(corps).get("metier").asText()).isEqualTo("veterinaire");
	}

	@Test
	@DisplayName("le compte connecté reçoit le métier")
	void leCompteConnecteRecoitLeMetier() throws Exception {
		UUID id = creerClinique("metier-compte", "Clinique", 2, 180);
		creerUtilisateur(id, "gerant@metier-compte.fr", MDP, Role.GERANT);
		String jeton = json.readTree(corpsConnexion("metier-compte", "gerant@metier-compte.fr"))
				.get("jeton").asText();
		String corps = http.perform(get("/api/compte")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(json.readTree(corps).get("metier").asText()).isEqualTo("veterinaire");
	}

	/**
	 * Le tableau de bord s'affiche AVANT d'avoir réussi un appel : il doit donc
	 * connaître le métier dès la connexion, comme il connaît déjà le nom de
	 * l'établissement. Sans ce champ, un garagiste hors réseau lirait les mots
	 * du vétérinaire.
	 */
	@Test
	@DisplayName("la réponse de connexion porte le métier, pour le hors-réseau")
	void laReponseDeConnexionPorteLeMetier() throws Exception {
		UUID id = creerClinique("metier-connexion", "Clinique", 2, 180);
		creerUtilisateur(id, "gerant@metier-connexion.fr", MDP, Role.GERANT);
		String corps = corpsConnexion("metier-connexion", "gerant@metier-connexion.fr");
		assertThat(json.readTree(corps).get("metier").asText()).isEqualTo("veterinaire");
	}

	/**
	 * La barre masque l'entrée des carnets pour un garage, mais la route
	 * serveur vit toujours : on n'a rien supprimé, on a cessé d'y mener.
	 *
	 * <p>Ce qu'il faut vérifier, c'est qu'elle ne devient pas une porte : un
	 * jeton de carnet n'existe pas chez un garage — aucun animal n'y est
	 * enregistré — donc elle répond comme pour n'importe quel jeton inconnu.
	 */
	@Test
	@DisplayName("la route du carnet reste un 404 pour un jeton inconnu, métier quelconque")
	void laRouteDuCarnetResteUn404() throws Exception {
		UUID id = creerClinique("metier-carnet", "Clinique", 2, 180);
		proprietaire.update("UPDATE tenant SET metier = 'garage' WHERE id = ?", id);
		http.perform(get("/api/carnet/" + UUID.randomUUID()))
				.andExpect(status().isNotFound());
	}

	/**
	 * Le métier d'un locataire garage se relit bien en {@link Metier#GARAGE} :
	 * sans ce test, la contrainte {@code CHECK} et l'énuméré pourraient
	 * accepter la valeur sans que personne ne la rende jamais.
	 */
	@Test
	@DisplayName("un locataire garage se relit en GARAGE")
	void unLocataireGarageSeRelitEnGarage() {
		UUID id = creerClinique("metier-garage", "Garage", 2, 180);
		proprietaire.update("UPDATE tenant SET metier = 'garage' WHERE id = ?", id);
		assertThat(cliniques.parId(id).metier()).isEqualTo(Metier.GARAGE);
	}

	/**
	 * La seconde vitrine est servie, sans authentification, et elle nomme son
	 * monde.
	 *
	 * <p>Le HTML lu ici est le PRÉ-RENDU, pas le composant : une coquille
	 * React vide répondrait 200 et passerait un test qui ne regarde que le
	 * code HTTP — un prospect sur un réseau lent, lui, n'y lirait rien.
	 */
	@Test
	@DisplayName("la vitrine garage est servie et nomme le garage")
	void laVitrineGarageEstServie() throws Exception {
		http.perform(get("/garage")).andExpect(status().isOk());
		String page = java.nio.file.Files.readString(
				java.nio.file.Path.of("src/main/resources/static/app/garage.html"),
				java.nio.charset.StandardCharsets.UTF_8);
		assertThat(page).contains("garage");
		assertThat(page).doesNotContain("vétérinaire");
		assertThat(page).doesNotContain("clinique");
		assertThat(page).doesNotContain("animal");
		// Le pré-rendu a bien eu lieu : sans lui, le corps ne porte que le
		// conteneur vide et aucun titre.
		assertThat(page).contains("<h1");
	}
}
