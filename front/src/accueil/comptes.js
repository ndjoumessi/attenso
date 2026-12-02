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

/**
 * Vrai quand retirer ce membre de la gérance laisserait la clinique sans
 * gérant actif — donc quand « Désactiver » et « Passer accueil » ne peuvent
 * PAS aboutir sur lui.
 *
 * <p><strong>Trouvé en regardant la production.</strong> La clinique de
 * démonstration n'a qu'un compte, `accueil@attenso.fr`, gérant. L'écran lui
 * proposait « Désactiver » et « Passer accueil » : les deux rendent `409`,
 * vérifié en les appelant le 2026-12-02. Sur cette clinique-là, 100 % des
 * gestes offerts sur la ligne étaient morts, et rien ne le disait avant le
 * clic. Même motif que les flèches de la file, tranché deux PR plus tôt : une
 * commande morte et muette est pire qu'une erreur, parce qu'on ne sait pas si
 * l'application est cassée ou si le geste n'avait pas de sens.
 *
 * <p><strong>Un seul prédicat pour les deux boutons, et c'est voulu.</strong>
 * Le serveur fait pareil : `changerActif` et `changerRole` appellent la même
 * {@code resteSansGerant}. Désactiver le dernier gérant et le passer accueil
 * sont le même geste vu de deux angles — retirer la dernière gérance.
 *
 * <p>Et comme côté serveur, on compte les AUTRES. Compter les gérants actifs
 * tout court aurait rendu la condition fausse dès qu'il y en a un, c'est-à-dire
 * toujours sur la ligne qu'on examine.
 *
 * @param membre le compte dont on juge la ligne
 * @param equipe la liste complète : la règle ne se lit pas sur un membre seul
 */
export function dernierGerantActif(membre, equipe) {
  if (membre.role !== 'GERANT' || !membre.actif) return false;
  return !equipe.some((autre) => autre.id !== membre.id
    && autre.role === 'GERANT' && autre.actif);
}
