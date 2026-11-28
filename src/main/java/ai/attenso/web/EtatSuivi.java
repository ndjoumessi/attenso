package ai.attenso.web;

/**
 * Ce que la page du client lit, sur son téléphone.
 *
 * <p>Le métier y est parce que la consigne affichée le nomme : « Vous êtes en
 * consultation » chez un vétérinaire, « Votre véhicule est en intervention »
 * chez un garagiste. Cette page est pré-rendue et n'a pas d'autre source — ni
 * jeton, ni stockage de session.
 *
 * @param metier la valeur de base du métier, telle que
 *        {@link ai.attenso.tenant.Metier#valeurBase()} l'écrit
 */
public record EtatSuivi(String clinique, int numero, int position, String statut,
		long attenteMinMinutes, long attenteMaxMinutes, int seuilPrevenir,
		String metier) {
}
