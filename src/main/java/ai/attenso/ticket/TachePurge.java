package ai.attenso.ticket;

import ai.attenso.tenant.ContexteTenant;
import ai.attenso.tenant.Tenant;
import ai.attenso.tenant.TenantRepository;
import java.time.Clock;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * L'ordonnanceur de la purge RGPD, et rien d'autre.
 *
 * <p>Le travail lui-même vit dans {@link ServicePurge}, qui porte la
 * transaction. Ce découpage n'est pas cosmétique : voir l'en-tête de ce service
 * pour ce qu'une réunion des deux coûterait — elle a coûté dix nuits de purge.
 *
 * <p>Le balayage est fait locataire par locataire parce que la date du jour
 * dépend du fuseau de la clinique, et parce que les politiques RLS exigent un
 * tenant lié : une requête sans tenant ne voit aucune ligne.
 */
@Component
public class TachePurge {

	private static final Logger JOURNAL = LoggerFactory.getLogger(TachePurge.class);

	private final TenantRepository tenants;

	private final ServicePurge purge;

	private final Clock horloge;

	public TachePurge(TenantRepository tenants, ServicePurge purge, Clock horloge) {
		this.tenants = tenants;
		this.purge = purge;
		this.horloge = horloge;
	}

	@Scheduled(cron = "${attenso.file.cron-purge:0 30 3 * * *}")
	public void purger() {
		for (Tenant tenant : tenants.findAllByActifTrue()) {
			// RATTRAPAGE PAR LOCATAIRE, comme `TacheGrace.tick()`. Sans lui, la
			// première clinique en panne emporte la nuit entière pour toutes
			// les suivantes — c'est ce qui s'est passé, et c'est aussi ce qui a
			// rendu la panne invisible : une seule ligne d'erreur pour un parc
			// entier non purgé. Le calcul de la date est DANS le `try` : il lit
			// `tenant.zone()`, qui est une donnée du locataire comme une autre.
			try {
				LocalDate aujourdhui = LocalDate.ofInstant(horloge.instant(), tenant.zone());
				ContexteTenant.executer(tenant.id(),
						() -> purge.purgerTenant(tenant, aujourdhui));
			}
			catch (RuntimeException panne) {
				JOURNAL.error("purge RGPD en échec pour {} : {}", tenant.slug(),
						panne.getMessage());
			}
		}
	}
}
