package ai.attenso.amorce;

import ai.attenso.tenant.Metier;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Installation de la première clinique.
 *
 * <p>Inactif par défaut. Le mot de passe se passe par variable
 * d'environnement, jamais par un fichier de configuration : c'est le seul
 * identifiant de l'installation, et il ne doit pas finir dans un dépôt.
 *
 * <p>{@code attenso.amorce.reinitialiser} (fausse par défaut) n'est pas un champ de
 * ce record : elle ne sert que de condition au bean
 * {@link ReinitialisationDemonstration}, qui n'a donc rien à relire. La relire ici
 * serait une valeur toujours vraie là où on la lit.
 *
 * @param demonstration {@code true} seulement pour une clinique de démonstration :
 *        elle reçoit alors une file, des rendez-vous, des carnets, une mesure
 *        de la veille et trois motifs de priorité inventés. Faux par défaut, et
 *        distinct de {@code active} : installer une vraie clinique pose
 *        {@code active} et ne doit JAMAIS poser celle-ci, car rien n'efface ce
 *        qui a été semé.
 * @param expediteurSms nom affiché par les SMS de cette clinique, 3 à 11
 *        caractères alphanumériques. Laissé vide tant que les opérateurs ne
 *        l'ont pas validé : la clinique fonctionne alors sans SMS.
 * @param avecEcran     {@code true} seulement si la clinique possède déjà un
 *        écran en salle d'attente (EF-603). Un jeton d'appairage est alors
 *        tiré et l'URL du mur journalisée. Sans lui, aucune route d'écran ne
 *        répond pour cette clinique.
 * @param metier        {@code veterinaire}, {@code garage} ou
 *                      {@code controle-technique}. Vide signifie
 *        vétérinaire : c'est le produit tel qu'il est né, et le seul métier
 *        que puisse avoir une installation antérieure à cette notion. Une
 *        valeur hors énuméré arrête l'amorçage plutôt que d'installer un
 *        locataire dont l'interface ne saurait pas quoi dire — voir
 *        {@link #metierInstalle()}.
 */
@ConfigurationProperties("attenso.amorce")
public record ProprietesAmorce(boolean active, boolean demonstration, String slug, String nom, String email,
		String motDePasse, Integer seuilPrevenir, Integer delaiGraceSecondes,
		String expediteurSms, boolean avecEcran, String metier) {

	/**
	 * Le métier à installer, vétérinaire à défaut.
	 *
	 * <p>Volontairement intolérante : {@link Metier#depuisBase(String)} lève sur
	 * une valeur inconnue plutôt que de retomber sur le défaut. Retomber
	 * donnerait une clinique vétérinaire à qui a écrit {@code garages} au
	 * pluriel, et le défaut silencieux ne se verrait qu'à la première capture
	 * d'écran montrée à un prospect.
	 *
	 * @throws IllegalArgumentException si la valeur n'est pas un métier connu.
	 */
	public Metier metierInstalle() {
		if (metier == null || metier.isBlank()) {
			return Metier.VETERINAIRE;
		}
		return Metier.depuisBase(metier.trim());
	}
}
