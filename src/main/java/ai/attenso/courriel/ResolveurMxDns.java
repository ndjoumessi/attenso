package ai.attenso.courriel;

import java.util.Hashtable;
import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import org.springframework.stereotype.Component;

/**
 * Résolution MX par le DNS du système, via JNDI — rien à ajouter au projet.
 *
 * <p><strong>L'absence de MX ne suffit pas à conclure.</strong> La RFC 5321
 * prévoit qu'un domaine sans MX mais avec un A reçoit quand même son courrier,
 * l'adresse servant de MX implicite. Conclure sur le seul MX ferait donc
 * rougir la veille sur des domaines parfaitement sains — une veille qui crie
 * au loup est une veille qu'on cesse de lire.
 *
 * <p><strong>Les délais sont bornés, et c'est structurel.</strong> Cette
 * résolution tourne au démarrage : un DNS muet sans plafond retarderait le
 * démarrage de l'application pour une information qui n'est qu'un
 * avertissement.
 *
 * <p>Ce qui n'est PAS couvert par un test, et volontairement : la glue JNDI
 * elle-même. L'éprouver demanderait de résoudre de vrais domaines, donc de
 * dépendre du réseau. C'est {@link ResolveurMx} qui est stubé dans les tests,
 * et la veille qui porte la logique.
 */
@Component
public class ResolveurMxDns implements ResolveurMx {

	private static final String DELAI_MS = "2000";

	private static final String ESSAIS = "1";

	@Override
	public Joignabilite joignabilite(String domaine) {
		if (domaine == null || domaine.isBlank()) {
			return Joignabilite.SANS_MX;
		}
		try {
			DirContext dns = new InitialDirContext(reglages());
			return verdict(dns.getAttributes(domaine, new String[] { "MX", "A" }));
		}
		catch (NamingException panne) {
			return verdictDePanne(panne);
		}
	}

	/**
	 * La règle de décision, isolée de JNDI pour être éprouvable sans réseau.
	 *
	 * <p>Un domaine sans MX mais avec un A reçoit son courrier, l'adresse
	 * servant de MX implicite (RFC 5321). Conclure sur le seul MX ferait
	 * rougir la veille sur des domaines sains.
	 */
	static Joignabilite verdict(Attributes trouve) {
		return (porte(trouve, "MX") || porte(trouve, "A"))
				? Joignabilite.JOIGNABLE
				: Joignabilite.SANS_MX;
	}

	private static boolean porte(Attributes trouve, String type) {
		return trouve != null && trouve.get(type) != null && trouve.get(type).size() > 0;
	}

	/**
	 * Ce qu'une panne du DNS permet de conclure, isolé pour être éprouvable.
	 *
	 * <p>NXDOMAIN est un FAIT : le domaine n'existe pas au registre, donc il ne
	 * recevra jamais rien. Tout le reste — délai dépassé, serveur injoignable —
	 * est une IGNORANCE. Les confondre ferait accuser un compte sain d'être
	 * perdu au premier hoquet réseau du démarrage.
	 */
	static Joignabilite verdictDePanne(NamingException panne) {
		return (panne instanceof NameNotFoundException)
				? Joignabilite.SANS_MX
				: Joignabilite.INDETERMINE;
	}

	private static Hashtable<String, String> reglages() {
		Hashtable<String, String> env = new Hashtable<>();
		env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
		env.put("com.sun.jndi.dns.timeout.initial", DELAI_MS);
		env.put("com.sun.jndi.dns.timeout.retries", ESSAIS);
		return env;
	}
}
