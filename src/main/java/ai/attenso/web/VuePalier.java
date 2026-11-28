package ai.attenso.web;

/**
 * Un palier d'abonnement tel que la page d'inscription l'affiche (EF-902).
 *
 * @param nom        la CONSTANTE, qui ne varie pas : elle est persistée et
 *                   porte un prix chez le prestataire de paiement. C'est elle
 *                   que le formulaire renvoie au serveur.
 * @param nomAffiche ce qui est LU, et qui dépend du métier — « Clinique » ou
 *                   « Atelier ». Envoyé par le serveur plutôt que dérivé côté
 *                   front : une table de correspondance dans le navigateur
 *                   divergerait de l'énuméré au premier palier ajouté, et le
 *                   commentaire de `formats.js` le disait déjà.
 */
public record VuePalier(String nom, String nomAffiche, int visitesIncluses,
		int prixCentimes, int depassementCentimes) {
}
