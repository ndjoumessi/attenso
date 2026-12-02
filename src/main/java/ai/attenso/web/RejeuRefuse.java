package ai.attenso.web;

/**
 * Le rejeu a refusé d'agir, et rien n'a été touché.
 *
 * <p>Deux causes, délibérément confondues dans le message rendu : la clinique
 * n'est pas une démonstration connue, ou le semis est désactivé sur ce
 * serveur. Les deux donnent le même conseil — il n'y a rien à rejouer ici — et
 * la raison exacte est au journal du serveur, où
 * {@link ai.attenso.amorce.RejeuDemonstration} l'écrit en clair.
 */
public class RejeuRefuse extends RuntimeException {

	public RejeuRefuse() {
		super("rejeu refusé");
	}
}
