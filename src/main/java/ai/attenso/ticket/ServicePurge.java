package ai.attenso.ticket;

import ai.attenso.numero.BudgetHlrDao;
import ai.attenso.numero.VerificationDao;
import ai.attenso.push.PushDao;
import ai.attenso.tenant.Tenant;
import java.time.LocalDate;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * La purge RGPD d'un locataire, dans sa transaction.
 *
 * <p>La ligne {@code ticket} reste, sans numéro : c'est elle qui porte le
 * compteur de départs, donc la preuve de valeur qu'on présente au gérant. On
 * efface la donnée personnelle, pas la statistique.
 *
 * <p><strong>Pourquoi un bean séparé de {@link TachePurge}, et pourquoi ne pas
 * le réunir.</strong> Le {@code @Transactional} de cette méthode n'opère que si
 * l'appel passe par le proxy Spring, c'est-à-dire s'il vient d'un
 * <em>autre</em> bean. Quand l'ordonnanceur portait cette méthode lui-même, sa
 * boucle l'atteignait sur {@code this} à travers une lambda — auto-invocation,
 * proxy contourné, aucune transaction — et {@code purgerTelephones}, requête
 * {@code @Modifying} de Spring Data, levait
 * {@code TransactionRequiredException} à chaque passage. Le journal de
 * production le montre le 2026-12-03 à 03:30:00Z, et c'était vrai depuis le
 * 2026-11-23 : dix nuits sans purge, pour tous les locataires, puisque
 * l'exception emportait aussi la boucle.
 *
 * <p>C'est la forme qu'a déjà {@link TacheGrace}, qui marche : l'ordonnanceur
 * boucle, le travail transactionnel vit dans un autre bean.
 *
 * <p>La première instruction est la requête JPA ; les trois autres purges
 * passent par des DAO JDBC, qui n'auraient pas eu besoin d'une transaction.
 * Elles ne s'exécutaient pas davantage, puisque la première échouait.
 */
@Service
public class ServicePurge {

	private static final Logger JOURNAL = LoggerFactory.getLogger(ServicePurge.class);

	private final TicketRepository tickets;

	private final VerificationDao verifications;

	private final BudgetHlrDao budget;

	private final Optional<PushDao> push;

	public ServicePurge(TicketRepository tickets, VerificationDao verifications,
			BudgetHlrDao budget, Optional<PushDao> push) {
		this.tickets = tickets;
		this.verifications = verifications;
		this.budget = budget;
		this.push = push;
	}

	@Transactional
	public void purgerTenant(Tenant tenant, LocalDate aujourdhui) {
		int purges = tickets.purgerTelephones(tenant.id(), aujourdhui);
		// La table des vérifications porte elle aussi des numéros : même règle,
		// et elle est entièrement effacée puisque son rôle est journalier.
		int pushPurges = push.map(dao -> dao.purgerAvant(tenant.id(), aujourdhui)).orElse(0);
		if (pushPurges > 0) {
			JOURNAL.info("{} abonnement(s) push purgé(s) pour {}", pushPurges, tenant.slug());
		}
		int verificationsPurgees = verifications.purger(tenant.id(), aujourdhui);
		budget.purger(tenant.id(), aujourdhui);
		if (purges > 0 || verificationsPurgees > 0) {
			JOURNAL.info("purge RGPD pour {} : {} numéros de tickets effacés, "
					+ "{} vérifications supprimées", tenant.slug(), purges,
					verificationsPurgees);
		}
	}
}
