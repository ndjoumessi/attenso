package ai.attenso.amorce;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Quels slugs la réinitialisation accepte de vider.
 *
 * <p>Cette commande efface les données d'un locataire. La liste des slugs
 * qu'elle accepte est donc une <em>liste close</em>, jamais un préfixe : un
 * {@code demo-%} ferait passer un vrai locataire nommé {@code demo-dupont} pour
 * une démonstration, et la commande viderait son activité sans rien dire
 * d'anormal.
 *
 * <p>C'est exactement cette tentation qu'on garde ici : le jour où quelqu'un
 * voudra ajouter un troisième métier, écrire {@code slug.startsWith("demo")}
 * sera le raccourci évident. Ce test le refuse.
 */
class SlugsDeDemonstrationTest {

	@Test
	@DisplayName("les démonstrations installées sont acceptées")
	void lesDemonstrationsInstalleesSontAcceptees() {
		assertThat(ReinitialisationDemonstration.estUneDemonstration("demo")).isTrue();
		assertThat(ReinitialisationDemonstration.estUneDemonstration("demo-garage")).isTrue();
		assertThat(ReinitialisationDemonstration.estUneDemonstration("demo-atelier")).isTrue();
	}

	@Test
	@DisplayName("un vrai locataire dont le slug commence par « demo » est refusé")
	void unVraiLocataireQuiCommenceParDemoEstRefuse() {
		assertThat(ReinitialisationDemonstration.estUneDemonstration("demo-dupont"))
				.as("un préfixe n'est pas une appartenance")
				.isFalse();
		assertThat(ReinitialisationDemonstration.estUneDemonstration("demonstration")).isFalse();
		assertThat(ReinitialisationDemonstration.estUneDemonstration("demo2")).isFalse();
	}

	@Test
	@DisplayName("l'absence de slug est refusée")
	void labsenceDeSlugEstRefusee() {
		assertThat(ReinitialisationDemonstration.estUneDemonstration(null)).isFalse();
		assertThat(ReinitialisationDemonstration.estUneDemonstration("")).isFalse();
	}
}
