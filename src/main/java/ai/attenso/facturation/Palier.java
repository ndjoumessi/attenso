package ai.attenso.facturation;

import ai.attenso.tenant.Metier;

/**
 * Les paliers du §13 du cahier des charges (EF-902).
 *
 * <p>Les prix sont en <strong>centimes entiers</strong> et non en flottants :
 * un prix en {@code double} finit toujours par produire une facture à 68,99 €,
 * ce qui n'est pas un arrondi acceptable quand le client la lit.
 *
 * <p>SMS inclus, facture fixe : c'est l'argument commercial, et c'est aussi ce
 * qui fait porter le risque de volume à l'éditeur. D'où le dépassement, qui le
 * borne sans surprendre personne.
 *
 * @param visitesIncluses au-delà, chaque visite est facturée
 *        {@link #DEPASSEMENT_CENTIMES}.
 */
public enum Palier {

	COMPTOIR(300, 6900),

	CLINIQUE(800, 14900),

	CENTRE(1500, 23900);

	/** 0,15 € la visite au-delà du palier (§13). */
	public static final int DEPASSEMENT_CENTIMES = 15;

	/**
	 * Le nom AFFICHÉ d'un palier, qui dépend du métier.
	 *
	 * <p>La constante garde son nom — `CLINIQUE` — et c'est délibéré : elle est
	 * persistée, elle porte un prix chez le prestataire de paiement, et la
	 * renommer demanderait une migration et un nouveau prix pour un mot.
	 * Seul ce qui s'affiche varie, et un garagiste ne doit pas lire un tarif
	 * « Clinique ».
	 *
	 * <p>« Comptoir » convient à tous : il ne nomme aucun monde. <strong>« Centre »
	 * non</strong>, et cette ligne affirmait le contraire jusqu'au 2026-12-02 :
	 * chez un centre de contrôle technique, « Centre » nomme exactement son
	 * monde, et un tarif « palier Centre » devient ambigu face à « votre
	 * centre ». Le palier haut change donc aussi, pour ce métier seul.
	 *
	 * <p>« Multisite » et non « Réseau » : le segment visé est les 1 289 centres
	 * NON rattachés à un réseau, d'après le bilan annuel VL 2025 de l'UTAC-OTC.
	 * Leur vendre le palier haut sous le nom de ce qu'ils ne sont pas répéterait
	 * la faute du « palier Clinique » montré à un garagiste.
	 */
	public String nomAffiche(Metier metier) {
		if (this == CLINIQUE && metier == Metier.GARAGE) {
			return "Atelier";
		}
		if (metier == Metier.CONTROLE_TECHNIQUE) {
			if (this == CLINIQUE) {
				return "Centre";
			}
			if (this == CENTRE) {
				return "Multisite";
			}
		}
		String nom = name();
		return nom.charAt(0) + nom.substring(1).toLowerCase(java.util.Locale.ROOT);
	}

	private final int visitesIncluses;

	private final int prixCentimes;

	Palier(int visitesIncluses, int prixCentimes) {
		this.visitesIncluses = visitesIncluses;
		this.prixCentimes = prixCentimes;
	}

	public int visitesIncluses() {
		return visitesIncluses;
	}

	public int prixCentimes() {
		return prixCentimes;
	}

	public int depassementCentimes(int visites) {
		return Math.max(0, visites - visitesIncluses) * DEPASSEMENT_CENTIMES;
	}

	public int totalCentimes(int visites) {
		return prixCentimes + depassementCentimes(visites);
	}

	/**
	 * Le palier le moins cher qui couvre ce volume.
	 *
	 * <p>Sert à l'inscription autonome (EF-901) et au conseil : une clinique
	 * qui dépasse systématiquement paie plus cher en dépassement qu'en
	 * changeant de palier, et le lui cacher serait un piège commercial.
	 * Au-delà du plus grand palier, c'est CENTRE plus dépassement — il n'y a
	 * rien au-dessus.
	 */
	public static Palier pour(int visitesParMois) {
		for (Palier palier : values()) {
			if (visitesParMois <= palier.visitesIncluses) {
				return palier;
			}
		}
		return CENTRE;
	}
}
