package ai.attenso.tenant;

import ai.attenso.courriel.ResolveurMx;
import ai.attenso.courriel.ResolveurMx.Joignabilite;
import ai.attenso.utilisateur.Utilisateur;
import ai.attenso.utilisateur.UtilisateurRepository;
import java.util.ArrayList;
import java.util.List;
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
 * C'est la même forme de panne que l'envoi de courriels éteint : invisible tant
 * que personne n'en a besoin, définitive quand quelqu'un en a besoin.
 *
 * <p><strong>C'est un AVERTISSEMENT, pas un refus de démarrer</strong>, pour la
 * même raison que {@code VeilleVersionBase} : une adresse douteuse n'est pas une
 * panne, et faire tomber le service d'une clinique pour ça serait une panne
 * provoquée par la garde elle-même.
 *
 * <p>Le DNS muet ne vaut pas condamnation : {@code INDETERMINE} se dit, et ne
 * se confond pas avec {@code SANS_MX}. Confondre les deux ferait crier la
 * veille à chaque hoquet réseau du démarrage, et on cesserait de la lire.
 */
@Component
public class VeilleComptesRecuperables implements ApplicationRunner {

	private static final Logger JOURNAL =
			LoggerFactory.getLogger(VeilleComptesRecuperables.class);

	private final TenantRepository tenants;

	private final UtilisateurRepository utilisateurs;

	private final ResolveurMx resolveur;

	public VeilleComptesRecuperables(TenantRepository tenants,
			UtilisateurRepository utilisateurs, ResolveurMx resolveur) {
		this.tenants = tenants;
		this.utilisateurs = utilisateurs;
		this.resolveur = resolveur;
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
						constat.slug(), constat.email(), constat.domaine());
				case INDETERMINE -> JOURNAL.info(
						"clinique « {} » : joignabilité du domaine « {} » indéterminée, "
								+ "le DNS n'a pas répondu",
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
		List<Constat> constats = new ArrayList<>();
		for (Tenant clinique : tenants.findAllByActifTrue()) {
			// DANS le contexte du locataire : hors contexte, le cloisonnement
			// par row level security ne rendrait aucun utilisateur.
			ContexteTenant.executer(clinique.id(), () -> {
				for (Utilisateur compte : utilisateurs.findByTenantIdAndActifTrue(clinique.id())) {
					String domaine = domaineDe(compte.email());
					constats.add(new Constat(clinique.slug(), compte.email(), domaine,
							resolveur.joignabilite(domaine)));
				}
			});
		}
		return List.copyOf(constats);
	}

	/** Ce qu'on a constaté d'un compte. */
	public record Constat(String slug, String email, String domaine, Joignabilite verdict) {
	}

	private static String domaineDe(String email) {
		if (email == null) {
			return "";
		}
		int arobase = email.lastIndexOf('@');
		return arobase < 0 ? "" : email.substring(arobase + 1);
	}
}
