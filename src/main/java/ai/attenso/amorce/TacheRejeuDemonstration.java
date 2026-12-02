package ai.attenso.amorce;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Rejoue chaque nuit les démonstrations, pour qu'elles montrent une journée
 * vivante et non celle de leur installation.
 *
 * <p><strong>Le défaut qu'elle corrige, mesuré en production le
 * 2026-12-02.</strong> La clinique {@code demo} avait été installée le 24
 * novembre. Depuis le 25, {@code /api/file} rendait {@code lignes: []} et
 * {@code /api/mesure} rendait {@code zone: NON_MESURE} : huit jours pendant
 * lesquels tout prospect ouvrant la démonstration voyait une salle vide et un
 * écran Mesure qui ne mesurait rien. Seuls les carnets de santé survivaient,
 * parce qu'ils ne sont pas attachés à une journée.
 *
 * <p>Et aucun redémarrage n'y pouvait rien : {@code semerLaDemonstration} sème
 * par rapport à {@code LocalDate.now()}, mais sort d'emblée si la clinique a
 * déjà des tickets. Les tickets du 24 novembre bloquaient donc à jamais le
 * semis du jour. Le seul chemin vers une journée fraîche est l'effacement suivi
 * d'un semis, c'est-à-dire {@link RejeuDemonstration}.
 *
 * <p><strong>Toutes les démonstrations, chacune avec SON métier.</strong> On
 * parcourt {@link RejeuDemonstration#SLUGS_DE_DEMONSTRATION} et non le slug
 * configuré : la configuration n'en désigne qu'une, et c'est celle de la
 * dernière installation. Le métier, lui, est lu sur la ligne de chaque
 * clinique — sans quoi rejouer {@code demo-garage} sous une configuration
 * vétérinaire y planterait des motifs de clinique et des carnets de santé.
 *
 * <p><strong>Éteinte par défaut.</strong> La tâche efface : son bean n'existe
 * que si {@code attenso.amorce.rejeu-quotidien} est vrai. Sans ce verrou, un
 * poste de développement ou une base de recette viderait ses démonstrations la
 * nuit sans que personne l'ait demandé. Les verrous de
 * {@link RejeuDemonstration} restent par-dessus : une clinique hors de la liste
 * close n'est jamais touchée, quelle que soit la configuration.
 *
 * <p><strong>Pourquoi 3 h 45 par défaut.</strong> L'heure n'a qu'une exigence
 * réelle : tomber AVANT l'ouverture, puisque le rejeu efface la file — à
 * 10 h, elle disparaîtrait sous les yeux d'un prospect. 3 h 45 se place après
 * les deux tâches de nuit existantes, la génération d'agenda (3 h 15) et la
 * purge RGPD (3 h 30), pour que l'ordre de la nuit se lise et qu'aucune ne se
 * dispute la minute d'une autre.
 *
 * <p>Elle n'en DÉPEND pas, et c'est délibéré. Le semis génère lui-même ses
 * créneaux ({@code serviceAgenda.genererDepuis}) depuis le défaut mesuré le
 * 2026-11-26, où un réamorçage passé 3 h 15 laissait « Prendre rendez-vous »
 * vide jusqu'au lendemain. Quant à la purge, elle n'a rien à effacer d'une
 * démonstration : le semis ne pose aucun numéro de téléphone, ni aucun
 * abonnement push.
 *
 * <p>Comme ses voisines, l'heure est celle du SERVEUR et non celle de la
 * clinique ; les démonstrations étant toutes à {@code Europe/Paris} et l'écart
 * avec UTC d'une ou deux heures, le rejeu reste loin avant l'ouverture dans
 * les deux cas.
 */
@Component
@ConditionalOnProperty(name = "attenso.amorce.rejeu-quotidien", havingValue = "true")
public class TacheRejeuDemonstration {

	private static final Logger JOURNAL = LoggerFactory
			.getLogger(TacheRejeuDemonstration.class);

	/**
	 * Les démonstrations, dans un ordre stable.
	 *
	 * <p>Trié : le journal d'une nuit doit se lire dans le même ordre que celui
	 * de la nuit d'avant, sinon comparer deux nuits demande de trier à la main.
	 * L'ensemble de {@code Slug} n'a pas d'ordre.
	 */
	private static final List<String> SLUGS_TRIES = RejeuDemonstration.SLUGS_DE_DEMONSTRATION
			.stream().sorted().toList();

	private final RejeuDemonstration rejeu;

	public TacheRejeuDemonstration(RejeuDemonstration rejeu) {
		this.rejeu = rejeu;
	}

	@Scheduled(cron = "${attenso.amorce.cron-rejeu:0 45 3 * * *}")
	public void rejouerLesDemonstrations() {
		int rejouees = 0;
		int echecs = 0;
		for (String slug : SLUGS_TRIES) {
			try {
				// Sans grâce imposée : `attenso.amorce.delai-grace-secondes` ne
				// désigne qu'une installation. L'aligner sur les trois
				// démonstrations serait un effet de bord que personne n'a demandé.
				if (rejeu.rejouer(slug, null)) {
					rejouees++;
				}
			}
			catch (RuntimeException panne) {
				// Chaque démonstration a SA transaction : celle qui échoue est
				// revenue en arrière, et les suivantes n'ont aucune raison d'être
				// sautées. Sans ce filet, la première panne emporterait la nuit
				// entière — et par ordre alphabétique, c'est « demo », la
				// démonstration vétérinaire montrée aux prospects, qui passe
				// d'abord.
				echecs++;
				JOURNAL.error("rejeu quotidien : « {} » a échoué, les autres continuent",
						slug, panne);
			}
		}
		// Une ligne par nuit, même quand tout va bien : sans elle, « la démo est
		// vide ce matin » ne se distingue pas de « la tâche n'a pas tourné ». Le
		// compte attendu est celui des démonstrations INSTALLÉES, pas des slugs
		// réservés : une démonstration qu'on n'a pas encore installée se
		// journalise en `info` dans le service et ne compte pas ici.
		if (echecs > 0) {
			JOURNAL.warn("rejeu quotidien : {} démonstration(s) rejouée(s) et {} en échec, "
					+ "sur {} slug(s) réservé(s)", rejouees, echecs, SLUGS_TRIES.size());
			return;
		}
		JOURNAL.info("rejeu quotidien : {} démonstration(s) rejouée(s) sur {} slug(s) réservé(s)",
				rejouees, SLUGS_TRIES.size());
	}
}
