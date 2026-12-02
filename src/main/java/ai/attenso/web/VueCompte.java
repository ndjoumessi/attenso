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
 * <p>Le drapeau de démonstration sert à MONTRER un bouton, et rien de plus :
 * celui qui remet la file de la démonstration à l'heure. Il n'autorise rien —
 * le geste relit le slug en base avant de vider quoi que ce soit. Le dire ici
 * plutôt que de laisser le tableau deviner depuis le slug rangé dans le
 * navigateur garde la liste des slugs réservés à un seul endroit, côté
 * serveur.
 *
 * @param metier la valeur de base du métier, telle que
 *        {@link ai.attenso.tenant.Metier#valeurBase()} l'écrit
 * @param demonstration si cette clinique porte un slug réservé aux
 *        démonstrations
 */
public record VueCompte(String email, String role, String metier, boolean demonstration) {
}
