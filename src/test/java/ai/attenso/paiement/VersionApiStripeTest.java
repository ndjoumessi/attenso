package ai.attenso.paiement;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.stripe.Stripe;
import org.junit.jupiter.api.Test;

/**
 * La version d'API du SDK doit rester celle du point de terminaison enregistré
 * chez Stripe.
 *
 * <p>Ce n'est pas une coquetterie. {@code getDataObjectDeserializer().getObject()}
 * rend un {@code Optional} VIDE dès que la version de l'événement diffère de celle
 * que le SDK épingle — sans erreur, sans avertissement. ServicePaiement traite
 * alors la charge comme illisible et lève {@link ChargeIllisible}. Un webhook sur
 * deux versions différentes, c'est : le client paie, la clinique ne s'ouvre jamais.
 *
 * <p>C'est exactement le défaut corrigé le 2026-11-30 (PR #50), dont la cause
 * première était une discordance de version. La correction a rendu la panne
 * BRUYANTE et rejouable ; cette garde-ci l'empêche de revenir.
 *
 * <p><b>Si ce test rougit après une montée de version du SDK :</b> ne pas changer
 * la constante seule. Il faut d'abord modifier la version d'API du point de
 * terminaison dans le tableau de bord Stripe (Workbench → Webhooks →
 * « Attenso production » → Modifier la destination), PUIS aligner la constante.
 * L'ordre importe : l'inverse laisse une fenêtre où les événements sont illisibles.
 */
class VersionApiStripeTest {

	/**
	 * Version déclarée par le point de terminaison {@code we_1UhS6ZJmM7u8JcUMPXQidv1L}
	 * de production, relevée dans le tableau de bord le 2026-11-30.
	 */
	private static final String VERSION_DU_POINT_DE_TERMINAISON = "2026-11-18.endive";

	@Test
	void leSdkParleLaVersionDuPointDeTerminaison() {
		assertEquals(VERSION_DU_POINT_DE_TERMINAISON, Stripe.API_VERSION,
				"le SDK et le point de terminaison Stripe doivent parler la même "
						+ "version d'API, sinon toute charge est illisible");
	}
}
