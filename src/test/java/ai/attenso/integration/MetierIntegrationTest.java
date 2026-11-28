package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ai.attenso.tenant.Metier;
import ai.attenso.tenant.ServiceTenant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Le métier du locataire : la donnée qui décide des mots de l'interface.
 *
 * <p>La valeur par défaut n'est pas un détail de migration : sans elle, les
 * locataires installés avant cette colonne n'auraient plus de métier, et
 * l'interface ne saurait plus quoi leur dire.
 */
class MetierIntegrationTest extends SocleIntegration {

	@Autowired
	ServiceTenant cliniques;

	@Test
	@DisplayName("un locataire existant est vétérinaire après la migration")
	void unLocataireExistantEstVeterinaire() {
		UUID id = creerClinique("metier-defaut", "Clinique", 2, 180);
		assertThat(cliniques.parId(id).metier()).isEqualTo(Metier.VETERINAIRE);
	}

	@Test
	@DisplayName("la base refuse un métier inconnu")
	void laBaseRefuseUnMetierInconnu() {
		UUID id = creerClinique("metier-refus", "Clinique", 2, 180);
		assertThatThrownBy(() -> proprietaire.update(
				"UPDATE tenant SET metier = 'boulangerie' WHERE id = ?", id))
			.isInstanceOf(DataIntegrityViolationException.class);
	}
}
