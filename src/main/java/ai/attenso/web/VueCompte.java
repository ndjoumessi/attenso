package ai.attenso.web;

/**
 * Qui est connecté sur cette tablette.
 *
 * <p>Rien de secret : c'est écrit à l'écran de la personne qui vient de taper
 * ces identifiants. Mais rien ne le disait jusqu'ici, et sur un poste partagé
 * « qui suis-je » est la question qui précède « comment je m'en vais ».
 *
 * <p>Le métier est là pour le tableau de bord, qui en tire ses mots. Il double
 * celui de {@link ReponseConnexion} à dessein : la connexion le pose dans le
 * stockage local pour le hors-réseau, et cette vue est ce qui le rafraîchit
 * quand un locataire change de métier sans que personne se reconnecte.
 *
 * @param metier la valeur de base du métier, telle que
 *        {@link ai.attenso.tenant.Metier#valeurBase()} l'écrit
 */
public record VueCompte(String email, String role, String metier) {
}
