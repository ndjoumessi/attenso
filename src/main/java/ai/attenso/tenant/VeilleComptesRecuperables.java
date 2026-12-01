package ai.attenso.tenant;

import ai.attenso.courriel.ResolveurMx;
import ai.attenso.courriel.ResolveurMx.Joignabilite;
import ai.attenso.utilisateur.Utilisateur;
import ai.attenso.utilisateur.UtilisateurRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Au démarrage, nomme les comptes qu'on ne pourra JAMAIS récupérer.
 *
 * <p><strong>Pourquoi cette veille existe : elle a déjà coûté un locataire.</strong>
 * La démonstration {@code demo-garage} a été perdue définitivement parce que son
 * compte portait une adresse à un domaine non déposé. Le lien de
 * réinitialisation partait vers le vide, le jeton n'existe en base que haché, et
 * aucune route d'exploitant ne pose un mot de passe. Le locataire reste en base,
 * ses pages répondent, et personne ne peut plus s'y connecter.
 *
 * <p>Rien ne le signalait. La perte ne se découvre qu'au moment précis où l'on
 * essaie de récupérer le compte — c'est-à-dire trop tard, par construction.
 *
 * <p><strong>C'est un AVERTISSEMENT, pas un refus de démarrer</strong>, pour la
 * même raison que {@code VeilleVersionBase} : faire tomber le service d'une
 * clinique pour une adresse douteuse serait une panne provoquée par la garde
 * elle-même.
 *
 * <p><strong>Le travail est borné, et pas par prudence décorative.</strong>
 * L'inscription en ligne est ouverte : n'importe qui peut créer un locataire
 * dont le domaine ne répond jamais au DNS. Une résolution par compte, en série,
 * à deux secondes pièce, ferait d'un démarrage une affaire de minutes — et la
 * sonde de santé de l'hébergeur ferait échouer le déploiement. Deux bornes :
 * les domaines sont résolus UNE fois chacun, et au-delà d'un budget total le
 * reste est déclaré {@code INDETERMINE} sans être interrogé. Dire « je ne sais
 * pas » est exact ; retarder le démarrage ne l'est pas.
 *
 * <p>La veille reste sur le chemin de démarrage, délibérément : c'est là qu'on
 * lit les avertissements de ce produit, à côté de {@code ControleExpediteurs} et
 * de {@code VeilleVersionBase}. Une fois le travail borné, le motif de la
 * déplacer tombe.
 */
@Component
public class VeilleComptesRecuperables implements ApplicationRunner {

	private static final Logger JOURNAL =
			LoggerFactory.getLogger(VeilleComptesRecuperables.class);

	/** Au-delà, on cesse d'interroger le DNS et on l'avoue. */
	private static final Duration BUDGET = Duration.ofSeconds(10);

	private final TenantRepository tenants;

	private final UtilisateurRepository utilisateurs;

	private final ResolveurMx resolveur;

	private final Clock horloge;

	public VeilleComptesRecuperables(TenantRepository tenants,
			UtilisateurRepository utilisateurs, ResolveurMx resolveur, Clock horloge) {
		this.tenants = tenants;
		this.utilisateurs = utilisateurs;
		this.resolveur = resolveur;
		this.horloge = horloge;
	}

	@Override
	public void run(ApplicationArguments arguments) {
		for (Constat constat : examiner()) {
			switch (constat.verdict()) {
				case SANS_MX -> JOURNAL.warn(
						"clinique « {} » : le compte « {} » est IRRÉCUPÉRABLE — le domaine "
								+ "« {} » ne peut pas recevoir de courrier, donc aucun lien de "
								+ "réinitialisation ne lui parviendra jamais. Changer l'adresse "
								+ "AVANT de perdre le mot de passe",
						constat.slug(), masquer(constat.email()), constat.domaine());
				case INDETERMINE -> JOURNAL.info(
						"clinique « {} » : joignabilité du domaine « {} » indéterminée",
						constat.slug(), constat.domaine());
				case JOIGNABLE -> {
					// Rien à dire : c'est le cas normal, et le journal de
					// démarrage n'a pas à lister tous les comptes sains.
				}
			}
		}
	}

	/**
	 * @return un constat par compte actif, exposé pour que les tests lisent des
	 *         verdicts plutôt que des lignes de journal.
	 */
	public List<Constat> examiner() {
		Instant echeance = horloge.instant().plus(BUDGET);
		Map<String, Joignabilite> dejaVus = new HashMap<>();
		List<Constat> constats = new ArrayList<>();

		for (Tenant clinique : tenants.findAllByActifTrue()) {
			// DANS le contexte du locataire : hors contexte, le cloisonnement
			// par row level security ne rendrait aucun utilisateur.
			ContexteTenant.executer(clinique.id(), () -> {
				for (Utilisateur compte : utilisateurs.findByTenantIdAndActifTrue(clinique.id())) {
					String domaine = domaineDe(compte.email());
					constats.add(new Constat(clinique.slug(), compte.email(), domaine,
							verdictDe(domaine, dejaVus, echeance)));
				}
			});
		}
		return List.copyOf(constats);
	}

	/**
	 * Un domaine n'est résolu qu'une fois, et seulement tant qu'il reste du
	 * budget. Un domaine déjà connu est rendu même hors budget : le relire ne
	 * coûte rien, et le déclarer indéterminé alors qu'on SAIT serait un
	 * mensonge par économie.
	 */
	private Joignabilite verdictDe(String domaine, Map<String, Joignabilite> dejaVus,
			Instant echeance) {
		Joignabilite connu = dejaVus.get(domaine);
		if (connu != null) {
			return connu;
		}
		if (!horloge.instant().isBefore(echeance)) {
			return Joignabilite.INDETERMINE;
		}
		Joignabilite verdict = resolveur.joignabilite(domaine);
		dejaVus.put(domaine, verdict);
		return verdict;
	}

	/** Ce qu'on a constaté d'un compte. */
	public record Constat(String slug, String email, String domaine, Joignabilite verdict) {
	}

	/**
	 * L'adresse ne va PAS entière dans le journal.
	 *
	 * <p>C'est la règle que {@code CourrielSmtp} porte déjà : un journal
	 * d'erreurs finit souvent ailleurs que sur la machine qui l'a écrit. Le
	 * domaine, lui, reste en clair — c'est lui qui est en cause, et le masquer
	 * rendrait l'avertissement inexploitable.
	 */
	static String masquer(String email) {
		if (email == null || email.isBlank()) {
			return "";
		}
		int arobase = email.lastIndexOf('@');
		if (arobase <= 0) {
			return "…";
		}
		return email.charAt(0) + "…" + email.substring(arobase);
	}

	private static String domaineDe(String email) {
		if (email == null) {
			return "";
		}
		int arobase = email.lastIndexOf('@');
		return arobase < 0 ? "" : email.substring(arobase + 1);
	}
}
