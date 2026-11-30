package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.amorce.AmorceClinique;
import ai.attenso.amorce.ProprietesAmorce;
import ai.attenso.priorite.MotifDao;
import ai.attenso.priorite.MotifPriorite;
import ai.attenso.securite.GenerateurReference;
import ai.attenso.tenant.ContexteTenant;
import ai.attenso.tenant.Metier;
import ai.attenso.tenant.ServiceTenant;
import ai.attenso.tenant.TenantRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;

/**
 * Un garagiste amorcé voit un garage, pas une clinique.
 *
 * <p>Le métier ne décide pas que des mots : il décide des motifs de priorité
 * proposés, et de ce que la démonstration sème. Un garage amorcé avec le contenu
 * vétérinaire montrerait « Chat stressé en caisse » à un garagiste — ce qui est
 * pire que ne rien montrer, parce que ça se voit à la première capture d'écran.
 *
 * <p>Le carnet de santé n'a pas d'équivalent au garage, et on ne lui en invente
 * pas : un carnet d'entretien serait un produit, pas une démonstration.
 */
class AmorceGarageIntegrationTest extends SocleIntegration {

	private static final String SLUG = "demo-garage";

	@Autowired
	TenantRepository tenants;

	@Autowired
	GenerateurReference jetons;

	@Autowired
	ServiceTenant cliniques;

	@Autowired
	MotifDao motifs;

	@Autowired
	ai.attenso.agenda.AgendaDao agenda;

	@Autowired
	ai.attenso.agenda.ServiceAgenda serviceAgenda;

	@Autowired
	ai.attenso.carnet.CarnetDao carnets;

	private UUID tenantId;

	@BeforeEach
	void amorcerUnGarage() {
		ProprietesAmorce proprietes = new ProprietesAmorce(true, true, SLUG,
				"Garage de démonstration", "accueil@demo-garage.attenso.test",
				"mdp-de-demonstration-de-test", null, null, null, false, "garage");
		new AmorceClinique(proprietes, tenants, applicatif, motsDePasse, jetons, motifs, agenda,
				serviceAgenda, carnets, horloge)
				.run(new DefaultApplicationArguments(new String[0]));
		this.tenantId = cliniques.parSlug(SLUG).id();
	}

	private List<MotifPriorite> sesMotifs() {
		// L'application ne lit JAMAIS tous() : /api/motifs rend actifs().
		// Une garde qui lit tous() vérifie un état par une porte que le
		// produit n'ouvre pas.
		return ContexteTenant.avec(tenantId, () -> motifs.actifs(tenantId));
	}

	@Test
	@DisplayName("le locataire amorcé porte le métier garage")
	void leLocatairePorteLeMetierGarage() {
		String metier = proprietaire.queryForObject(
				"SELECT metier FROM tenant WHERE id = ?", String.class, tenantId);

		assertThat(metier).isEqualTo(Metier.GARAGE.valeurBase());
	}

	@Test
	@DisplayName("les motifs par défaut sont ceux du garage")
	void lesMotifsParDefautSontCeuxDuGarage() {
		List<String> libelles = sesMotifs().stream().map(MotifPriorite::libelle).toList();

		assertThat(libelles).containsAll(MotifDao.defauts(Metier.GARAGE));
	}

	@Test
	@DisplayName("aucun motif de démonstration ne parle de vétérinaire")
	void aucunMotifNeParleDeVeterinaire() {
		List<String> libelles = sesMotifs().stream().map(MotifPriorite::libelle).toList();

		assertThat(libelles).noneMatch(l -> l.toLowerCase(java.util.Locale.ROOT)
				.matches(".*(chat|animal|op[ée]ratoire|vaccin).*"));
	}

	@Test
	@DisplayName("un garage n'a pas de carnet de santé")
	void unGarageNaPasDeCarnet() {
		Long animaux = proprietaire.queryForObject(
				"SELECT count(*) FROM animal WHERE tenant_id = ?", Long.class, tenantId);

		assertThat(animaux).isZero();
	}

	@Test
	@DisplayName("la file de démonstration est semée comme chez le vétérinaire")
	void laFileEstSemeeQuandMeme() {
		Long tickets = proprietaire.queryForObject(
				"SELECT count(*) FROM ticket WHERE tenant_id = ?", Long.class, tenantId);

		assertThat(tickets)
				.as("le garage doit montrer la même richesse que la clinique")
				.isGreaterThan(10L);
	}

	@Test
	@DisplayName("les trois motifs inventés pour la démonstration sont là")
	void lesTroisMotifsInventesSontLa() {
		List<String> libelles = sesMotifs().stream().map(MotifPriorite::libelle).toList();

		// Sans cette garde, « aucun mot vétérinaire » et « les défauts du garage
		// sont là » passent TOUS LES DEUX sur une démonstration qui n'aurait que
		// ses trois défauts — c'est-à-dire sur une démonstration vide de ce qui
		// la rend démonstrative. Mesuré en production le 2026-11-30.
		assertThat(libelles)
				.as("la démonstration doit montrer une priorité GRADUÉE, pas trois défauts")
				.contains("Véhicule non roulant sur le parking",
						"Client sans solution de mobilité",
						"Reprise après diagnostic court");
	}

	@Test
	@DisplayName("le garage a autant de motifs que la clinique")
	void leGarageAAutantDeMotifsQueLaClinique() {
		assertThat(sesMotifs())
				.as("trois défauts de métier plus trois motifs de démonstration")
				.hasSize(6);
	}
}
