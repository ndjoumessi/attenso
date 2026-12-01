package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.courriel.CourrielBrevo;
import ai.attenso.courriel.CourrielSmtp;
import ai.attenso.courriel.ServiceCourriel;
import ai.attenso.courriel.VeilleCleBrevo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

/**
 * Le transport HTTP activé, et le SMTP réellement absent.
 *
 * <p>Ce test existe pour la raison qui a fait écrire
 * {@link CablageSmsOctopushIntegrationTest} : un adaptateur qui ne démarre pas
 * reste invisible pour ses propres tests unitaires, puisqu'ils construisent
 * leur client à la main. Ici, deux choses ne peuvent se vérifier qu'en
 * contexte réel — que le bean {@code clientBrevo} existe bien quand le
 * transport vaut « brevo », et que les deux implémentations ne coexistent pas.
 *
 * <p>Deux beans vivants seraient une panne silencieuse d'un genre particulier :
 * l'injection échouerait au démarrage, ou pire, choisirait pour nous celui qui
 * n'envoie rien.
 */
@TestPropertySource(properties = {
		"attenso.courriel.transport=brevo",
		"attenso.courriel.expediteur=accueil@attenso.test",
		"attenso.brevo.cle=cle-de-test",
		// 31 février : la sonde ne part jamais pendant un test, où
		// elle appellerait le vrai Brevo.
		"attenso.brevo.cron-veille=0 0 5 31 2 *",
})
class CablageCourrielBrevoIntegrationTest extends SocleIntegration {

	@Autowired
	ServiceCourriel courriel;

	@Autowired
	ApplicationContext contexte;

	@Test
	@DisplayName("l'application démarre avec le transport Brevo et sans le transport SMTP")
	void lApplicationDemarreAvecLApiBrevo() {
		assertThat(courriel).isInstanceOf(CourrielBrevo.class);
		assertThat(contexte.getBeansOfType(CourrielSmtp.class))
				.as("les deux transports ne doivent jamais coexister")
				.isEmpty();
		assertThat(contexte.getBeansOfType(ServiceCourriel.class)).hasSize(1);
	}

	@Test
	@DisplayName("la veille de la clé est câblée avec le transport Brevo")
	void laVeilleEstCablee() {
		assertThat(contexte.getBeansOfType(VeilleCleBrevo.class))
				.as("sans elle, la clé meurt après 90 jours sans envoi")
				.hasSize(1);
	}

	@Test
	@DisplayName("le transport Brevo s'annonce actif : clé et expéditeur sont lus")
	void leTransportEstActif() {
		assertThat(courriel.actif())
				.as("expéditeur et clé sont posés par ce test : actif() doit être vrai "
						+ "bien que SMTP_HOTE soit vide")
				.isTrue();
	}
}
