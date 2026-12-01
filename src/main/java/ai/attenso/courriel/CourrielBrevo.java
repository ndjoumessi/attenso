package ai.attenso.courriel;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Envoi par l'API HTTP de Brevo, sur le port 443.
 *
 * <p><strong>Pourquoi une API et non plus seulement SMTP.</strong> Mesuré en
 * production le 2026-12-01 : l'hébergeur bloque le SMTP sortant. Quatre essais,
 * trois hôtes, le port 2525 compris — celui que l'industrie expose justement
 * parce que les autres sont bloqués. Un même hôte qui répondait une heure plus
 * tôt ne répondait plus ensuite : ce n'est ni le mot de passe, ni le
 * fournisseur, ni la délivrabilité. Le port 443 est le seul chemin qui reste.
 *
 * <p><strong>Pourquoi Brevo et pas un autre.</strong> Société française, serveurs
 * dans l'Union — OVH en France et en Allemagne, Google Cloud en Belgique. Le
 * choix s'est fait contre deux candidats : Scaleway TEM, dont la chaîne de
 * sous-traitance est la plus propre des trois, refuse d'envoyer depuis un
 * domaine non authentifié SPF/DKIM, et {@code attenso.fr} n'est pas déposé ;
 * Mailjet n'apportait rien de plus que Brevo et dépend du même Google Cloud.
 * Brevo accepte un expéditeur unique vérifié, donc fonctionne sans domaine.
 *
 * <p><strong>Ce que ça coûte à la politique de confidentialité, et qu'il ne faut
 * pas taire.</strong> L'annexe des sous-traitants de Brevo liste Brevo Inc.
 * (États-Unis) pour le support et la maintenance, sous clauses contractuelles
 * types. Le chemin d'envoi reste dans l'Union, mais la promesse « aucun
 * prestataire hors Union » n'est plus littéralement vraie au second rang : la
 * politique nomme donc Brevo et cette réserve. Le jour où {@code attenso.fr}
 * existe, Scaleway TEM permettrait de reprendre la promesse stricte — et
 * l'interface {@link ServiceCourriel} est là pour que ce remplacement ne touche
 * rien d'autre que ce fichier.
 *
 * <p>Éteint par défaut, comme le push et la souscription.
 */
@Component
@ConditionalOnProperty(name = "attenso.courriel.transport", havingValue = "brevo")
public class CourrielBrevo implements ServiceCourriel {

	private static final Logger JOURNAL = LoggerFactory.getLogger(CourrielBrevo.class);

	private final RestClient client;

	private final ProprietesCourriel courriel;

	private final ProprietesBrevo brevo;

	public CourrielBrevo(@Qualifier("clientBrevo") RestClient client,
			ProprietesCourriel courriel, ProprietesBrevo brevo) {
		this.client = client;
		this.courriel = courriel;
		this.brevo = brevo;
		if (actif()) {
			JOURNAL.info("envoi de courriels actif par l'API Brevo, expéditeur {}",
					courriel.expediteur());
		}
		else {
			JOURNAL.info("envoi de courriels inactif : la récupération de mot de passe "
					+ "sera refusée, le reste du service fonctionne");
		}
	}

	@Override
	public boolean envoyer(String destinataire, String sujet, String corps) {
		if (!actif()) {
			return false;
		}

		Map<String, Object> charge = Map.of(
				// Le NOM compte plus que l'adresse ici : sans domaine
				// authentifié, Brevo réécrit le domaine en « brevosend.com »,
				// et le destinataire ne voit qu'un sous-domaine numérique.
				// Le nom est la seule part de l'identité qu'on maîtrise.
				"sender", nomEtAdresse(),
				"to", List.of(Map.of("email", destinataire)),
				"subject", sujet,
				// Texte seul : l'interface ne promet pas de HTML, et un
				// courriel de récupération n'a rien à mettre en forme.
				"textContent", corps);

		try {
			client.post()
					.uri("/v3/smtp/email")
					.contentType(MediaType.APPLICATION_JSON)
					.body(charge)
					.retrieve()
					.toBodilessEntity();
			return true;
		}
		catch (RestClientResponseException refus) {
			// Ni le destinataire ni la clé n'apparaissent dans le journal : le
			// premier est l'adresse d'un client, et un journal d'erreurs finit
			// souvent ailleurs que sur la machine qui l'a écrit. Le corps de la
			// réponse de Brevo, lui, est la seule chose qui dise « expéditeur
			// non vérifié » plutôt qu'un code HTTP nu.
			JOURNAL.error("Brevo refuse l'envoi : {} {}", refus.getStatusCode(),
					resumer(refus.getResponseBodyAsString()));
			return false;
		}
		catch (RestClientException panne) {
			JOURNAL.error("envoi de courriel en échec : {}", panne.getMessage());
			return false;
		}
	}

	/** Brevo accepte un nom à côté de l'adresse ; on le pose s'il existe. */
	private Map<String, String> nomEtAdresse() {
		String nom = courriel.nom();
		return (nom == null || nom.isBlank())
				? Map.of("email", courriel.expediteur())
				: Map.of("email", courriel.expediteur(), "name", nom.trim());
	}

	/**
	 * Vrai quand un courriel peut réellement partir : il faut une adresse
	 * d'expédition et une clé d'API.
	 *
	 * <p>N'utilise pas {@code ProprietesCourriel.actif()}, qui exige en plus un
	 * hôte SMTP — sans objet ici, et qui éteindrait l'API au motif que le
	 * transport qu'elle remplace n'est pas configuré.
	 */
	@Override
	public boolean actif() {
		return courriel.expediteurFourni() && brevo.cleFournie();
	}

	private static String resumer(String texte) {
		if (texte == null || texte.isBlank()) {
			return "";
		}
		return texte.substring(0, Math.min(texte.length(), 300));
	}
}
