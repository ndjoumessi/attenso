package ai.attenso.tenant;

import java.util.Locale;

/**
 * Le métier d'un locataire, et donc les mots que son interface emploie.
 *
 * <p>Le produit est né vétérinaire et le reste par défaut. Ce n'est pas une
 * hésitation : c'est le métier pilote du cahier des charges, et un locataire
 * installé avant cette notion n'a pas d'autre métier possible.
 *
 * <p>La valeur stockée est en minuscules — {@code veterinaire}, {@code garage}
 * — parce que c'est elle que porte la contrainte de la table et qu'elle
 * traverse l'API jusqu'au front. Le nom de la constante, lui, suit la
 * convention Java.
 */
public enum Metier {

	VETERINAIRE,
	GARAGE;

	/** Ce que la base et l'API portent. */
	public String valeurBase() {
		return name().toLowerCase(Locale.ROOT);
	}

	/**
	 * Le métier d'une valeur stockée.
	 *
	 * @throws IllegalArgumentException si la valeur n'est pas un métier connu.
	 *         Volontaire : une valeur inconnue en base est une anomalie, pas
	 *         un cas à absorber en silence. La contrainte de la table est
	 *         censée l'avoir déjà interdite.
	 */
	/**
	 * Le métier d'une valeur, ou rien.
	 *
	 * <p>Le pendant SANS exception de {@link #depuisBase(String)}, pour les
	 * endroits où une valeur illisible ne doit pas casser la page : une
	 * vitrine et son formulaire doivent parler même si le paramètre d'URL a
	 * été bricolé. Là où un locataire est CRÉÉ, c'est l'autre qu'il faut :
	 * un locataire dont le métier ne se relit pas est inutilisable.
	 */
	public static java.util.Optional<Metier> connu(String valeur) {
		if (valeur == null || valeur.isBlank()) {
			return java.util.Optional.empty();
		}
		try {
			return java.util.Optional.of(depuisBase(valeur.trim()));
		}
		catch (IllegalArgumentException inconnu) {
			return java.util.Optional.empty();
		}
	}

	public static Metier depuisBase(String valeur) {
		return valueOf(valeur.toUpperCase(Locale.ROOT));
	}
}
