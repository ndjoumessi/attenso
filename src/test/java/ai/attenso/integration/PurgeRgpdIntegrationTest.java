package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ai.attenso.tenant.ContexteTenant;
import ai.attenso.tenant.ServiceTenant;
import ai.attenso.tenant.Tenant;
import ai.attenso.ticket.ServiceCreationTicket;
import ai.attenso.ticket.ServiceFile;
import ai.attenso.ticket.TachePurge;
import ai.attenso.ticket.Ticket;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * La purge RGPD, éprouvée <strong>par le point d'entrée de l'ordonnanceur</strong>.
 *
 * <p>C'est tout l'objet de cette classe, et elle existe parce que l'inverse a
 * coûté dix nuits. {@code PushIntegrationTest} appelait la méthode interne sur
 * le bean injecté — donc sur le proxy, donc avec une transaction — et restait
 * verte pendant que la production échouait à 03:30 chaque nuit sur
 * {@code TransactionRequiredException}. Le chemin testé n'était pas le chemin
 * emprunté.
 *
 * <p>Ne jamais remplacer {@code purge.purger()} par un appel à la méthode de
 * purge d'un locataire : ce serait revenir exactement au défaut d'origine.
 */
class PurgeRgpdIntegrationTest extends SocleIntegration {

	@Autowired
	ServiceTenant cliniques;

	@Autowired
	ServiceCreationTicket creation;

	@Autowired
	ServiceFile file;

	@Autowired
	TachePurge purge;

	private String numeroDe(UUID tenantId, UUID ticketId) {
		return proprietaire.queryForObject(
				"SELECT telephone_e164 FROM ticket WHERE tenant_id = ? AND id = ?",
				String.class, tenantId, ticketId);
	}

	@Test
	@DisplayName("la purge nocturne efface vraiment le numéro de la veille")
	void laPurgeNocturneEffaceVraimentLeNumero() {
		UUID id = creerClinique("purge-rgpd", "Clinique", 2, 180);
		Tenant clinique = cliniques.parSlug("purge-rgpd");
		ContexteTenant.lier(id);
		LocalDate jour = file.jourCourant(clinique);
		Ticket hier = creation.creerDepuisQr(clinique, jour.minusDays(1), "0611111111");

		// SANS CETTE LIGNE la garde passerait à vide : un numéro jamais écrit
		// est indiscernable d'un numéro purgé, et l'assertion finale serait
		// verte sur une purge qui ne fait rien.
		assertThat(numeroDe(id, hier.id())).endsWith("611111111");

		// LE POINT D'ENTRÉE DE L'ORDONNANCEUR, et non la méthode qui porte la
		// transaction : c'est la boucle de `purger()` qui atteignait sa propre
		// méthode par auto-invocation, hors du proxy, donc sans transaction.
		purge.purger();

		assertThat(numeroDe(id, hier.id())).isNull();
	}

	@Test
	@DisplayName("la panne d'une clinique ne remonte pas hors de la boucle")
	void laPanneDUneCliniqueNeRemontePasHorsDeLaBoucle() {
		UUID id = creerClinique("purge-fuseau-casse", "Clinique", 2, 180);
		// Un fuseau illisible fait échouer `tenant.zone()`, donc le tour de
		// boucle de CETTE clinique. Une clinique en panne ne doit pas priver
		// les suivantes de leur purge : sans rattrapage par locataire, la
		// première panne emporte la nuit entière pour tout le monde.
		proprietaire.update("UPDATE tenant SET fuseau = 'Pas/Un/Fuseau' WHERE id = ?", id);

		assertThatCode(() -> purge.purger()).doesNotThrowAnyException();
	}
}
