package ai.attenso.inscription;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Fabrique le slug d'une clinique à partir de son nom (EF-901).
 *
 * <p>Le slug apparaît dans l'URL du QR imprimé au comptoir : il doit être
 * court, sans accent et lisible à voix haute au téléphone quand quelqu'un
 * dicte l'adresse. « Clinique Vétérinaire des Cerisiers » donne
 * {@code clinique-veterinaire-des-cerisiers}, tronqué si besoin.
 */
public final class Slug {

	/** Assez pour rester lisible, assez court pour tenir dans un QR dense. */
	public static final int LONGUEUR_MAX = 40;

	/**
	 * Les slugs qu'aucune inscription ne peut obtenir.
	 *
	 * <p>Ce sont ceux des démonstrations, que la commande de réinitialisation
	 * accepte de VIDER. Le slug est dérivé du nom saisi : sans cette
	 * réservation, un garage inscrit sous « Demo Garage » porterait
	 * {@code demo-garage}, et la première réinitialisation effacerait ses
	 * tickets, son agenda et sa veille — en journalisant une réussite.
	 *
	 * <p>Une liste CLOSE, jamais un préfixe : {@code demo-dupont} est un nom de
	 * client parfaitement légitime, et le renommer d'office serait un défaut à
	 * son tour.
	 *
	 * <p><strong>Elle doit suivre les variables d'amorçage, et rien ne l'y
	 * oblige.</strong> Le slug d'une démonstration vit dans
	 * {@code ATTENSO_AMORCE_SLUG}, côté exploitation ; sa réservation vit ici,
	 * côté code. Installer une démonstration sans l'ajouter à cette liste la
	 * laisse distribuable à l'inscription et refusée par la réinitialisation,
	 * qui lit la même liste. Les deux se posent ensemble ou pas du tout.
	 */
	public static final java.util.Set<String> RESERVES =
			java.util.Set.of("demo", "demo-garage", "demo-atelier");

	/**
	 * La forme qu'un slug produit par {@link #depuis} peut avoir, et aucune
	 * autre : minuscules latines, chiffres, traits d'union.
	 */
	private static final java.util.regex.Pattern FORME =
			java.util.regex.Pattern.compile("[a-z0-9-]{1,40}");

	/**
	 * Si cette chaîne a la forme d'un slug.
	 *
	 * <p>Sert à décider ce qu'on JOURNALISE. Le slug d'une demande d'oubli
	 * arrive d'un point de terminaison public et n'est borné que par une
	 * longueur : recopié tel quel dans le journal, un retour à la ligne y
	 * forge une seconde ligne — par exemple un « lien envoyé » qui n'a jamais
	 * eu lieu, ce qui égare précisément celui qui diagnostique.
	 */
	public static boolean bienForme(String slug) {
		return slug != null && FORME.matcher(slug).matches();
	}

	/** Si ce slug est réservé aux démonstrations, et donc interdit à l'inscription. */
	public static boolean estReserve(String slug) {
		return slug != null && RESERVES.contains(slug);
	}

	private Slug() {
	}

	public static String depuis(String nom) {
		String sansAccent = Normalizer.normalize(nom, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "");
		String brut = sansAccent.toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", "-")
				.replaceAll("(^-+)|(-+$)", "");
		if (brut.length() > LONGUEUR_MAX) {
			brut = brut.substring(0, LONGUEUR_MAX).replaceAll("-+$", "");
		}
		// Un nom entièrement non latin (« 動物病院 ») ne laisse rien : on ne
		// rend pas une chaîne vide, qui produirait l'URL « /t/ ».
		// Neutre, bien que la garde des chaînes visibles ne l'exige pas : un
		// slug est un identifiant, et le renommage s'arrête au texte visible.
		// Celui-ci paraît pourtant dans une URL que le client lit, et il ne
		// coûte rien de ne pas y mentir. Ne concerne que les enseignes dont le
		// nom ne produit aucun caractère utilisable.
		return brut.isEmpty() ? "etablissement" : brut;
	}
}
