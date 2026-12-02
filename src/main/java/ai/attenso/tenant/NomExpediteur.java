package ai.attenso.tenant;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Le nom affiché comme expéditeur d'un SMS.
 *
 * <p>Trois à onze caractères alphanumériques latins, sans accent ni espace :
 * c'est la règle des opérateurs français, reprise telle quelle par
 * l'agrégateur. Elle est vérifiée <strong>ici</strong> et pas seulement par la
 * base, pour une raison précise : l'API de l'agrégateur, plutôt que de refuser
 * un nom mal formé, le « corrige » en supprimant les caractères interdits.
 * Un SMS partirait donc sous un expéditeur que personne n'a enregistré, ce qui
 * est exactement ce qu'il ne faut pas quand l'expéditeur est l'identité de la
 * clinique.
 *
 * <p>Depuis le 1er mars 2026, ce nom doit en outre correspondre à une marque ou
 * une raison sociale réellement déclarée, avec autorisation écrite. Le code ne
 * peut pas le vérifier — seule la validation opérateur le fait — mais il peut
 * au moins garantir la forme.
 */
public final class NomExpediteur {

	public static final int LONGUEUR_MIN = 3;

	public static final int LONGUEUR_MAX = 11;

	private static final java.util.regex.Pattern FORME =
			java.util.regex.Pattern.compile("^[A-Za-z0-9]{3,11}$");

	private NomExpediteur() {
	}

	public static boolean valide(String nom) {
		return nom != null && FORME.matcher(nom).matches();
	}

	/**
	 * Proposition de nom à partir de la raison sociale, pour l'installation
	 * d'un établissement. <strong>Une proposition, pas une décision</strong> :
	 * le nom retenu doit être celui qui sera déposé auprès des opérateurs, et
	 * c'est un choix humain.
	 *
	 * @param metier décide des mots d'enseigne rayés. « Garage » ne distingue
	 *        aucun garage de son voisin, mais chez un vétérinaire c'est au
	 *        contraire ce qui distingue : une clinique de la rue du Garage le
	 *        garde, et le rayer lui rendrait {@code null}, donc aucune
	 *        proposition.
	 */
	public static String proposerDepuis(String raisonSociale, Metier metier) {
		if (raisonSociale == null) {
			return null;
		}
		String sansAccent = Normalizer.normalize(raisonSociale, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "");
		String[] mots = sansAccent.split("[^A-Za-z0-9]+");
		// Le mot le plus distinctif plutôt que le premier : « Clinique » ne
		// distingue aucune clinique de sa voisine.
		String retenu = "";
		for (String mot : mots) {
			if (mot.length() > retenu.length() && !estGenerique(mot, metier)) {
				retenu = mot;
			}
		}
		if (retenu.isEmpty()) {
			return null;
		}
		String propose = retenu.substring(0, Math.min(retenu.length(), LONGUEUR_MAX));
		return propose.length() >= LONGUEUR_MIN ? propose : null;
	}

	/**
	 * Les mots qui ne distinguent personne, dans aucun métier : formes
	 * juridiques et articles. Rayés des deux côtés, parce qu'une SARL
	 * vétérinaire et une SARL de garage sont aussi peu distinctives l'une que
	 * l'autre.
	 */
	private static final Set<String> COMMUNS = Set.of(
			"des", "de", "du", "la", "le", "les",
			"sarl", "sas", "scp", "selarl", "eurl", "sci");

	/** Les mots d'enseigne de chaque métier. « Centre » est des trois. */
	private static final Map<Metier, Set<String>> ENSEIGNE = Map.of(
			Metier.VETERINAIRE, Set.of("clinique", "cliniques", "cabinet", "centre",
					"veterinaire", "veterinaires", "docteur", "dr"),
			Metier.GARAGE, Set.of("garage", "garages", "garagiste", "carrosserie",
					"auto", "autos", "automobile", "automobiles", "atelier", "centre",
					"mecanique"),
			// « controle » et « technique » séparément, parce que c'est la RAISON
			// SOCIALE que `proposerDepuis` découpe sur `[^A-Za-z0-9]+` : « Centre
			// de Contrôle Technique Dupont » arrive ici mot par mot. La valeur de
			// `valeurBase()` n'atteint jamais cette fonction — la version
			// précédente de ce commentaire l'invoquait à tort. Pas de « ct » :
			// deux caractères ne peuvent jamais être retenus, LONGUEUR_MIN
			// valant 3.
			Metier.CONTROLE_TECHNIQUE, Set.of("controle", "controles", "technique",
					"techniques", "centre", "auto", "autos", "automobile",
					"automobiles"));

	/**
	 * {@code getOrDefault} et non {@code get} : une ceinture, pas une excuse.
	 *
	 * <p>Un métier ajouté à l'énuméré sans entrée ici faisait un
	 * {@link NullPointerException} — pas dans un coin du produit, mais au
	 * DÉMARRAGE, dans {@code ControleExpediteurs}, pour tous les locataires à
	 * la fois. Une liste de mots manquante dégrade une proposition de nom
	 * d'expéditeur ; une application qui ne démarre plus arrête la file de
	 * tout le monde. Les deux n'ont pas le même prix.
	 *
	 * <p>Le défaut vide n'est pas pour autant une permission : un test exige
	 * que chaque métier raye au moins son propre nom.
	 */
	private static boolean estGenerique(String mot, Metier metier) {
		String minuscule = mot.toLowerCase(Locale.ROOT);
		return COMMUNS.contains(minuscule)
				|| ENSEIGNE.getOrDefault(metier, Set.of()).contains(minuscule);
	}
}
