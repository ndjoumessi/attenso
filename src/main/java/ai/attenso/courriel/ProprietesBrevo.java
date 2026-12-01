package ai.attenso.courriel;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Accès à l'API HTTP de Brevo.
 *
 * <p>Pas de validation déclarative, pour la même raison que
 * {@code ProprietesOctopush} : ces propriétés se chargent aussi quand le
 * transport est SMTP, où une clé vide est parfaitement normale.
 *
 * @param url            racine de l'API. Configurable pour une seule raison :
 *                       les tests doivent pouvoir la pointer sur un serveur
 *                       simulé, sinon ils partent chez un prestataire réel.
 * @param cle            clé d'API, passée en en-tête {@code api-key}. Vide,
 *                       l'envoi est éteint — et le démarrage le dit.
 * @param delaiConnexion plafond d'établissement de la connexion.
 * @param delaiLecture   plafond d'attente de la réponse.
 */
@ConfigurationProperties("attenso.brevo")
public record ProprietesBrevo(String url, String cle, Duration delaiConnexion,
		Duration delaiLecture) {

	/** Vrai quand une clé est posée : sans elle, aucun appel n'est tenté. */
	public boolean cleFournie() {
		return cle != null && !cle.isBlank();
	}
}
