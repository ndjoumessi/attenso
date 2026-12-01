package ai.attenso.courriel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * L'identité d'expéditeur du transport SMTP.
 *
 * <p>Pourquoi cette garde existe : le nom d'expéditeur a été ajouté pour le
 * transport HTTP, et SMTP serait resté sur l'adresse nue. Les deux transports
 * auraient alors présenté une identité DIFFÉRENTE selon le chemin pris —
 * exactement la divergence que ce produit a déjà payée ailleurs, la même action
 * ayant deux apparences.
 */
class CourrielSmtpTest {

	private static final ProprietesCourriel REGLAGES =
			new ProprietesCourriel("accueil@attenso.test", "Attenso", "smtp.test");

	@Test
	@DisplayName("le « De : » porte « Nom <adresse> », comme le transport HTTP")
	void leDePorteLeNom() {
		JavaMailSender poste = mock(JavaMailSender.class);
		boolean parti = new CourrielSmtp(poste, REGLAGES)
				.envoyer("clinique@exemple.test", "Sujet", "Corps");

		assertThat(parti).isTrue();
		ArgumentCaptor<SimpleMailMessage> envoye =
				ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(poste).send(envoye.capture());
		assertThat(envoye.getValue().getFrom()).isEqualTo("Attenso <accueil@attenso.test>");
	}

	@Test
	@DisplayName("sans nom, le « De : » reste l'adresse nue et non « <adresse> »")
	void sansNomAdresseNue() {
		JavaMailSender poste = mock(JavaMailSender.class);
		new CourrielSmtp(poste, new ProprietesCourriel("accueil@attenso.test", "", "smtp.test"))
				.envoyer("clinique@exemple.test", "Sujet", "Corps");

		ArgumentCaptor<SimpleMailMessage> envoye =
				ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(poste).send(envoye.capture());
		assertThat(envoye.getValue().getFrom()).isEqualTo("accueil@attenso.test");
	}

	@Test
	@DisplayName("éteint, il n'appelle pas la poste du tout")
	void eteintNAppellePas() {
		JavaMailSender poste = mock(JavaMailSender.class);
		boolean parti = new CourrielSmtp(poste,
				new ProprietesCourriel("accueil@attenso.test", "Attenso", ""))
				.envoyer("clinique@exemple.test", "Sujet", "Corps");

		assertThat(parti).isFalse();
		org.mockito.Mockito.verify(poste, org.mockito.Mockito.never())
				.send(any(SimpleMailMessage.class));
	}
}
