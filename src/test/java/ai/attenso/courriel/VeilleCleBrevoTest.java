package ai.attenso.courriel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import ai.attenso.courriel.VeilleCleBrevo.Verdict;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * La sonde qui réarme la clé, contre un serveur simulé.
 *
 * <p>Ce que ces gardes protègent tient en une phrase : une sonde qui croit
 * réarmer la clé sans la réarmer est pire que pas de sonde du tout, parce
 * qu'elle rassure.
 */
class VeilleCleBrevoTest {

	private static final String RACINE = "https://api.brevo.test";

	private MockRestServiceServer brevo;

	private VeilleCleBrevo veille;

	private VeilleCleBrevo construire(String cle) {
		RestClient.Builder constructeur = RestClient.builder()
				.baseUrl(RACINE)
				.defaultHeader("api-key", cle == null ? "" : cle);
		this.brevo = MockRestServiceServer.bindTo(constructeur).build();
		RestClient client = constructeur.build();
		ProprietesBrevo proprietes = new ProprietesBrevo(RACINE, cle,
				Duration.ofSeconds(5), Duration.ofSeconds(10));
		CourrielBrevo poste = new CourrielBrevo(client,
				new ProprietesCourriel("accueil@attenso.test", "Attenso", ""), proprietes);
		return new VeilleCleBrevo(client, poste);
	}

	@Test
	@DisplayName("un appel réussi rend VIVANTE et porte la clé en en-tête")
	void appelReussi() {
		veille = construire("cle-de-test");
		brevo.expect(requestTo(RACINE + "/v3/smtp/templates?limit=1"))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("api-key", "cle-de-test"))
				.andRespond(withStatus(HttpStatus.OK)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"count\":0,\"templates\":[]}"));

		assertThat(veille.veiller()).isEqualTo(Verdict.VIVANTE);
		brevo.verify();
	}

	/**
	 * La garde qui porte le raisonnement du fichier : la clé est restreinte aux
	 * courriels transactionnels. Un appel hors de ce périmètre — {@code
	 * /v3/account} est le réflexe naturel — serait REFUSÉ, et un refus n'est
	 * pas une utilisation. La sonde croirait réarmer la clé sans rien réarmer.
	 */
	@Test
	@DisplayName("la sonde appelle une route transactionnelle, pas le compte")
	void resteDansLePerimetreDeLaCle() {
		veille = construire("cle-de-test");
		brevo.expect(requestTo(org.hamcrest.Matchers.startsWith(RACINE + "/v3/smtp/")))
				.andRespond(withStatus(HttpStatus.OK)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"count\":0}"));

		veille.veiller();

		brevo.verify();
	}

	@Test
	@DisplayName("un refus de Brevo rend REFUSEE : la clé est morte, pas le réseau")
	void refusRendRefusee() {
		veille = construire("cle-expiree");
		brevo.expect(requestTo(RACINE + "/v3/smtp/templates?limit=1"))
				.andRespond(withUnauthorizedRequest()
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"code\":\"unauthorized\",\"message\":\"Key not found\"}"));

		assertThat(veille.veiller()).isEqualTo(Verdict.REFUSEE);
	}

	@Test
	@DisplayName("sans clé, la sonde ne tente AUCUN appel et rend ETEINTE")
	void eteinteNeTenteRien() {
		veille = construire(null);

		assertThat(veille.veiller()).isEqualTo(Verdict.ETEINTE);
		// Aucune attente déclarée : verify() rougit si une requête est partie.
		brevo.verify();
	}

	/**
	 * Distinguer les deux échecs n'est pas un raffinement : REFUSEE veut dire
	 * « la clé est morte, agis maintenant » et sort une ERROR ; INJOIGNABLE
	 * veut dire « on ne sait pas » et sort un WARN. Les confondre, c'est soit
	 * crier au loup à chaque hoquet réseau, soit taire une clé morte.
	 */
	@Test
	@DisplayName("un réseau muet rend INJOIGNABLE, et surtout pas REFUSEE")
	void reseauMuetRendInjoignable() {
		veille = construire("cle-de-test");
		brevo.expect(requestTo(RACINE + "/v3/smtp/templates?limit=1"))
				.andRespond(requete -> {
					throw new java.io.IOException("connexion coupée");
				});

		assertThat(veille.veiller()).isEqualTo(Verdict.INJOIGNABLE);
	}

	/**
	 * La fréquence, et non l'orthographe du cron.
	 *
	 * <p>Une garde sur la chaîne littérale rougirait sur une réécriture
	 * équivalente et resterait verte sur « 0 0 5 1 &#42;/3 * », qui est
	 * trimestriel — c'est-à-dire exactement la valeur qui perdrait la clé.
	 * Celle-ci lit le défaut dans le fichier, le fait parser par Spring, et
	 * mesure l'écart réel entre deux déclenchements.
	 */
	@Test
	@DisplayName("le cran par défaut laisse une marge confortable sous les 90 jours")
	void laFrequenceLaisseDeLaMarge() throws Exception {
		String fichier = java.nio.file.Files.readString(
				java.nio.file.Path.of("src/main/resources/application.properties"),
				java.nio.charset.StandardCharsets.UTF_8);
		java.util.regex.Matcher m = java.util.regex.Pattern.compile(
				"^attenso\\.brevo\\.cron-veille=\\$\\{[A-Z_]+:([^}]+)}$",
				java.util.regex.Pattern.MULTILINE).matcher(fichier);

		assertThat(m.find())
				.as("aucune ligne « attenso.brevo.cron-veille » lue : le motif est "
						+ "cassé, et la garde passerait sur un fichier qui n'en a pas")
				.isTrue();

		org.springframework.scheduling.support.CronExpression cron =
				org.springframework.scheduling.support.CronExpression.parse(m.group(1));
		LocalDateTime premier = cron.next(LocalDateTime.of(2027, 1, 1, 0, 0));
		LocalDateTime second = cron.next(premier);

		assertThat(Duration.between(premier, second))
				.as("la clé Brevo meurt après 90 jours sans appel : un cran de "
						+ "%s ne laisse aucune marge pour une panne passagère",
						Duration.between(premier, second))
				.isLessThanOrEqualTo(Duration.ofDays(30));
	}
}
