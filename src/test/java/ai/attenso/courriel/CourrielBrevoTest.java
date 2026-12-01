package ai.attenso.courriel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * L'adaptateur contre un serveur simulé. Aucun appel réel : une clé d'API
 * valide enverrait de vrais courriels, et un test qui écrit à des inconnus est
 * un test qu'on finit par désactiver.
 */
class CourrielBrevoTest {

	private static final String RACINE = "https://api.brevo.test";

	private static final String URL = RACINE + "/v3/smtp/email";

	private static final String DESTINATAIRE = "veterinaire@clinique-des-cerisiers.test";

	private MockRestServiceServer brevo;

	private CourrielBrevo poste;

	private ListAppender<ILoggingEvent> collecteur;

	@BeforeEach
	void preparer() {
		this.poste = construire("cle-de-test", "accueil@attenso.test");
		this.collecteur = new ListAppender<>();
		this.collecteur.start();
		journal().addAppender(this.collecteur);
	}

	@AfterEach
	void ranger() {
		journal().detachAppender(this.collecteur);
	}

	private static Logger journal() {
		return (Logger) LoggerFactory.getLogger(CourrielBrevo.class);
	}

	private CourrielBrevo construire(String cle, String expediteur) {
		RestClient.Builder constructeur = RestClient.builder()
				.baseUrl(RACINE)
				.defaultHeader("api-key", cle == null ? "" : cle);
		this.brevo = MockRestServiceServer.bindTo(constructeur).build();
		return new CourrielBrevo(constructeur.build(),
				new ProprietesCourriel(expediteur, "Attenso", ""),
				new ProprietesBrevo(RACINE, cle, Duration.ofSeconds(5),
						Duration.ofSeconds(10)));
	}

	private List<String> messages() {
		return collecteur.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
	}

	@Test
	@DisplayName("un envoi réussi poste le texte sur /v3/smtp/email avec la clé en en-tête")
	void envoiReussi() {
		brevo.expect(requestTo(URL))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("api-key", "cle-de-test"))
				.andExpect(jsonPath("$.sender.email").value("accueil@attenso.test"))
				.andExpect(jsonPath("$.to[0].email").value(DESTINATAIRE))
				.andExpect(jsonPath("$.subject").value("Réinitialiser votre mot de passe"))
				.andExpect(jsonPath("$.textContent").value("https://attenso.test/r/aZ9k2Lm4"))
				.andRespond(withStatus(HttpStatus.CREATED)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"messageId\":\"<202612010001@smtp-brevo.com>\"}"));

		boolean parti = poste.envoyer(DESTINATAIRE, "Réinitialiser votre mot de passe",
				"https://attenso.test/r/aZ9k2Lm4");

		assertThat(parti).isTrue();
		brevo.verify();
	}

	/**
	 * Le nom d'expéditeur, et pourquoi il compte plus que l'adresse ici.
	 *
	 * <p>Sans domaine authentifié, Brevo réécrit SILENCIEUSEMENT le domaine
	 * d'expédition en « brevosend.com » : le destinataire ne voit qu'un
	 * sous-domaine numérique inconnu, la signature visuelle d'un hameçonnage.
	 * Constaté sur un courriel réellement reçu le 2026-12-01. Le nom est la
	 * seule part de l'identité d'expéditeur qui nous reste, et la plupart des
	 * clients de messagerie l'affichent AVANT l'adresse.
	 */
	@Test
	@DisplayName("l'envoi porte le nom d'expéditeur à côté de l'adresse")
	void lEnvoiPorteLeNom() {
		brevo.expect(requestTo(URL))
				.andExpect(jsonPath("$.sender.name").value("Attenso"))
				.andExpect(jsonPath("$.sender.email").value("accueil@attenso.test"))
				.andRespond(withStatus(HttpStatus.CREATED)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"messageId\":\"<x@smtp-brevo.com>\"}"));

		poste.envoyer(DESTINATAIRE, "Sujet", "Corps");

		brevo.verify();
	}

	/** Un nom vide n'est pas un nom : l'envoyer afficherait « <> » chez Brevo. */
	@Test
	@DisplayName("sans nom posé, la charge ne porte aucun champ de nom")
	void sansNomAucunChamp() {
		RestClient.Builder constructeur = RestClient.builder()
				.baseUrl(RACINE).defaultHeader("api-key", "cle-de-test");
		MockRestServiceServer serveur = MockRestServiceServer.bindTo(constructeur).build();
		CourrielBrevo sansNom = new CourrielBrevo(constructeur.build(),
				new ProprietesCourriel("accueil@attenso.test", "  ", ""),
				new ProprietesBrevo(RACINE, "cle-de-test", Duration.ofSeconds(5),
						Duration.ofSeconds(10)));

		serveur.expect(requestTo(URL))
				.andExpect(jsonPath("$.sender.name").doesNotExist())
				.andExpect(jsonPath("$.sender.email").value("accueil@attenso.test"))
				.andRespond(withStatus(HttpStatus.CREATED)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"messageId\":\"<x@smtp-brevo.com>\"}"));

		sansNom.envoyer(DESTINATAIRE, "Sujet", "Corps");

		serveur.verify();
	}

	/**
	 * La forme RFC 5322, partagée avec le transport SMTP : les deux transports
	 * doivent présenter la MÊME identité, sinon elle dépend du chemin pris.
	 */
	@Test
	@DisplayName("l'expéditeur affiché est « Nom <adresse> », et l'adresse seule sans nom")
	void expediteurAffiche() {
		assertThat(new ProprietesCourriel("a@b.test", "Attenso", "").expediteurAffiche())
				.isEqualTo("Attenso <a@b.test>");
		assertThat(new ProprietesCourriel("a@b.test", "  ", "").expediteurAffiche())
				.isEqualTo("a@b.test");
		assertThat(new ProprietesCourriel("a@b.test", null, "").expediteurAffiche())
				.isEqualTo("a@b.test");
	}

	@Test
	@DisplayName("le corps ne porte PAS de HTML : l'interface ne promet que du texte")
	void aucunHtmlDansLaCharge() {
		brevo.expect(requestTo(URL))
				.andExpect(jsonPath("$.htmlContent").doesNotExist())
				.andExpect(jsonPath("$.templateId").doesNotExist())
				.andRespond(withStatus(HttpStatus.CREATED)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"messageId\":\"<x@smtp-brevo.com>\"}"));

		poste.envoyer(DESTINATAIRE, "Sujet", "Corps");

		brevo.verify();
	}

	@Test
	@DisplayName("un refus de Brevo rend faux et journalise SON motif, pas un code HTTP nu")
	void refusJournaliseLeMotif() {
		brevo.expect(requestTo(URL)).andRespond(withBadRequest()
				.contentType(MediaType.APPLICATION_JSON)
				.body("{\"code\":\"invalid_parameter\","
						+ "\"message\":\"sender email is not verified\"}"));

		boolean parti = poste.envoyer(DESTINATAIRE, "Sujet", "Corps");

		assertThat(parti).isFalse();
		assertThat(messages()).anySatisfy(ligne ->
				assertThat(ligne).contains("sender email is not verified"));
	}

	/**
	 * La propriété que {@code CourrielSmtp} portait déjà en commentaire, et que
	 * rien ne gardait : l'adresse d'un client ne doit pas finir dans un journal
	 * d'erreurs, qui part souvent ailleurs que sur la machine qui l'a écrit.
	 */
	@Test
	@DisplayName("ni le destinataire ni la clé n'apparaissent dans le journal d'un refus")
	void refusNeDivulguePasLeDestinataire() {
		brevo.expect(requestTo(URL)).andRespond(withBadRequest()
				.contentType(MediaType.APPLICATION_JSON)
				.body("{\"message\":\"sender email is not verified\"}"));

		poste.envoyer(DESTINATAIRE, "Sujet", "Corps");

		assertThat(messages())
				.as("le journal doit avoir quelque chose à dire, sinon la garde "
						+ "passerait sur une absence de journalisation")
				.isNotEmpty();
		assertThat(messages()).noneSatisfy(ligne -> {
			assertThat(ligne).contains(DESTINATAIRE);
		});
		assertThat(messages()).noneSatisfy(ligne -> {
			assertThat(ligne).contains("cle-de-test");
		});
	}

	@Test
	@DisplayName("sans clé d'API, l'envoi est éteint et AUCUNE requête ne part")
	void sansCleAucuneRequete() {
		CourrielBrevo eteint = construire(null, "accueil@attenso.test");

		assertThat(eteint.actif()).isFalse();
		assertThat(eteint.envoyer(DESTINATAIRE, "Sujet", "Corps")).isFalse();
		// Aucune attente déclarée : verify() rougit si une requête est partie.
		brevo.verify();
	}

	@Test
	@DisplayName("sans expéditeur, l'envoi est éteint même avec une clé valide")
	void sansExpediteurAucuneRequete() {
		CourrielBrevo eteint = construire("cle-de-test", "");

		assertThat(eteint.actif()).isFalse();
		assertThat(eteint.envoyer(DESTINATAIRE, "Sujet", "Corps")).isFalse();
		brevo.verify();
	}

	/**
	 * Garde contre la régression la plus tentante : réutiliser
	 * {@code ProprietesCourriel.actif()}, qui exige un hôte SMTP. L'API serait
	 * alors éteinte au motif que le transport qu'elle remplace n'est pas
	 * configuré — exactement l'état laissé en production, où {@code SMTP_HOTE}
	 * est vide.
	 */
	@Test
	@DisplayName("l'API reste active alors que l'hôte SMTP est vide")
	void actifSansHoteSmtp() {
		ProprietesCourriel sansHote = new ProprietesCourriel("accueil@attenso.test", "Attenso", "");

		assertThat(sansHote.actif())
				.as("décor du test : l'hôte SMTP doit bien être vide")
				.isFalse();
		assertThat(poste.actif()).isTrue();
	}
}
