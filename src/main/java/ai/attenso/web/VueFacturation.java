package ai.attenso.web;

/**
 * @param palier         {@code null} pendant le pilote, qui est gratuit.
 * @param gerable vrai s'il existe un abonnement chez le prestataire de
 *        paiement, donc un espace client à ouvrir. Faux pour une clinique
 *        créée avant la mise en vente, ou dont le paiement n'a jamais abouti :
 *        mieux vaut cacher le bouton que d'en afficher un qui s'excuse.
 * @param palierConseille {@code null} quand le palier actuel est le bon. Il
 *        n'est rempli que s'il y a vraiment un changement à faire : une
 *        clinique qui dépasse tous les mois paie plus cher en dépassement
 *        qu'en changeant de formule, et le lui cacher serait un piège.
 */
/**
 * @param palierAffiche          le nom LU du palier en cours, selon le métier.
 * @param palierConseilleAffiche idem pour le conseil. Les deux doublent les
 *        constantes plutôt que de les remplacer : le front renvoie la
 *        constante au serveur et affiche le libellé, et aucun des deux ne se
 *        dérive de l'autre dans le navigateur.
 */
public record VueFacturation(String palier, String palierAffiche, int visitesIncluses,
		int prixCentimes, int visitesDuMois, int depassementCentimes,
		String palierConseille, String palierConseilleAffiche, boolean gerable) {
}
