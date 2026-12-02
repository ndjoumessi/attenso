package ai.attenso.equipe;

/**
 * Ce qu'un geste d'invitation rend au gérant : le compte, et si le courriel est
 * parti.
 *
 * <p><strong>Pourquoi ce record existe.</strong> {@code ouvrirEtEnvoyer}
 * connaissait l'issue de l'envoi depuis toujours — {@code boolean parti} — et la
 * jetait sur place, en ne la mettant qu'au journal. Les deux chemins
 * d'invitation rendaient donc un succès sec au gérant : il cliquait, rien ne
 * lui disait que le courriel n'était pas parti, et la personne invitée
 * attendait un lien qui n'existait pas. Mesuré le 2026-12-02 sur
 * l'environnement local : « lien non envoyé » et « invitation renvoyée » à la
 * suite dans le journal, {@code 204} sur le fil, rien à l'écran.
 *
 * <p>C'est au renvoi que la faute coûtait le plus cher, parce que renvoyer est
 * précisément le geste qu'on fait quand on soupçonne que le courriel n'est pas
 * arrivé. Une deuxième réponse muette y est le pire des aveux.
 *
 * <p><strong>Pourquoi un record à part, et pas un composant de plus sur
 * {@link MembreEquipe}.</strong> {@code MembreEquipe} est aussi ce que rend la
 * LISTE des comptes, où l'issue d'un envoi n'a aucun sens : elle y vaudrait
 * {@code false} pour tout le monde, c'est-à-dire « le courriel n'est pas parti »
 * sur des comptes qui travaillent depuis des mois. Un faux qui ment est pire
 * qu'une absence — le même raisonnement que pour {@code AnimalEnListe}.
 *
 * @param courrielParti faux quand le transport a refusé. Le compte existe quand
 *        même et le lien reste ouvert : ce n'est pas un échec du geste, c'est un
 *        envoi à reprendre. D'où une réponse en succès qui PORTE la nuance,
 *        plutôt qu'une erreur qui ferait croire que rien n'a eu lieu — et qui,
 *        sur la création, pousserait le gérant à recommencer pour s'entendre
 *        dire que l'adresse est déjà prise.
 */
public record ResultatInvitation(MembreEquipe membre, boolean courrielParti) {
}
