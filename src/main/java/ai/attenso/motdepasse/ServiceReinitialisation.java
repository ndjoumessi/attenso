package ai.attenso.motdepasse;

import ai.attenso.courriel.ServiceCourriel;
import ai.attenso.inscription.Slug;
import ai.attenso.courriel.TravailDiffere;
import ai.attenso.securite.GenerateurReference;
import ai.attenso.tenant.ContexteTenant;
import ai.attenso.tenant.Tenant;
import ai.attenso.tenant.TenantRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Récupération de mot de passe.
 *
 * <p>Sans elle, une clinique qui perd son mot de passe est enfermée dehors
 * définitivement : il n'existe aucun autre chemin vers son tableau.
 *
 * <p><strong>Rien de ce que renvoie {@link #demander} ne dit si le compte
 * existe.</strong> Un message différent selon le cas transformerait ce
 * formulaire en annuaire : il suffirait d'essayer des adresses pour savoir
 * lesquelles sont clientes, information qui se revend. La page répond donc la
 * même chose à tout le monde, et c'est au courriel — ou à son absence — de
 * faire la différence.
 */
@Service
public class ServiceReinitialisation {

	private static final Logger JOURNAL =
			LoggerFactory.getLogger(ServiceReinitialisation.class);

	/**
	 * Une heure. Assez pour aller chercher ses courriels sur un autre appareil,
	 * assez court pour qu'un lien oublié dans une boîte partagée ne soit plus
	 * une clé.
	 */
	public static final Duration VALIDITE = Duration.ofHours(1);

	private final TenantRepository tenants;

	private final ReinitialisationDao dao;

	private final MotDePasseDao motsDePasseDao;

	private final ServiceCourriel courriels;

	private final GenerateurReference jetons;

	private final PasswordEncoder motsDePasse;

	private final Clock horloge;

	private final String baseUrl;

	private final JdbcTemplate jdbc;

	private final TravailDiffere differe;

	private final TransactionTemplate transaction;

	public ServiceReinitialisation(TenantRepository tenants, ReinitialisationDao dao,
			MotDePasseDao motsDePasseDao,
			ServiceCourriel courriels, GenerateurReference jetons,
			PasswordEncoder motsDePasse, Clock horloge, JdbcTemplate jdbc,
			TravailDiffere differe, TransactionTemplate transaction,
			@Value("${attenso.lien.base}") String baseUrl) {
		this.tenants = tenants;
		this.dao = dao;
		this.motsDePasseDao = motsDePasseDao;
		this.courriels = courriels;
		this.jetons = jetons;
		this.motsDePasse = motsDePasse;
		this.horloge = horloge;
		this.jdbc = jdbc;
		this.differe = differe;
		this.transaction = transaction;
		this.baseUrl = baseUrl;
	}

	/**
	 * Ouvre une demande et envoie le lien, si et seulement si le compte existe.
	 *
	 * <p>Ne rend rien, et ne fait RIEN sur le fil de la requête. C'est la
	 * seconde moitié de la promesse « la réponse ne dit pas si le compte
	 * existe » : répondre pareil ne suffit pas si l'on répond plus LENTEMENT
	 * quand le compte existe. Un envoi SMTP prend des centaines de
	 * millisecondes, là où un compte inconnu repartait en deux ou trois — un
	 * écart qui se chronomètre depuis n'importe où, et l'énumération revenait
	 * par la porte de derrière. Tout est donc remis à un fil d'exécution, y
	 * compris la recherche de la clinique : la requête repart en temps
	 * constant, quoi qu'il arrive ensuite.
	 *
	 * <p>Pas de délai artificiel ajouté : il ralentirait tout le monde sans
	 * rien garantir de plus, puisque le travail ne se mesure plus.
	 */
	public void demander(String slug, String email) {
		differe.plusTard(() -> {
			try {
				transaction.executeWithoutResult(etat -> traiter(slug, email));
			}
			catch (RuntimeException panne) {
				// Hors du fil de la requête, une exception ne remonte nulle
				// part : sans ce filet, une panne de base ferait disparaître
				// les demandes en silence.
				JOURNAL.error("demande de réinitialisation en échec : {}",
						panne.getMessage());
			}
		});
	}

	/**
	 * <p>Les deux sorties sans suite sont JOURNALISÉES. Muettes, elles
	 * laissaient trois chemins — clinique inconnue, compte inconnu, message
	 * parti — derrière un seul et même silence : impossible, en exploitation,
	 * de distinguer « le lien n'arrive pas » de « le lien n'est jamais parti ».
	 *
	 * <p>L'adresse n'y figure pas, seulement le slug. Le slug est public, il
	 * est imprimé sur le QR du comptoir ; l'adresse est celle d'un client, et
	 * un journal finit souvent ailleurs que sur la machine qui l'a écrit. Rien
	 * de tout cela ne sort vers l'appelant, qui reçoit la même réponse dans
	 * tous les cas.
	 */
	/**
	 * Ce qu'on accepte de recopier dans le journal.
	 *
	 * <p>Un slug inconnu est une chaîne d'appelant, bornée par une longueur et
	 * rien d'autre. Un retour à la ligne y forgerait une seconde ligne de
	 * journal, et le journal est justement ce sur quoi on s'appuie pour
	 * diagnostiquer.
	 */
	private static String pourLeJournal(String slug) {
		return Slug.bienForme(slug) ? slug : "<invalide>";
	}

	private void traiter(String slug, String email) {
		Optional<Tenant> clinique = tenants.findBySlugAndActifTrue(slug);
		if (clinique.isEmpty()) {
			JOURNAL.info("demande de réinitialisation : clinique inconnue « {} »",
					pourLeJournal(slug));
			return;
		}
		UUID tenantId = clinique.get().id();
		lier(tenantId);
		ContexteTenant.executer(tenantId, () -> {
			Optional<UUID> utilisateurId = dao.utilisateurActif(tenantId, email);
			if (utilisateurId.isEmpty()) {
				// Le slug du LOCATAIRE, pas celui qu'on a reçu : il vient de
				// la base, donc il a forcément la bonne forme.
				JOURNAL.info("demande de réinitialisation : compte inconnu dans « {} »",
						clinique.get().slug());
				return;
			}
			envoyer(clinique.get(), utilisateurId.get());
		});
	}

	/**
	 * Validité d'une INVITATION, bien plus longue que celle d'un oubli.
	 *
	 * <p>Une heure conviendrait mal : une invitation envoyée le vendredi soir
	 * doit encore marcher le lundi matin. Et le risque n'est pas le même — un
	 * lien d'oubli donne accès à un compte qui existe et travaille, un lien
	 * d'invitation ouvre un compte qui n'a jamais servi.
	 */
	public static final Duration VALIDITE_INVITATION = Duration.ofDays(7);

	private void envoyer(Tenant clinique, UUID utilisateurId) {
		// L'issue est IGNORÉE ICI, et c'est délibéré. La page « mot de passe
		// oublié » répond la même chose dans tous les cas — sinon le formulaire
		// devient un annuaire des cliniques clientes. Le demandeur n'est pas
		// authentifié : lui dire « le courriel n'est pas parti » lui
		// apprendrait que le compte existe.
		ouvrirEtEnvoyer(clinique, utilisateurId, VALIDITE,
				"Attenso — réinitialiser votre mot de passe", """
						Bonjour,

						Une réinitialisation du mot de passe a été demandée pour la \
						clinique « %s ».

						Pour choisir un nouveau mot de passe, ouvrez ce lien dans \
						l'heure qui vient :
						%s

						Si vous n'êtes pas à l'origine de cette demande, ignorez ce \
						message : votre mot de passe reste inchangé.
						""");
	}

	/**
	 * Invite un compte qui vient d'être créé à choisir son mot de passe.
	 *
	 * <p>Le même mécanisme que l'oubli, et c'est volontaire : un compte
	 * fraîchement créé n'a pas de mot de passe connu de son titulaire, ce qui
	 * est exactement la situation d'un oubli. L'alternative — un mot de passe
	 * provisoire transmis par le gérant — ferait circuler un secret par un
	 * canal qu'on ne maîtrise pas, et il resterait valable tant que personne
	 * n'y pense.
	 *
	 * @return vrai si le courriel est parti. L'appelant DOIT en faire quelque
	 *         chose : le gérant agit sur sa propre clinique, sur une adresse
	 *         qu'il vient de taper, et un succès sec le laisserait croire que
	 *         la personne a reçu son lien.
	 */
	public boolean inviter(Tenant clinique, UUID utilisateurId) {
		return ouvrirEtEnvoyer(clinique, utilisateurId, VALIDITE_INVITATION,
				// La première chose qu'un employé de garage reçoit du produit :
				// c'est la chaîne visible du serveur qui compte le plus.
				"Attenso — votre accès", """
						Bonjour,

						Un accès vient de vous être ouvert sur Attenso pour \
						« %s ».

						Choisissez votre mot de passe ici, sous sept jours :
						%s

						Si vous ne vous attendiez pas à ce message, ignorez-le : \
						sans mot de passe choisi, l'accès ne s'ouvre pas.
						""");
	}

	private boolean ouvrirEtEnvoyer(Tenant clinique, UUID utilisateurId, Duration validite,
			String sujet, String modele) {
		String jeton = jetons.suivante() + jetons.suivante();
		Instant maintenant = horloge.instant();
		dao.ouvrir(UUID.randomUUID(), clinique.id(), utilisateurId, empreinte(jeton),
				maintenant.plus(validite), maintenant);

		String lien = baseUrl + "/reinitialisation/" + jeton;
		boolean parti = courriels.envoyer(dao.emailDe(utilisateurId), sujet,
				modele.formatted(clinique.nom(), lien));
		if (parti) {
			// Le SUCCÈS parle, lui aussi. Sans cette ligne, le seul journal de
			// ce chemin était celui de l'échec, et son absence ne prouvait rien.
			JOURNAL.info("lien envoyé pour la clinique {}", clinique.slug());
		}
		else {
			// On garde la demande ouverte : l'exploitant peut encore dépanner,
			// et l'échec n'est pas la faute du client.
			JOURNAL.error("lien non envoyé pour la clinique {}", clinique.slug());
		}
		// L'issue est RENDUE, et non plus seulement journalisée. Elle était
		// connue ici depuis toujours et jetée sur place : les deux chemins
		// d'invitation rendaient donc un succès au gérant alors que le courriel
		// n'était pas parti. Mesuré le 2026-12-02 : « lien non envoyé » et
		// « invitation renvoyée » dans le journal, 204 sur le fil, rien à
		// l'écran. C'est l'appelant qui décide d'en parler ou de se taire.
		return parti;
	}

	/**
	 * Pose le nouveau mot de passe, si le jeton est encore valable.
	 *
	 * @return vrai si le mot de passe a changé.
	 */
	@Transactional
	public boolean reinitialiser(String jeton, String nouveauMotDePasse) {
		String empreinte = empreinte(jeton);
		UUID tenantId = dao.tenantDe(empreinte).orElse(null);
		if (tenantId == null) {
			return false;
		}
		lier(tenantId);
		return ContexteTenant.avec(tenantId, () ->
				dao.consommer(empreinte, horloge.instant()).map(utilisateurId -> {
					// L'écriture peut ne rien toucher : le compte a pu être
					// désactivé entre la consommation du jeton et ici. Rendre
					// « fait » dans ce cas annoncerait un mot de passe posé qui
					// ne l'est pas, et la personne chercherait longtemps.
					boolean pose = motsDePasseDao.poserLeMotDePasse(utilisateurId,
							motsDePasse.encode(nouveauMotDePasse), horloge.instant())
							.isPresent();
					if (pose) {
						JOURNAL.info("mot de passe réinitialisé pour un compte de la "
								+ "clinique {}", tenantId);
					}
					return pose;
				}).orElse(false));
	}

	/**
	 * Lie la clinique sur LA CONNEXION COURANTE.
	 *
	 * <p>Lier le ThreadLocal ne suffit pas : {@code SourceDonneesCloisonnee}
	 * pousse le réglage au moment où la connexion est obtenue, or
	 * {@code @Transactional} l'a déjà ouverte — avant que l'on sache de quelle
	 * clinique on parle. Sans ça, les politiques RLS masquent la table
	 * {@code utilisateur} et la demande d'oubli ne trouve jamais personne. Même
	 * parade qu'à l'inscription et dans le webhook de paiement ; c'est la
	 * troisième fois que ce piège se présente dans ce dépôt.
	 */
	private void lier(UUID tenantId) {
		jdbc.queryForObject("SELECT set_config('attenso.tenant_id', ?, true)", String.class,
				tenantId.toString());
	}

	/**
	 * L'empreinte du jeton, pour ne jamais stocker le jeton lui-même.
	 *
	 * <p>SHA-256 nu et non bcrypt, contrairement aux mots de passe : ce jeton
	 * fait 24 caractères tirés au hasard, il n'a ni dictionnaire ni réutilisation
	 * à redouter, et il vit une heure. Un bcrypt par vérification coûterait du
	 * temps de calcul pour une résistance dont il n'a pas besoin.
	 */
	static String empreinte(String jeton) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(jeton.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException("SHA-256 absent de la plateforme", impossible);
		}
	}
}
