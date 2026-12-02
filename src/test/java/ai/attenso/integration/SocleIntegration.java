package ai.attenso.integration;

import ai.attenso.tenant.ContexteTenant;
import ai.attenso.utilisateur.Role;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Socle des tests d'intégration : un vrai PostgreSQL, et surtout <strong>deux
 * rôles</strong>.
 *
 * <p>Ce détail n'est pas du décor. Les politiques RLS ne s'appliquent pas au
 * propriétaire des tables : tester avec un seul rôle donnerait des tests verts
 * sur un cloisonnement inexistant en production. Flyway migre donc en
 * propriétaire, et l'application tourne en {@code attenso_app} — exactement
 * comme dans {@code compose.yaml}.
 *
 * <p>Les ordonnanceurs sont repoussés à l'infini : les tâches sont appelées à
 * la main, pour que les tests ne dépendent pas d'un délai.
 */
@SpringBootTest
@Import({ ai.attenso.paiement.PasserelleFausse.Config.class,
		ai.attenso.courriel.ResolveurMxFactice.class,
		TravailSurPlace.class })
public abstract class SocleIntegration {

	protected static final String ROLE_APPLICATIF = "attenso_app";

	private static final String MDP_APPLICATIF = "mdp_de_test";

	private static final String JAMAIS = "0 0 5 31 2 *";

	/** Au-delà, ce n'est plus de la contention mais un verrou qui ne lâche pas. */
	private static final int TENTATIVES_NETTOYAGE = 5;

	/** Secret de signature des webhooks, pour les tests seulement. */
	protected static final String SECRET_WEBHOOK = "whsec_secret_de_test";

	/**
	 * Un seul conteneur pour toutes les classes de test, démarré ici et jamais
	 * arrêté (Ryuk le nettoie à la fin du JVM).
	 *
	 * <p>Ce n'est pas une optimisation. Avec {@code @Container}, JUnit arrête le
	 * conteneur à la fin de chaque classe ; la classe suivante en démarre un
	 * neuf et vide, alors que le contexte Spring est mis en cache et ne rejoue
	 * donc pas les migrations. On obtient un schéma absent sur une base
	 * joignable, c'est-à-dire la panne la plus déroutante possible.
	 */
	/**
	 * La MÊME version majeure que la production, qui sert du 18.7 sur Railway.
	 *
	 * <p>Tester sur une majeure d'écart revient à valider les migrations et le
	 * cloisonnement par <em>row level security</em> sur un moteur qui n'est pas
	 * celui qui garde les données. C'est la seule divergence qu'on ne peut pas
	 * rattraper après coup : une base migrée de travers ne se reconstruit pas.
	 *
	 * <p>Le tag {@code 18-alpine} vaut 18.7 à ce jour, soit exactement la
	 * production. Rien n'impose automatiquement cet alignement — il n'y a aucun
	 * moyen de lire la version de la production depuis un test. À revoir quand
	 * Railway passera une majeure.
	 */
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
			// Chaque contexte Spring distinct garde son propre pool, mis en cache jusqu'à la
			// fin de la JVM : à 100 connexions (le défaut) la suite s'y heurtait dès qu'une
			// configuration de plus s'ajoutait, et le contexte suivant ne se chargeait plus.
			.withCommand("postgres", "-c", "max_connections=300");

	static {
		POSTGRES.start();
	}

	@DynamicPropertySource
	static void proprietes(DynamicPropertyRegistry registre) {
		registre.add("spring.flyway.url", POSTGRES::getJdbcUrl);
		registre.add("spring.flyway.user", POSTGRES::getUsername);
		registre.add("spring.flyway.password", POSTGRES::getPassword);
		registre.add("spring.flyway.placeholders.roleApplicatif", () -> ROLE_APPLICATIF);
		registre.add("spring.flyway.placeholders.mdpRoleApplicatif", () -> MDP_APPLICATIF);

		registre.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registre.add("spring.datasource.username", () -> ROLE_APPLICATIF);
		registre.add("spring.datasource.password", () -> MDP_APPLICATIF);

		registre.add("attenso.jeton.secret",
				() -> "secret-de-test-assez-long-pour-hmac-sha256-aucun-usage-reel");
		registre.add("attenso.lien.base", () -> "https://attenso.test");

		registre.add("attenso.file.periode-tick", () -> 3_600_000);
		registre.add("attenso.sms.periode-balayage", () -> 3_600_000);
		// Oubliée, et ça coûtait des CI rouges : `Surveillance.controler()`
		// interroge `notification` et `ticket`, deux des six tables que
		// `viderLesTables` tronque. Toutes les 60 s elle prenait un verrou
		// partagé pendant qu'un TRUNCATE demandait l'exclusif sur les six —
		// « deadlock detected », deux fois en une heure le 2026-12-01, sur
		// deux PR et deux classes différentes.
		registre.add("attenso.supervision.periode", () -> 3_600_000);
		registre.add("attenso.file.cron-purge", () -> JAMAIS);
		// Les cinq autres, trouvés par `OrdonnanceursMuetsTest` à son premier
		// passage. Ce sont des crons à HEURE FIXE : la suite n'aurait déraillé
		// qu'à 3 h 15, 9 h 30 ou 18 h — une instabilité qui dépend de l'heure
		// du jour, c'est-à-dire la pire à diagnostiquer.
		registre.add("attenso.facturation.cron", () -> JAMAIS);
		registre.add("attenso.agenda.cron-generation", () -> JAMAIS);
		registre.add("attenso.agenda.cron-rappel", () -> JAMAIS);
		registre.add("attenso.carnet.cron-rappel", () -> JAMAIS);
		// Celle-ci est née aujourd'hui, et elle n'appelle pas la base mais le
		// VRAI Brevo : neutralisée dans son test de câblage, elle ne l'était
		// pas ici. Un lundi à 5 h, la suite d'intégration aurait appelé le
		// prestataire.
		registre.add("attenso.brevo.cron-veille", () -> JAMAIS);
		// Le rejeu quotidien des démonstrations EFFACE : lâché pendant la suite,
		// il viderait les cliniques que les tests viennent de semer. Les tests
		// qui l'éprouvent appellent la méthode directement.
		registre.add("attenso.amorce.cron-rejeu", () -> JAMAIS);

		// Stripe est configuré POUR DE BON côté secret de webhook : la
		// vérification de signature est le seul rempart de cette route, et la
		// tester avec un secret factice mais un vrai HMAC est tout l'intérêt.
		// La clé d'API, elle, ne sert jamais — la passerelle est remplacée.
		registre.add("attenso.paiement.cle", () -> "sk_test_jamais_appelee");
		registre.add("attenso.paiement.secret-webhook", () -> SECRET_WEBHOOK);
		registre.add("attenso.paiement.prix.comptoir", () -> "price_comptoir");
		registre.add("attenso.paiement.prix.clinique", () -> "price_clinique");
		registre.add("attenso.paiement.prix.centre", () -> "price_centre");
		registre.add("attenso.paiement.cron-fin", () -> JAMAIS);

		// Une identité d'éditeur complète, sinon chaque test journaliserait une
		// ERROR « vous vendez sans mentions légales » — et une ERROR à chaque
		// exécution apprend à ignorer les ERROR. La règle elle-même est testée
		// à part, dans VeilleMentionsLegalesTest.
		registre.add("attenso.editeur.denomination", () -> "Attenso (tests)");
		registre.add("attenso.editeur.siege", () -> "1 rue de Test, 13000 Marseille");
		registre.add("attenso.editeur.siret", () -> "00000000000000");
		registre.add("attenso.editeur.directeur-publication", () -> "Prénom Nom");
		registre.add("attenso.editeur.email", () -> "contact@attenso.test");
		registre.add("attenso.editeur.hebergeur", () -> "Hébergeur de test");
		registre.add("attenso.editeur.hebergeur-adresse", () -> "2 rue de Test, 75000 Paris");
	}

	@Autowired
	protected JdbcTemplate applicatif;

	@Autowired
	protected PasswordEncoder motsDePasse;

	/** Connexion propriétaire : sert au nettoyage, hors RLS. */
	protected JdbcTemplate proprietaire;

	@Autowired
	protected ai.attenso.web.LimiteurDebit limiteur;

	/** L'horloge du produit : Europe/Paris, et non le fuseau de la machine. */
	@Autowired
	protected Clock horloge;

	/**
	 * « Aujourd'hui » du point de vue de la clinique.
	 *
	 * <p>À préférer à {@code LocalDate.now()} partout : le produit date dans le
	 * fuseau de la clinique, et un test qui date dans celui de la machine
	 * échoue entre 23 h et minuit UTC — une heure par jour où le CI, qui tourne
	 * en UTC, est rouge sans que le code soit en cause. {@code JourDesTestsTest}
	 * l'impose.
	 */
	protected LocalDate aujourdhui() {
		return LocalDate.now(horloge);
	}

	@BeforeEach
	void preparerLeSocle() {
		// Le limiteur est en mémoire et vit aussi longtemps que le contexte
		// Spring, donc d'un cas de test au suivant : sans ce nettoyage, le
		// quatrième appel d'une classe se fait refuser pour une raison qui
		// n'a rien à voir avec ce qu'elle teste.
		limiteur.vider();
		DriverManagerDataSource source = new DriverManagerDataSource(POSTGRES.getJdbcUrl(),
				POSTGRES.getUsername(), POSTGRES.getPassword());
		this.proprietaire = new JdbcTemplate(source);
		viderLesTables();
	}

	@AfterEach
	void delierLeTenant() {
		ContexteTenant.delier();
	}

	/**
	 * Le nettoyage RENONCE et RECOMMENCE plutôt que de mourir en blocage.
	 *
	 * <p>Quatre CI rouges le 2026-12-01 sur « deadlock detected », et trois
	 * corrections avant de comprendre. PostgreSQL nommait pourtant les
	 * relations par leur oid ; une sonde jetable les a traduites — 16402 est
	 * {@code tenant}, 16450 {@code ticket}, 16519 {@code journal_acces}.
	 *
	 * <p>Deux blocages, deux inversions OPPOSÉES :
	 *
	 * <pre>
	 * TRUNCATE attend ticket   ← l'application tient ticket, veut journal_acces
	 * TRUNCATE attend ticket   ← l'application tient ticket, veut tenant
	 * </pre>
	 *
	 * <p><strong>Aucun ordre de tables ne peut donc convenir</strong> :
	 * l'application elle-même n'a pas d'ordre de verrous cohérent — un chemin
	 * va du ticket vers le journal, un autre du ticket vers le locataire par
	 * une vérification de clé étrangère. Réordonner la liste ne faisait que
	 * déplacer le cycle, ce qui a été mesuré et non supposé.
	 *
	 * <p>D'où ce traitement, qui est le seul correct ici : un plafond
	 * d'attente, puis on relâche TOUT et on retente. Relâcher est ce qui
	 * dénoue le cycle — la transaction applicative finit, et la tentative
	 * suivante passe. Ce n'est pas un contournement : c'est la façon standard
	 * de nettoyer une base que quelqu'un d'autre peut encore toucher.
	 *
	 * <p>Ce que ça ne répare PAS : la transaction applicative encore ouverte
	 * au moment du nettoyage. Deux tentatives pour l'éliminer ont échoué —
	 * les ordonnanceurs, puis le travail différé — et sont consignées dans
	 * {@code docs/dette-ouverte.md}. Les deux corrigeaient de vrais défauts,
	 * aucune n'était la cause.
	 */
	private void viderLesTables() {
		RuntimeException derniere = null;
		for (int tentative = 1; tentative <= TENTATIVES_NETTOYAGE; tentative++) {
			try {
				// UN SEUL execute, et c'est ESSENTIEL : `proprietaire` est bâti
				// sur un DriverManagerDataSource, qui ouvre une connexion NEUVE
				// à chaque appel. Deux execute() séparés mettaient donc le
				// plafond sur une connexion aussitôt refermée, et le TRUNCATE
				// repartait sans aucune limite. Mesuré le 2026-12-01 contre un
				// verrou concurrent : séparé 12 042 ms sans panne, groupé
				// 2 108 ms avec panne. Ne pas redécouper.
				proprietaire.execute("""
						SET lock_timeout = '2s';
						TRUNCATE tenant, utilisateur, ticket, notification,
						         journal_acces, commande
						CASCADE
						""");
				return;
			}
			catch (DataAccessException contention) {
				// Le `catch` relâche les verrous déjà pris : c'est LUI qui
				// dénoue le cycle, pas la nouvelle tentative.
				derniere = contention;
				nommerLesTransactionsOuvertes(tentative, contention);
			}
		}
		throw new IllegalStateException(
				"nettoyage des tables impossible après " + TENTATIVES_NETTOYAGE
						+ " tentatives : une transaction applicative tient les "
						+ "verrous durablement, ce n'est plus de la contention",
				derniere);
	}


	/**
	 * SONDE — nomme QUI tenait les verrous, au moment précis où la contention
	 * se produit.
	 *
	 * <p>Elle ne regarde pas avant le nettoyage, et c'est voulu : une sonde
	 * préalable a tourné sur toute la suite locale sans rien trouver, ce qui
	 * est cohérent — en local rien n'est en vol au nettoyage, et le local ne
	 * bloque jamais. La panne est une RENCONTRE, donc seule la photo prise à
	 * l'instant de la rencontre a une valeur.
	 *
	 * <p>Elle ne coûte rien quand tout va bien : elle ne s'exécute que dans le
	 * {@code catch}. À retirer quand le coupable sera nommé.
	 */
	private void nommerLesTransactionsOuvertes(int tentative, DataAccessException cause) {
		System.out.println("[SONDE] " + getClass().getSimpleName() + " tentative "
				+ tentative + " refusée : "
				+ String.valueOf(cause.getMostSpecificCause().getMessage())
						.replace('\n', ' '));
		try {
			List<Map<String, Object>> vues = proprietaire.queryForList("""
					SELECT a.pid,
					       a.state,
					       coalesce(a.wait_event_type, '-') AS attente,
					       round(extract(epoch FROM (now() - a.xact_start)) * 1000) AS age_ms,
					       left(regexp_replace(coalesce(a.query, ''), '\s+', ' ', 'g'), 200)
					           AS requete,
					       coalesce(string_agg(DISTINCT c.relname || ':' || l.mode, ', '), '-')
					           AS verrous
					FROM pg_stat_activity a
					LEFT JOIN pg_locks l ON l.pid = a.pid AND l.locktype = 'relation'
					LEFT JOIN pg_class c ON c.oid = l.relation AND c.relkind = 'r'
					WHERE a.datname = current_database()
					  AND a.pid <> pg_backend_pid()
					  AND a.xact_start IS NOT NULL
					GROUP BY a.pid, a.state, a.wait_event_type, a.xact_start, a.query
					ORDER BY a.xact_start
					""");
			if (vues.isEmpty()) {
				System.out.println("[SONDE]   aucune autre transaction ouverte — "
						+ "le tenant des verrous avait déjà fini");
				return;
			}
			for (Map<String, Object> ligne : vues) {
				System.out.println("[SONDE]   pid=" + ligne.get("pid")
						+ " état=" + ligne.get("state")
						+ " attente=" + ligne.get("attente")
						+ " âge=" + ligne.get("age_ms") + "ms"
						+ "\n[SONDE]     verrous : " + ligne.get("verrous")
						+ "\n[SONDE]     requête : " + ligne.get("requete"));
			}
		}
		catch (DataAccessException illisible) {
			System.out.println("[SONDE]   illisible : " + illisible.getMessage());
		}
	}



	/** Clinique dont l'expéditeur SMS est enregistré : le cas normal. */
	protected UUID creerClinique(String slug, String nom, int seuilPrevenir,
			int delaiGraceSecondes) {
		return creerClinique(slug, nom, seuilPrevenir, delaiGraceSecondes, "Attenso");
	}

	/**
	 * @param expediteurSms {@code null} pour une clinique dont le nom n'est pas
	 *        encore validé par les opérateurs — état réel pendant toute
	 *        l'installation d'un nouveau client.
	 */
	protected UUID creerClinique(String slug, String nom, int seuilPrevenir,
			int delaiGraceSecondes, String expediteurSms) {
		UUID id = UUID.randomUUID();
		proprietaire.update("""
				INSERT INTO tenant (id, slug, nom, fuseau, delai_grace_secondes,
				                    seuil_prevenir, actif, expediteur_sms)
				VALUES (?, ?, ?, 'Europe/Paris', ?, ?, true, ?)
				""", id, slug, nom, delaiGraceSecondes, seuilPrevenir, expediteurSms);
		return id;
	}

	/**
	 * Appaire un écran de salle d'attente et rend son jeton (EF-601).
	 *
	 * <p>Séparé de la création : une clinique sans écran est le cas par défaut
	 * (EF-603), et les tests doivent pouvoir l'exprimer sans rien passer.
	 */
	protected String appairerEcran(UUID tenantId, String jeton) {
		proprietaire.update("UPDATE tenant SET jeton_ecran = ? WHERE id = ?", jeton, tenantId);
		return jeton;
	}

	protected String statutNotification(UUID tenantId, String type) {
		return proprietaire.queryForObject("""
				SELECT statut FROM notification WHERE tenant_id = ? AND type = ?
				ORDER BY cree_le DESC LIMIT 1
				""", String.class, tenantId, type);
	}

	protected String erreurNotification(UUID tenantId) {
		return proprietaire.queryForObject("""
				SELECT erreur FROM notification WHERE tenant_id = ?
				ORDER BY cree_le DESC LIMIT 1
				""", String.class, tenantId);
	}

	protected UUID creerUtilisateur(UUID tenantId, String email, String motDePasse, Role role) {
		UUID id = UUID.randomUUID();
		proprietaire.update("""
				INSERT INTO utilisateur (id, tenant_id, email, mdp_hash, role, actif)
				VALUES (?, ?, ?, ?, ?, true)
				""", id, tenantId, email, motsDePasse.encode(motDePasse), role.name());
		return id;
	}

	/** Compte les notifications d'un type, vues depuis le propriétaire (hors RLS). */
	protected long compterNotifications(UUID tenantId, String type) {
		Long total = proprietaire.queryForObject("""
				SELECT count(*) FROM notification WHERE tenant_id = ? AND type = ?
				""", Long.class, tenantId, type);
		return total == null ? 0 : total;
	}

	protected String dernierCorps(UUID tenantId, String type) {
		return proprietaire.queryForObject("""
				SELECT corps FROM notification WHERE tenant_id = ? AND type = ?
				ORDER BY cree_le DESC LIMIT 1
				""", String.class, tenantId, type);
	}

	protected DataSource sourceApplicative() {
		return applicatif.getDataSource();
	}
}
