package ai.attenso.courriel;

import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Câblage du client HTTP de Brevo, séparé de l'adaptateur.
 *
 * <p>Séparé pour la même raison que le câblage d'Octopush : un adaptateur qui
 * pose lui-même sa fabrique de requêtes ne peut pas être testé contre un
 * serveur simulé, puisque la fabrique du test se ferait écraser.
 *
 * <p><strong>Les délais sont courts et ce n'est pas un réglage de confort.</strong>
 * L'envoi tourne sur l'exécuteur différé de la demande d'oubli. Sans plafond,
 * une connexion qui n'aboutit pas y reste deux minutes et demie et les demandes
 * suivantes attendent derrière — c'est exactement la panne mesurée en
 * production le 2026-12-01.
 */
@Configuration
@ConditionalOnProperty(name = "attenso.courriel.transport", havingValue = "brevo")
public class ConfigurationBrevo {

	private static final Duration CONNEXION = Duration.ofSeconds(5);

	private static final Duration LECTURE = Duration.ofSeconds(10);

	/**
	 * Construit le client même sans clé, délibérément.
	 *
	 * <p>Le démarrage n'échoue pas quand la clé manque, contrairement au
	 * câblage d'Octopush : la doctrine de ce module est qu'une installation
	 * sans courriel fonctionne et le dit, elle perd seulement la récupération
	 * de mot de passe. Faire tomber le démarrage transformerait une clé
	 * oubliée en service entièrement indisponible. {@link CourrielBrevo}
	 * refuse l'envoi avant tout appel, donc aucune requête ne part avec un
	 * en-tête vide.
	 */
	@Bean
	RestClient clientBrevo(ProprietesBrevo proprietes) {
		SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
		fabrique.setConnectTimeout(ou(proprietes.delaiConnexion(), CONNEXION));
		fabrique.setReadTimeout(ou(proprietes.delaiLecture(), LECTURE));
		return RestClient.builder()
				.baseUrl(proprietes.url())
				.requestFactory(fabrique)
				.defaultHeader("api-key", proprietes.cleFournie() ? proprietes.cle() : "")
				.build();
	}

	private static Duration ou(Duration configure, Duration parDefaut) {
		return configure != null ? configure : parDefaut;
	}
}
