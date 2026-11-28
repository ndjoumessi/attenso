package ai.attenso.web;

/**
 * Ce que la page du comptoir doit savoir avant que le client ne saisisse quoi
 * que ce soit : <strong>qui</strong> est responsable du traitement (EC-04).
 *
 * <p>Le responsable, c'est la clinique et non l'éditeur : c'est elle qui
 * décide de la finalité, elle qui détient la relation avec le client. Le nom
 * doit donc venir du serveur et non d'une constante — une mention
 * d'information qui nomme la mauvaise entité ne vaut rien.
 *
 * <p>Le métier voyage avec le nom, et pour la même raison : cette page est
 * PRÉ-RENDUE, son premier rendu ne lit aucune donnée, et c'est cette réponse
 * qui lui apprend à la fois comment nommer l'établissement et quels mots
 * employer. Un appel de plus pour un seul champ ferait une requête de plus sur
 * le réseau médiocre d'une salle d'attente.
 *
 * <p>Aucune autre donnée n'est exposée ici. Le nom d'une clinique est déjà
 * public : il est imprimé sur l'affiche qui porte le QR code. Le métier ne
 * l'est pas moins — l'enseigne le dit sur sa façade.
 *
 * @param metier la valeur de base du métier, telle que
 *        {@link ai.attenso.tenant.Metier#valeurBase()} l'écrit
 */
public record VueClinique(String nom, String metier) {
}
