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
	GARAGE,
	CONTROLE_TECHNIQUE;

	/**
	 * Ce que la base et l'API portent, avec un TIRET et jamais un souligné.
	 *
	 * <p>Ce n'est pas cosmétique. La route d'une vitrine est liée au nom de la
	 * constante : {@code lexique.test.js} exige
	 * {@code vitrineDuMetier(metier) === '/' + metier}, en dérivant les noms de
	 * cet énuméré. Un souligné donnerait donc l'adresse publique
	 * {@code /controle_technique}, que tout prospect verrait. Et trois
	 * extracteurs de gardes — {@code hub.test.js} sur les routes servies et sur
	 * les portes du héros, {@code RetourDuMetierTest} sur les {@code href} —
	 * lisent {@code [a-z-]*} et ne reconnaîtraient pas le souligné : la porte du
	 * nouveau métier leur serait invisible.
	 *
	 * <p>Rendre le tiret ici laisse ces trois extracteurs intacts. L'alternative
	 * — les élargir au souligné — touchait trois fichiers de gardes pour obtenir
	 * une URL moins propre.
	 */
	public String valeurBase() {
		return name().toLowerCase(Locale.ROOT).replace('_', '-');
	}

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

	/**
	 * Le métier d'une valeur stockée, dans sa SEULE orthographe.
	 *
	 * <p>Compare à {@link #valeurBase()} plutôt que de refaire le remplacement
	 * en sens inverse. Un {@code valueOf(valeur.toUpperCase().replace('-', '_'))}
	 * accepterait aussi {@code controle_technique} : deux orthographes pour une
	 * même valeur, strictement refusée côté front — où la liste blanche de
	 * {@code vitrineDuMetier} ne connaît que la forme à tiret — et tolérée côté
	 * serveur. Une seule orthographe canonique, et pas de dérive silencieuse.
	 *
	 * <p>La CASSE, elle, reste tolérée, et ce n'est pas la même question : une
	 * autre casse n'est pas une autre orthographe. Le premier jet de ce
	 * durcissement l'avait perdue par accident, et trois appelants en
	 * dépendent — une inscription avec {@code metier: "Garage"} rendait 400, un
	 * {@code ?metier=Garage} retombait en silence sur vétérinaire (donc
	 * « Clinique » à 149 € montré à un garagiste), et
	 * {@code attenso.amorce.metier=Garage} arrêtait le démarrage.
	 *
	 * @throws IllegalArgumentException si la valeur n'est pas un métier connu.
	 *         Volontaire : une valeur inconnue en base est une anomalie, pas
	 *         un cas à absorber en silence. La contrainte de la table est
	 *         censée l'avoir déjà interdite.
	 */
	public static Metier depuisBase(String valeur) {
		String cherche = valeur.toLowerCase(Locale.ROOT);
		for (Metier metier : values()) {
			if (metier.valeurBase().equals(cherche)) {
				return metier;
			}
		}
		throw new IllegalArgumentException("métier inconnu : " + valeur);
	}
}
