package ai.attenso.courriel;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.courriel.ResolveurMx.Joignabilite;
import javax.naming.directory.Attributes;
import javax.naming.directory.BasicAttributes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La règle de décision seule, sans réseau.
 *
 * <p>La glue JNDI n'est volontairement pas couverte : l'éprouver demanderait
 * de résoudre de vrais domaines. Ce qui est éprouvé ici, c'est ce qui se
 * décide — et notamment la règle du A comme MX implicite, qui sans elle ferait
 * déclarer irrécupérables des comptes parfaitement sains.
 */
class ResolveurMxDnsTest {

	private static Attributes avec(String type, String valeur) {
		return new BasicAttributes(type, valeur);
	}

	@Test
	@DisplayName("un MX rend JOIGNABLE")
	void mxRendJoignable() {
		assertThat(ResolveurMxDns.verdict(avec("MX", "10 mx.clinique.test")))
				.isEqualTo(Joignabilite.JOIGNABLE);
	}

	/**
	 * La règle qui évite les fausses alertes : RFC 5321, le A tient lieu de MX.
	 * Sans elle, tout domaine servant son courrier sans MX déclaré serait
	 * annoncé irrécupérable.
	 */
	@Test
	@DisplayName("pas de MX mais un A rend JOIGNABLE : le A tient lieu de MX")
	void aSeulRendJoignable() {
		assertThat(ResolveurMxDns.verdict(avec("A", "203.0.113.7")))
				.isEqualTo(Joignabilite.JOIGNABLE);
	}

	@Test
	@DisplayName("ni MX ni A rend SANS_MX")
	void rienRendSansMx() {
		assertThat(ResolveurMxDns.verdict(new BasicAttributes()))
				.isEqualTo(Joignabilite.SANS_MX);
	}

	@Test
	@DisplayName("NXDOMAIN est un FAIT : le domaine n'existe pas, donc SANS_MX")
	void nxdomainEstUnFait() {
		assertThat(ResolveurMxDns.verdictDePanne(
				new javax.naming.NameNotFoundException("NXDOMAIN")))
				.isEqualTo(Joignabilite.SANS_MX);
	}

	/**
	 * Un délai dépassé n'est pas une condamnation. Confondre les deux ferait
	 * accuser un compte sain d'être perdu au premier hoquet réseau.
	 */
	@Test
	@DisplayName("un DNS muet est une IGNORANCE : INDETERMINE, pas SANS_MX")
	void dnsMuetEstUneIgnorance() {
		assertThat(ResolveurMxDns.verdictDePanne(
				new javax.naming.CommunicationException("délai dépassé")))
				.isEqualTo(Joignabilite.INDETERMINE);
	}

	@Test
	@DisplayName("un MX présent mais vide ne suffit pas")
	void mxVideNeSuffitPas() {
		assertThat(ResolveurMxDns.verdict(new BasicAttributes("MX", null) {
			@Override
			public javax.naming.directory.Attribute get(String id) {
				return "MX".equals(id) ? new javax.naming.directory.BasicAttribute("MX") : null;
			}
		})).isEqualTo(Joignabilite.SANS_MX);
	}
}
