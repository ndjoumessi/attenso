package ai.attenso.courriel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Garde la clé d'API vivante, et dit tout de suite quand elle ne l'est plus.
 *
 * <p><strong>Le piège, écrit en petit dans le formulaire de Brevo :</strong> une
 * clé expire après <em>90 jours d'inactivité</em>, quelle que soit la date
 * d'expiration choisie. « Pas d'expiration » ne supprime pas cette règle-là.
 *
 * <p>Ce produit n'envoie qu'un seul courriel : le lien de récupération de mot
 * de passe. Sur un pilote à quelques cliniques, passer trois mois sans qu'une
 * seule personne oublie son mot de passe n'est pas une hypothèse d'école, c'est
 * le cas probable. La clé expirerait alors en silence, et la panne ne se
 * verrait <em>que le jour où quelqu'un a vraiment perdu son mot de passe</em> —
 * exactement la panne peu visible que le passage à l'API devait faire
 * disparaître, simplement déplacée d'une cause réseau à une horloge.
 *
 * <p><strong>Pourquoi un appel qui n'envoie rien.</strong> La documentation de
 * Brevo définit « dernière utilisation » comme la date du dernier appel d'API,
 * et sa propre page de dépannage prescrit un simple appel de test pour
 * réarmer une clé menacée. Il n'y a donc aucune raison d'envoyer un courriel :
 * ce serait consommer du quota, écrire à quelqu'un sans raison, et abîmer la
 * réputation d'expéditeur pour rien.
 *
 * <p><strong>Pourquoi CET appel.</strong> La clé est volontairement restreinte
 * à la seule permission « Emails transactionnels ». La sonde reste donc dans ce
 * périmètre : un appel hors permission serait refusé, et un refus n'est pas une
 * utilisation — la sonde croirait réarmer la clé sans rien réarmer du tout.
 *
 * <p>La sonde ne fait rien quand l'envoi est éteint : sans clé, il n'y a rien à
 * garder vivant.
 */
@Component
@ConditionalOnProperty(name = "attenso.courriel.transport", havingValue = "brevo")
public class VeilleCleBrevo {

	private static final Logger JOURNAL = LoggerFactory.getLogger(VeilleCleBrevo.class);

	/** Ce que la veille a constaté, exposé pour que le câblage soit testable. */
	public enum Verdict {

		/** Envoi éteint : aucun appel tenté, rien à garder vivant. */
		ETEINTE,

		/** Appel réussi : la clé est valide et son horloge d'inactivité repart. */
		VIVANTE,

		/** Brevo a refusé : clé expirée, révoquée ou hors permission. */
		REFUSEE,

		/** Brevo injoignable : on ne sait pas, et on ne prétend pas savoir. */
		INJOIGNABLE
	}

	private final RestClient client;

	private final CourrielBrevo poste;

	public VeilleCleBrevo(@Qualifier("clientBrevo") RestClient client, CourrielBrevo poste) {
		this.client = client;
		this.poste = poste;
	}

	/**
	 * Hebdomadaire, et non trimestrielle : viser 90 jours avec une échéance à
	 * 90 jours ne laisse aucune marge. Une semaine donne treize tentatives
	 * avant l'échéance, donc douze pannes de suite seraient nécessaires pour
	 * perdre la clé — et chacune aurait laissé une ERROR dans le journal.
	 */
	@Scheduled(cron = "${attenso.brevo.cron-veille:0 0 5 * * MON}")
	public void veillerEtJournaliser() {
		switch (veiller()) {
			case ETEINTE -> {
				// Rien à dire : le démarrage l'a déjà annoncé, et le répéter
				// chaque semaine noierait les lignes qui comptent.
			}
			case VIVANTE -> JOURNAL.info("clé Brevo réarmée : son horloge "
					+ "d'inactivité de 90 jours repart de zéro");
			case REFUSEE -> JOURNAL.error("clé Brevo REFUSÉE : la récupération de mot de "
					+ "passe est hors service. Vérifier la clé sur la console Brevo "
					+ "— une clé expire après 90 jours sans appel");
			case INJOIGNABLE -> JOURNAL.warn("veille de la clé Brevo sans réponse : "
					+ "l'horloge d'inactivité n'a pas été réarmée cette fois-ci");
		}
	}

	/**
	 * @return le verdict, sans rien journaliser : c'est
	 *         {@link #veillerEtJournaliser()} qui parle, et les tests qui
	 *         lisent.
	 */
	public Verdict veiller() {
		if (!poste.actif()) {
			return Verdict.ETEINTE;
		}
		try {
			client.get()
					// Dans le périmètre de la clé, donc un appel qu'elle a le
					// droit de faire. « limit=1 » parce qu'on ne lit pas la
					// réponse : seul le fait de l'avoir obtenue compte.
					.uri("/v3/smtp/templates?limit=1")
					.retrieve()
					.toBodilessEntity();
			return Verdict.VIVANTE;
		}
		catch (RestClientResponseException refus) {
			// Ni la clé ni aucune adresse ne vont dans le journal.
			JOURNAL.debug("veille Brevo refusée : {}", refus.getStatusCode());
			return Verdict.REFUSEE;
		}
		catch (RestClientException panne) {
			JOURNAL.debug("veille Brevo injoignable : {}", panne.getMessage());
			return Verdict.INJOIGNABLE;
		}
	}
}
