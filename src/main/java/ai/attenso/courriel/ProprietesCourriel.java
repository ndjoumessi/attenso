package ai.attenso.courriel;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * De qui partent les courriels, et s'il y a de quoi les envoyer.
 *
 * <p>Le serveur d'envoi lui-même est configuré par les réglages standard de
 * Spring ({@code spring.mail.*}) : il n'y a aucune raison d'en réinventer les
 * noms. Ne vit ici que ce qui est propre à Attenso — l'adresse d'expédition.
 *
 * @param expediteur adresse « De : ». Sans elle, l'envoi est éteint, et la
 *        récupération de mot de passe avec lui.
 * @param nom        nom affiché devant l'adresse. Il compte PLUS que
 *        l'adresse tant qu'aucun domaine n'est déposé : sans domaine
 *        authentifié, Brevo réécrit silencieusement le domaine d'expédition
 *        en « brevosend.com », et un destinataire ne voit alors qu'un
 *        sous-domaine numérique inconnu — la signature visuelle d'un
 *        hameçonnage. Le nom est la seule part de l'identité d'expéditeur
 *        qu'on maîtrise encore, et la plupart des clients de messagerie
 *        l'affichent avant l'adresse.
 */
@ConfigurationProperties("attenso.courriel")
public record ProprietesCourriel(String expediteur, String nom, String hote) {

	/**
	 * Vrai quand un courriel peut réellement partir <em>par SMTP</em>.
	 *
	 * <p>L'hôte SMTP vient de {@code spring.mail.host} et est recopié ici par
	 * la configuration : sans lui, Spring enverrait vers « localhost » et
	 * l'échec n'apparaîtrait qu'au premier envoi, c'est-à-dire le jour où
	 * quelqu'un a vraiment perdu son mot de passe.
	 */
	public boolean actif() {
		return expediteurFourni() && rempli(hote);
	}

	/**
	 * Vrai quand une adresse d'expédition est posée.
	 *
	 * <p>Isolé de {@link #actif()} parce que le transport HTTP a besoin de
	 * cette moitié de la condition sans l'autre : il n'a pas d'hôte SMTP, et
	 * l'exiger éteindrait l'API au motif que le transport qu'elle remplace
	 * n'est pas configuré.
	 */
	public boolean expediteurFourni() {
		return rempli(expediteur);
	}

	/**
	 * L'expéditeur sous sa forme affichable, « Nom <adresse> » (RFC 5322).
	 *
	 * <p>Rend l'adresse seule quand aucun nom n'est posé : une forme
	 * « <adresse> » tronquée serait refusée par les passerelles.
	 */
	public String expediteurAffiche() {
		return rempli(nom) ? "%s <%s>".formatted(nom.trim(), expediteur) : expediteur;
	}

	private static boolean rempli(String valeur) {
		return valeur != null && !valeur.isBlank();
	}
}
