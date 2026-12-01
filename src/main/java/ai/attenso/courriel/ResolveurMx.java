package ai.attenso.courriel;

/**
 * Dit si un domaine peut recevoir du courrier.
 *
 * <p>Une interface, et pas un appel direct au DNS, pour une raison concrète :
 * un test qui résout de vrais domaines dépend du réseau, de la configuration
 * DNS de la machine, et du jour — il devient le genre de test qu'on finit par
 * désactiver. Ici le test fournit ses propres verdicts.
 */
public interface ResolveurMx {

	/** Ce que le DNS a répondu, et ce qu'on n'a pas pu savoir. */
	enum Joignabilite {

		/** Le domaine peut recevoir : il a un MX, ou un A qui en tient lieu. */
		JOIGNABLE,

		/** Le domaine n'existe pas, ou n'a rien pour recevoir du courrier. */
		SANS_MX,

		/** Le DNS n'a pas répondu : on ne sait pas, et on ne prétend pas savoir. */
		INDETERMINE
	}

	Joignabilite joignabilite(String domaine);
}
