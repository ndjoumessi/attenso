package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.amorce.TacheRejeuDemonstration;
import ai.attenso.tenant.Metier;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

/**
 * La tâche de nuit qui rejoue les démonstrations.
 *
 * <p><strong>Le défaut qu'elle corrige, mesuré en production le 2026-12-02.</strong>
 * La clinique {@code demo} avait été installée le 24 novembre ; depuis le 25,
 * {@code /api/file} rendait une liste vide et {@code /api/mesure} rendait
 * {@code NON_MESURE}. Huit jours de salle d'attente vide montrés aux prospects.
 * Un redémarrage n'y pouvait rien : le semis sème par rapport à aujourd'hui,
 * mais sort d'emblée si la clinique a déjà des tickets — et ceux du 24
 * novembre bloquaient à jamais.
 *
 * <p>La configuration est celle de Railway, {@code slug=demo} et
 * {@code metier=veterinaire}, PLUS le drapeau du rejeu. Le métier configuré est
 * délibérément différent de celui du garage et de celui du centre de contrôle
 * créés ici : c'est ce décalage qui rend visible un rejeu qui lirait la
 * configuration au lieu de la ligne de la clinique.
 */
@TestPropertySource(properties = {
		"attenso.amorce.active=true",
		"attenso.amorce.demonstration=true",
		"attenso.amorce.slug=demo",
		"attenso.amorce.metier=veterinaire",
		"attenso.amorce.nom=Clinique de démonstration",
		"attenso.amorce.email=accueil@demo.attenso.test",
		"attenso.amorce.mot-de-passe=mdp-de-demonstration-de-test",
		"attenso.amorce.rejeu-quotidien=true",
		"spring.datasource.hikari.maximum-pool-size=2",
		"spring.datasource.hikari.minimum-idle=1",
})
class RejeuQuotidienIntegrationTest extends ReinitialisationBase {

	@Autowired
	ApplicationContext conteneur;

	@Autowired
	TacheRejeuDemonstration tache;

	/** Les mots que le semis emprunte au métier : un par métier, aucun partagé. */
	private static final String MOTIF_APPELE_VETERINAIRE = "Chat stressé en caisse";

	private static final String MOTIF_APPELE_GARAGE = "Client sans solution de mobilité";

	private static final String MOTIF_APPELE_CONTROLE = "Validité du contrôle expirée aujourd'hui";

	private UUID creerDemonstration(String slug, Metier metier) {
		UUID id = creerClinique(slug, "Démonstration " + slug, 2, 180);
		proprietaire.update("UPDATE tenant SET metier = ? WHERE id = ?", metier.valeurBase(), id);
		return id;
	}

	/**
	 * Les motifs des tickets APPELÉS de la file du jour.
	 *
	 * <p>Une liste et non une valeur unique, bornée au jour : la veille porte
	 * elle aussi des tickets, et un {@code queryForObject} qui lèverait sur deux
	 * lignes donnerait un échec parlant de SQL là où la propriété est du
	 * vocabulaire.
	 */
	private List<String> motifsAppelesDuJour(UUID tenantId) {
		return proprietaire.queryForList("SELECT motif_priorite FROM ticket "
				+ "WHERE tenant_id = ? AND statut = 'APPELE' AND jour = current_date",
				String.class, tenantId);
	}

	private List<String> motifsDesRendezVous(UUID tenantId) {
		return proprietaire.queryForList(
				"SELECT motif FROM rendez_vous WHERE tenant_id = ? ORDER BY jour, heure",
				String.class, tenantId);
	}

	private long ticketsDuJour(UUID tenantId) {
		Long total = proprietaire.queryForObject("SELECT count(*) FROM ticket "
				+ "WHERE tenant_id = ? AND jour = current_date", Long.class, tenantId);
		return total == null ? 0 : total;
	}

	private UUID unTicketDe(UUID tenantId) {
		return proprietaire.queryForObject(
				"SELECT id FROM ticket WHERE tenant_id = ? ORDER BY numero_jour LIMIT 1",
				UUID.class, tenantId);
	}

	@Test
	@DisplayName("la tâche rejoue CHAQUE démonstration, et pas seulement celle que la configuration désigne")
	void rejoueChaqueDemonstration() {
		assertThat(conteneur.getBeanNamesForType(TacheRejeuDemonstration.class))
				.as("la tâche est bien là quand son drapeau est vrai").hasSize(1);
		UUID demo = creerDemonstration("demo", Metier.VETERINAIRE);
		ReinitialisationBase.Marqueur marqueurDemo = chargerUneClinique(demo);
		// Celle-ci n'est PAS `attenso.amorce.slug` : la configuration n'en désigne
		// qu'une, et c'est celle de la dernière installation.
		UUID garage = creerDemonstration("demo-garage", Metier.GARAGE);
		ReinitialisationBase.Marqueur marqueurGarage = chargerUneClinique(garage);

		tache.rejouerLesDemonstrations();

		assertThat(existe("ticket", marqueurDemo.ticket()))
				.as("le vieux ticket de la démonstration configurée").isFalse();
		assertThat(existe("ticket", marqueurGarage.ticket()))
				.as("le vieux ticket de la démonstration que la configuration ne nomme pas")
				.isFalse();
		// Le défaut de production, dans sa forme exacte : une file du JOUR.
		assertThat(ticketsDuJour(demo)).as("la file du jour de demo").isPositive();
		assertThat(ticketsDuJour(garage)).as("la file du jour de demo-garage").isPositive();
		// Les COMPTES survivent : un rejeu qui les effacerait rendrait la
		// démonstration inconnectable, et le gérant l'apprendrait en essayant.
		assertThat(existe("utilisateur", marqueurDemo.utilisateur()))
				.as("le compte du gérant de la démonstration").isTrue();
		assertThat(existe("utilisateur", marqueurGarage.utilisateur()))
				.as("le compte du gérant du garage").isTrue();
	}

	@Test
	@DisplayName("le métier vient de la ligne de la clinique, pas de la configuration")
	void leMetierVientDeLaLigne() {
		UUID garage = creerDemonstration("demo-garage", Metier.GARAGE);
		chargerUneClinique(garage);

		tache.rejouerLesDemonstrations();

		// La configuration dit « veterinaire ». Si le rejeu la lisait, ce motif
		// serait « Chat stressé en caisse » — le défaut déjà corrigé sur les
		// vitrines, cette fois dans la file de démonstration d'un garage.
		assertThat(motifsAppelesDuJour(garage)).containsExactly(MOTIF_APPELE_GARAGE);
		assertThat(motifsDesRendezVous(garage)).containsExactlyInAnyOrder(
				"Révision des 30 000 km", "Changement des plaquettes avant",
				"Contrôle avant départ en vacances");
		// Et aucun carnet de santé : c'est une notion vétérinaire. Le marqueur en
		// avait posé un, donc zéro prouve l'effacement ET l'absence de semis.
		assertThat(compter("animal", garage)).as("animaux du garage").isZero();
		assertThat(compter("vaccination", garage)).as("vaccinations du garage").isZero();
	}

	@Test
	@DisplayName("chaque métier reçoit SES mots : le contrôle technique n'hérite pas du vétérinaire")
	void chaqueMetierRecoitSesMots() {
		UUID demo = creerDemonstration("demo", Metier.VETERINAIRE);
		UUID garage = creerDemonstration("demo-garage", Metier.GARAGE);
		UUID atelier = creerDemonstration("demo-atelier", Metier.CONTROLE_TECHNIQUE);

		var collecteur = ecouterLeJournal();
		try {
			tache.rejouerLesDemonstrations();
			assertThat(messages(collecteur)).as("les trois démonstrations installées")
					.anyMatch(m -> m.contains("3 démonstration(s) rejouée(s) sur 3"));
		}
		finally {
			cesserDEcouter(collecteur);
		}

		assertThat(motifsAppelesDuJour(demo)).containsExactly(MOTIF_APPELE_VETERINAIRE);
		assertThat(motifsAppelesDuJour(garage)).containsExactly(MOTIF_APPELE_GARAGE);
		// Le premier jet de `mots(metier)` était un ternaire « garage, sinon
		// vétérinaire » : le centre de contrôle aurait reçu « Chat stressé en
		// caisse » et « Rappel de vaccin annuel ».
		assertThat(motifsAppelesDuJour(atelier)).containsExactly(MOTIF_APPELE_CONTROLE);
		assertThat(motifsDesRendezVous(atelier)).containsExactlyInAnyOrder(
				"Contrôle périodique", "Contre-visite après réparation",
				"Contrôle volontaire avant achat");
		// Les carnets, eux, sont vétérinaires et le restent : deux animaux semés
		// chez le vétérinaire, aucun ailleurs.
		assertThat(compter("animal", demo)).as("animaux du vétérinaire").isPositive();
		assertThat(compter("animal", atelier)).as("animaux du centre de contrôle").isZero();
	}

	@Test
	@DisplayName("un slug réservé qu'aucune clinique ne porte est sauté, et le compte du journal le dit")
	void unSlugAbsentEstSaute() {
		creerDemonstration("demo", Metier.VETERINAIRE);
		creerDemonstration("demo-garage", Metier.GARAGE);
		// `demo-atelier` est réservé mais n'est pas installé : c'est l'état réel
		// de la production, où deux démonstrations existent sur trois slugs.

		var collecteur = ecouterLeJournal();
		try {
			tache.rejouerLesDemonstrations();
			assertThat(messages(collecteur)).as("le compte doit être celui des "
					+ "démonstrations INSTALLÉES : sans quoi « la démo est vide ce "
					+ "matin » ne se distingue pas de « la tâche n'a pas tourné »")
					.anyMatch(m -> m.contains("2 démonstration(s) rejouée(s) sur 3"));
			assertThat(messages(collecteur)).as("et le slug sauté est nommé")
					.anyMatch(m -> m.contains("demo-atelier") && m.contains("n'existe pas"));
		}
		finally {
			cesserDEcouter(collecteur);
		}
	}

	@Test
	@DisplayName("deux nuits de suite : une file fraîche à chaque fois, et jamais doublée")
	void deuxNuitsDeSuite() {
		UUID demo = creerDemonstration("demo", Metier.VETERINAIRE);
		chargerUneClinique(demo);

		tache.rejouerLesDemonstrations();
		long apresLaPremiere = compter("ticket", demo);
		assertThat(apresLaPremiere).isPositive();
		UUID ticketDeLaPremiereNuit = unTicketDe(demo);

		tache.rejouerLesDemonstrations();

		// Le même compte : la garde par tickets du semis protège du doublement.
		assertThat(compter("ticket", demo)).as("aucun doublement").isEqualTo(apresLaPremiere);
		// Et pourtant ce ne sont PAS les mêmes tickets. C'est tout l'objet du
		// rejeu : effacer AVANT de semer, sinon la garde par tickets ferait
		// sortir le semis et la démonstration vieillirait sur place — le défaut
		// des huit jours de salle vide.
		assertThat(existe("ticket", ticketDeLaPremiereNuit))
				.as("le ticket de la nuit d'avant a été remplacé").isFalse();
		assertThat(ticketsDuJour(demo)).isPositive();
	}
}
