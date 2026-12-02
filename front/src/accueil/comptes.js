/**
 * Ce que la liste des comptes dit d'un membre.
 *
 * <p><strong>Pourquoi une fonction, et pas la condition écrite deux fois dans
 * le JSX.</strong> L'état « invitation en attente » commande maintenant DEUX
 * choses : la pastille qui le nomme, et le bouton qui agit dessus. Les écrire
 * séparément, c'est accepter qu'elles divergent — et la divergence la plus
 * probable est la pire : un bouton « Renvoyer l'invitation » offert sur un
 * compte déjà ouvert, qui déclencherait une réinitialisation de mot de passe
 * que la personne n'a pas demandée. Le serveur la refuse (409), mais un geste
 * offert puis refusé est un geste qu'il ne fallait pas offrir.
 *
 * <p>Et une fonction se TESTE : une garde qui lit le source ne constate qu'une
 * façon d'écrire la condition, pas la condition elle-même.
 */

/**
 * Vrai quand le compte existe, est actif, et que personne n'a encore suivi le
 * lien d'invitation pour choisir son mot de passe.
 *
 * <p>`actif` compte autant que le mot de passe : un compte désactivé n'attend
 * plus rien, il a été fermé. Lui proposer de renvoyer l'invitation inviterait
 * quelqu'un qu'on vient d'écarter.
 */
export function invitationEnAttente(membre) {
  return membre.actif && !membre.aChoisiSonMotDePasse;
}
