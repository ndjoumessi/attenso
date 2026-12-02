package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.attenso.facturation.FacturationDao;
import ai.attenso.facturation.Palier;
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
	FacturationDao facturation;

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
	 * La vitrine du garage est servie, sans authentification, et elle nomme son
	 * monde.
	 *
	 * <p>Le HTML lu ici est le PRÉ-RENDU, pas le composant : une coquille
	 * React vide répondrait 200 et passerait un test qui ne regarde que le
	 * code HTTP — un prospect sur un réseau lent, lui, n'y lirait rien.
	 */
	@Test
	@DisplayName("la vitrine garage est servie et nomme le garage")
	void laVitrineGarageEstServie() throws Exception {
		String page = preRenduServiPar("/garage", "garage.html");
		assertThat(page).contains("garage");
		assertThat(page).contains("Pas debout devant votre comptoir.");
		assertThat(page).doesNotContain("Pas entassés dans votre salle.");
		// Le PONT vers l'autre vitrine nomme l'autre métier, et c'est son
		// objet : « Vous êtes vétérinaire ? Attenso existe aussi pour les
		// cliniques. » Sans lui, un vétérinaire arrivé ici n'aurait aucun
		// retour. Il est retiré de la page AVANT le reste des vérifications,
		// et sa présence est exigée juste après : l'exemption ne peut pas
		// couvrir une page qui aurait perdu son panneau.
		assertThat(page).contains("Attenso existe aussi pour les cliniques");
		String horsPont = page.replaceAll(
				"Vous êtes v[^<]*<a[^>]*>Attenso existe aussi pour les cliniques</a>", "");
		assertThat(horsPont).doesNotContain("vétérinaire");
		assertThat(horsPont).doesNotContain("clinique");
		assertThat(horsPont).doesNotContain("animal");
		// Le pré-rendu a bien eu lieu : sans lui, le corps ne porte que le
		// conteneur vide et aucun titre.
		assertThat(page).contains("<h1");
	}

	private String demandeInscription(String nom, String email, String metier) {
		String champMetier = metier == null ? "" : ",\"metier\":\"" + metier + "\"";
		return """
				{"nom":"%s","email":"%s",
				 "motDePasse":"un-mot-de-passe-assez-long",
				 "palier":"COMPTOIR","avecEcran":false,
				 "cgvAcceptees":true%s}
				""".formatted(nom, email, champMetier);
	}

	private String metierEnBase(String nom) {
		return proprietaire.queryForObject(
				"SELECT metier FROM tenant WHERE nom = ?", String.class, nom);
	}

	/**
	 * Le métier vient de la VITRINE d'où l'on arrive, porté par le formulaire.
	 * Un garagiste qui vient de `/garage` s'inscrit en garage sans y penser —
	 * c'est le seul moyen de ne pas ajouter un choix de plus à un formulaire
	 * dont chaque champ fait abandonner une part des inscrits.
	 */
	@Test
	@DisplayName("une inscription venue de la vitrine garage crée un locataire garage")
	void uneInscriptionGarageCreeUnGarage() throws Exception {
		http.perform(post("/api/inscription").contentType(MediaType.APPLICATION_JSON)
						.content(demandeInscription("Garage des Tilleuls",
								"a@garage-tilleuls.fr", "garage")))
				.andExpect(status().isCreated());
		assertThat(metierEnBase("Garage des Tilleuls")).isEqualTo("garage");
	}

	/**
	 * Un critère de fin de la spec que personne ne vérifiait : « l'inscription
	 * en ligne depuis cette vitrine crée un locataire du bon métier ».
	 */
	@Test
	@DisplayName("une inscription contrôle technique crée un contrôle technique")
	void uneInscriptionControleTechniqueCreeUnControleTechnique() throws Exception {
		http.perform(post("/api/inscription").contentType(MediaType.APPLICATION_JSON)
						.content(demandeInscription("Centre de Contrôle des Acacias",
								"a@ct-acacias.fr", "controle-technique")))
				.andExpect(status().isCreated());
		assertThat(metierEnBase("Centre de Contrôle des Acacias"))
				.isEqualTo("controle-technique");
	}

	/**
	 * Sans métier, vétérinaire : c'est l'audience installée, et la racine de
	 * la vitrine est la sienne. Un champ absent ne doit pas faire échouer une
	 * inscription — un client de la version précédente poste encore sans.
	 */
	@Test
	@DisplayName("une inscription sans métier crée un vétérinaire")
	void uneInscriptionSansMetierCreeUnVeterinaire() throws Exception {
		http.perform(post("/api/inscription").contentType(MediaType.APPLICATION_JSON)
						.content(demandeInscription("Clinique des Lilas",
								"a@lilas.fr", null)))
				.andExpect(status().isCreated());
		assertThat(metierEnBase("Clinique des Lilas")).isEqualTo("veterinaire");
	}

	/**
	 * Un métier hors énuméré est refusé AVANT l'écriture : un locataire dont
	 * le métier ne se relit pas est inutilisable, et la contrainte en base ne
	 * dirait rien d'exploitable au client.
	 */
	@Test
	@DisplayName("un métier inconnu posté à l'inscription est refusé, et rien n'est créé")
	void unMetierInconnuEstRefuse() throws Exception {
		http.perform(post("/api/inscription").contentType(MediaType.APPLICATION_JSON)
						.content(demandeInscription("Boulangerie Dupont",
								"a@boulangerie.fr", "boulangerie")))
				.andExpect(status().isBadRequest());
		assertThat(proprietaire.queryForObject(
				"SELECT count(*) FROM tenant WHERE nom = ?", Integer.class,
				"Boulangerie Dupont")).isZero();
	}

	/**
	 * Un garagiste ne doit pas acheter une formule « Clinique ».
	 *
	 * <p>La vitrine garage annonce « Atelier » à 149 € ; un clic plus tard, le
	 * formulaire d'inscription proposait une case « Clinique » au même prix.
	 * Même tunnel, deux noms.
	 *
	 * <p>Le libellé vient du SERVEUR et non d'une table recopiée côté front :
	 * c'est ce que le commentaire de {@code formats.js} prévoyait — « si un
	 * palier devait un jour s'appeler autrement que sa constante, c'est le
	 * serveur qui enverrait le libellé ».
	 */
	@Test
	@DisplayName("les paliers s'annoncent sous le nom du métier demandé")
	void lesPaliersSannoncentSousLeNomDuMetier() throws Exception {
		assertThat(nomDuPalierMoyen("/api/inscription/paliers?metier=garage"))
				.isEqualTo("Atelier");
		assertThat(nomDuPalierMoyen("/api/inscription/paliers?metier=veterinaire"))
				.isEqualTo("Clinique");
		// « Centre » et non « Clinique » : l'établissement d'un centre de
		// contrôle technique EST un centre, donc le palier HAUT se renomme
		// aussi, en « Multisite ».
		assertThat(nomDuPalierMoyen("/api/inscription/paliers?metier=controle-technique"))
				.isEqualTo("Centre");
		// Sans paramètre, le vétérinaire : la racine du site est la sienne.
		assertThat(nomDuPalierMoyen("/api/inscription/paliers")).isEqualTo("Clinique");
		// Un métier illisible ne casse pas une page de vente : elle parle.
		assertThat(nomDuPalierMoyen("/api/inscription/paliers?metier=boulangerie"))
				.isEqualTo("Clinique");
	}

	private String nomDuPalierMoyen(String url) throws Exception {
		String corps = http.perform(get(url))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		for (var palier : json.readTree(corps).get("paliers")) {
			if ("CLINIQUE".equals(palier.get("nom").asText())) {
				return palier.get("nomAffiche").asText();
			}
		}
		throw new AssertionError("le palier CLINIQUE n'est pas dans la réponse");
	}

	/**
	 * Le même libellé sur le tableau de bord : « Formule Clinique — 120
	 * visites ce mois » s'affichait en permanence chez un garagiste, dans un
	 * écran par ailleurs lexicalisé.
	 */
	@Test
	@DisplayName("la facturation annonce le palier sous le nom du métier du locataire")
	void laFacturationAnnonceLePalierSousLeNomDuMetier() throws Exception {
		UUID id = creerClinique("metier-factu", "Garage Pico", 2, 180);
		proprietaire.update("UPDATE tenant SET metier = 'garage' WHERE id = ?", id);
		creerUtilisateur(id, "gerant@metier-factu.fr", MDP, Role.GERANT);
		// Le RLS exige un locataire lié : sans contexte, la politique refuse
		// l'insertion, et c'est la preuve que la seconde barrière fonctionne.
		ai.attenso.tenant.ContexteTenant.executer(id,
				() -> facturation.souscrire(id, Palier.CLINIQUE, aujourdhui()));
		String jeton = json.readTree(
						corpsConnexion("metier-factu", "gerant@metier-factu.fr"))
				.get("jeton").asText();
		String corps = http.perform(get("/api/facturation")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(json.readTree(corps).get("palierAffiche").asText())
				.isEqualTo("Atelier");
	}

	/**
	 * Un abonnement qui s'arrête pose {@code actif = false} sans révoquer les
	 * sessions ouvertes. La tablette garde un jeton valide, et son gérant doit
	 * pouvoir ouvrir « Mon compte » pour changer son mot de passe.
	 *
	 * <p>Lire le locataire par le chemin ordinaire y rendait un 404 — une
	 * régression introduite en ajoutant le métier à cette vue, sur un chemin
	 * qui ne touchait pas la base auparavant.
	 */
	@Test
	@DisplayName("le compte reste lisible pour un locataire désactivé dont la session vit")
	void leCompteResteLisiblePourUnLocataireDesactive() throws Exception {
		UUID id = creerClinique("metier-ferme", "Clinique", 2, 180);
		creerUtilisateur(id, "gerant@metier-ferme.fr", MDP, Role.GERANT);
		String jeton = json.readTree(
						corpsConnexion("metier-ferme", "gerant@metier-ferme.fr"))
				.get("jeton").asText();
		proprietaire.update("UPDATE tenant SET actif = false WHERE id = ?", id);
		String corps = http.perform(get("/api/compte")
						.header("Authorization", "Bearer " + jeton))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(json.readTree(corps).get("email").asText())
				.isEqualTo("gerant@metier-ferme.fr");
	}

	/**
	 * Le miroir, côté base : la contrainte accepte chaque métier de l'énuméré.
	 *
	 * <p>Écrit comme un ESSAI D'ÉCRITURE et non comme une lecture de
	 * `V23__metier.sql` : un troisième métier viendrait par une migration
	 * suivante qui refait la contrainte, et une garde qui lit V23 serait
	 * fausse ce jour-là. Ce qui compte, c'est que la base l'accepte, quelle
	 * que soit la migration qui l'y autorise.
	 */
	@Test
	@DisplayName("la base accepte chaque métier de l'énuméré")
	void laBaseAccepteChaqueMetier() {
		UUID id = creerClinique("metier-miroir", "Établissement", 2, 180);
		for (Metier metier : Metier.values()) {
			proprietaire.update("UPDATE tenant SET metier = ? WHERE id = ?",
					metier.valeurBase(), id);
			assertThat(cliniques.parId(id).metier())
					.as("la base refuse « %s », ou le relit autrement",
							metier.valeurBase())
					.isEqualTo(metier);
		}
	}

	/**
	 * La page des cliniques a sa propre adresse, et elle est publique.
	 *
	 * <p>Le HTML vérifié est celui de la RÉPONSE, et c'est le pré-rendu : une
	 * coquille React vide répondrait 200 et passerait un test qui ne regarde
	 * que le code HTTP.
	 *
	 * <p>Le discriminant est le titre, pas le mot « clinique » : `garage.html`
	 * contient « cliniques » dans son pont vers l'autre vitrine, donc une
	 * route qui servirait la mauvaise page passerait. Les deux titres ne se
	 * recouvrent que sur leur première ligne.
	 */
	@Test
	@DisplayName("la vitrine vétérinaire est servie et nomme la clinique")
	void laVitrineVeterinaireEstServie() throws Exception {
		String page = preRenduServiPar("/veterinaire", "veterinaire.html");
		assertThat(page).contains("<h1");
		assertThat(page).contains("Pas entassés dans votre salle.");
		assertThat(page).doesNotContain("Pas debout devant votre comptoir.");
	}

	/**
	 * La troisième vitrine, et la cible de son {@code forward:}.
	 *
	 * <p>La route a été écrite par copie de {@code garage()}, donc c'est la
	 * plus exposée à garder sa cible d'origine. Mutation mesurée :
	 * {@code forward:/app/garage.html} laissait {@code hub.test.js},
	 * {@code routes-publiques.test.js}, {@code PrixAfficheTest} et
	 * {@code RetourDuMetierTest} TOUS VERTS — les uns lisent la route, les
	 * autres la configuration, les derniers le fichier sur le disque, et aucun
	 * ne demande la page au serveur. Un prospect qui clique « Je suis
	 * contrôleur technique » aurait reçu la page du garage.
	 *
	 * <p>Les trois titres seconds ne se recouvrent nulle part : c'est ce qui
	 * rend l'erreur de cible détectable.
	 */
	@Test
	@DisplayName("la vitrine du contrôle technique est servie et nomme le centre")
	void laVitrineControleTechniqueEstServie() throws Exception {
		String page = preRenduServiPar("/controle-technique", "controle-technique.html");
		assertThat(page).contains("<h1");
		assertThat(page).contains("Pas assis dans votre hall.");
		assertThat(page).doesNotContain("Pas debout devant votre comptoir.");
		assertThat(page).doesNotContain("Pas entassés dans votre salle.");
		// La maquette parle SA langue : le mot du garage n'y est pas.
		assertThat(page).contains("Contrôle médian");
		assertThat(page).doesNotContain("Intervention médiane");
	}

	/**
	 * La page que le serveur DÉCIDE de servir pour cette adresse, puis le
	 * pré-rendu qu'elle porte. Deux propriétés, deux sources.
	 *
	 * <p>Les deux gardes de vitrine lisaient le fichier du disque après avoir
	 * vérifié le seul code HTTP : deux assertions qui ne portaient pas sur la
	 * même chose. Mutation mesurée : `ControleurPages.veterinaire()` renvoyant
	 * `forward:/app/garage.html` laissait ce fichier 16/16 vert — `/veterinaire`
	 * servait la page de vente du garage à un vétérinaire, et rien ne bronchait.
	 *
	 * <p>Lire le corps de la réponse ne marche PAS ici, et c'est mesuré : le
	 * contrôleur répond `forward:`, que MockMvc enregistre sans l'exécuter, de
	 * sorte que `getContentAsString()` rend une chaîne vide. L'adresse du
	 * `forward` est donc ce que la route décide, et c'est elle qui est gardée ;
	 * le contenu reste vérifié sur l'ARTEFACT, qui est ce que la construction
	 * a produit — une coquille React vide y serait visible.
	 */
	private String preRenduServiPar(String route, String fichier) throws Exception {
		http.perform(get(route))
				.andExpect(status().isOk())
				.andExpect(forwardedUrl("/app/" + fichier));
		return java.nio.file.Files.readString(
				java.nio.file.Path.of("src/main/resources/static/app/" + fichier),
				java.nio.charset.StandardCharsets.UTF_8);
	}
}
