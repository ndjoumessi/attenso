package ai.attenso.paiement;

/**
 * Le SDK n'a pas su relire la charge d'un événement qu'on traite.
 *
 * <p><strong>Pourquoi une exception et non un {@code false}.</strong> Rendre
 * {@code false} laissait la transaction se VALIDER, donc la réservation de
 * l'identifiant d'événement survivait à l'échec — alors que le commentaire de
 * {@code traiter()} promet l'inverse. Le contrôleur répondait 200, Stripe ne
 * rejouait jamais, et un rejeu manuel était refusé par notre propre table :
 * un client payait, sa clinique n'ouvrait pas, pour une ligne d'ERREUR dans
 * un journal. Mesuré le 2026-11-30 sur un compte en
 * {@code 2026-06-24.dahlia} face à un SDK en {@code 2026-10-28.endive}.
 *
 * <p>En levant, la transaction est annulée, la réservation disparaît avec
 * elle, et la réponse 503 fait rejouer Stripe. Le rejeu échouera tant que
 * l'écart de version dure — c'est voulu : Stripe espace ses tentatives
 * pendant trois jours puis signale le point de terminaison, ce qui est
 * exactement le bruit qu'il faut pour que quelqu'un aligne les versions.
 * L'alternative, un 200 silencieux, perd l'argent sans bruit.
 */
public class ChargeIllisible extends RuntimeException {

	public ChargeIllisible(String message) {
		super(message);
	}
}
