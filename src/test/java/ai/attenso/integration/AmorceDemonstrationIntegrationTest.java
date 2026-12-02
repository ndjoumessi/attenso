package ai.attenso.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ai.attenso.agenda.AgendaDao;
import ai.attenso.agenda.Creneau;
import ai.attenso.agenda.ServiceAgenda;
import ai.attenso.amorce.AmorceClinique;
import ai.attenso.amorce.ProprietesAmorce;
import ai.attenso.carnet.CarnetDao;
import ai.attenso.mesure.MesureDao;
import ai.attenso.priorite.MotifDao;
import ai.attenso.securite.GenerateurReference;
import ai.attenso.tenant.ContexteTenant;
import ai.attenso.tenant.Metier;
import ai.attenso.tenant.Tenant;
import ai.attenso.tenant.TenantRepository;
import java.sql.Date;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;

/**
 * Sans données, huit vues sur neuf sont vides le jour de la démonstration. Mais
 * des données invraisemblables sont pires que pas de données : un vétérinaire
 * reconnaît tout de suite une file qui n'a pas de sens. Ces tests tiennent les
 * deux bouts.
 *
 * <p>Construit à la main comme {@link AmorceMotifsDemoIntegrationTest}, avec le
 * même contexte Spring, plutôt que par une propriété d'activation qui en
 * démarrerait un de plus.
 */
class AmorceDemonstrationIntegrationTest extends SocleIntegration {

	private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

	// Mars 2027, loin de la date réelle : un LocalDate.now() nu ne coïncide jamais
	// avec ces instants, donc le rougit tous les jours.

	/** Mercredi 10 mars 2027, 11 h à Paris. */
	private static final Instant MI_JOURNEE = Instant.parse("2027-03-10T10:00:00Z");

	/** Mercredi 10 mars 2027, 8 h 30 à Paris : avant l'ouverture. */
	private static final Instant AVANT_OUVERTURE = Instant.parse("2027-03-10T07:30:00Z");

	/** Mercredi 10 mars 2027, 13 h à Paris : la pause de midi. */
	private static final Instant PAUSE_DE_MIDI = Instant.parse("2027-03-10T12:00:00Z");

	/**
	 * 23 h 30 UTC : il est déjà 0 h 30 à Paris, le mercredi 10. Un calcul de date
	 * en UTC croit encore au mardi 9, et « hier » glisse d'un jour.
	 */
	private static final Instant APRES_MINUIT_A_PARIS = Instant.parse("2027-03-09T23:30:00Z");

	/** Samedi 13 mars 2027 : le lendemain est un dimanche, clinique fermée. */
	private static final Instant SAMEDI = Instant.parse("2027-03-13T10:00:00Z");

	/** Lundi 15 mars 2027 : la veille est un dimanche, le dernier jour ouvré un vendredi. */
	private static final Instant LUNDI = Instant.parse("2027-03-15T10:00:00Z");

	@Autowired
	TenantRepository tenants;

	@Autowired
	GenerateurReference jetons;

	@Autowired
	MotifDao motifs;

	@Autowired
	AgendaDao agenda;

	@Autowired
	CarnetDao carnets;

	@Autowired
	MesureDao mesure;

	@Autowired
	ServiceAgenda serviceAgenda;

	private AmorceClinique amorce(Instant instant, boolean demonstration) {
		return amorce(instant, true, demonstration);
	}

	private AmorceClinique amorce(Instant instant, boolean active, boolean demonstration) {
		ProprietesAmorce proprietes = new ProprietesAmorce(active, demonstration, "demo",
				"Clinique de démonstration", "accueil@demo.attenso.test",
				"mdp-de-demonstration-de-test", null, null, null, false, null);
		return new AmorceClinique(proprietes, tenants, applicatif, motsDePasse, jetons, motifs,
				agenda, serviceAgenda, carnets, Clock.fixed(instant, PARIS));
	}

	private void installer(Instant instant) {
		amorce(instant, true).run(new DefaultApplicationArguments(new String[0]));
	}

	private UUID clinique() {
		return proprietaire.queryForObject("SELECT id FROM tenant WHERE slug = 'demo'",
				UUID.class);
	}

	private long compter(String table) {
		Long total = proprietaire.queryForObject("SELECT count(*) FROM " + table, Long.class);
		return total == null ? 0 : total;
	}

	@Test
	@DisplayName("sème une file, des rendez-vous et des départs d'hier")
	void semeUnJeuDeDemonstration() {
		installer(MI_JOURNEE);

		// Sans données, huit vues sur neuf sont vides le jour de la démonstration.
		assertThat(compter("ticket")).isGreaterThanOrEqualTo(4);
		assertThat(compter("rendez_vous")).isGreaterThanOrEqualTo(2);
		assertThat(compter("animal")).isGreaterThanOrEqualTo(1);
		assertThat(compter("vaccination")).isGreaterThanOrEqualTo(2);
	}

	@Test
	@DisplayName("la file en cours est dans un état que le produit peut atteindre")
	void fileCoherenteAvecLeSeuilDePrevenance() {
		installer(MI_JOURNEE);

		int seuil = proprietaire.queryForObject(
				"SELECT seuil_prevenir FROM tenant WHERE slug = 'demo'", Integer.class);
		List<String> statuts = proprietaire.queryForList("""
				SELECT statut FROM ticket
				WHERE jour = ? AND statut IN ('EN_ATTENTE','PREVENU','APPELE','ABSENT')
				ORDER BY priorite DESC, ordre ASC
				""", String.class, Date.valueOf(LocalDate.of(2027, 3, 10)));

		// Les trois états que montrent les vues sont présents...
		assertThat(statuts).contains("EN_ATTENTE", "PREVENU", "APPELE");
		// ... et placés comme la machine à états les place : sous le seuil, on est
		// appelé ou prévenu ; au-delà, on attend. Un EN_ATTENTE en tête de file est
		// un état que ServiceFile.reevaluer ne laisserait jamais subsister.
		assertThat(statuts.subList(0, seuil)).doesNotContain("EN_ATTENTE");
		assertThat(statuts.subList(seuil, statuts.size())).containsOnly("EN_ATTENTE");
		assertThat(statuts.get(0)).isEqualTo("APPELE");
	}

	@Test
	@DisplayName("la chronologie d'un ticket se tient : arrivée, appel, consultation de 10 à 30 min")
	void chronologieVraisemblable() {
		installer(MI_JOURNEE);

		List<Map<String, Object>> tickets = proprietaire.queryForList("""
				SELECT statut, cree_le, appele_le, grace_expire_le, consultation_le, clos_le,
				       extract(epoch FROM (clos_le - consultation_le)) / 60 AS minutes
				FROM ticket
				""");

		assertThat(tickets).isNotEmpty();
		for (Map<String, Object> t : tickets) {
			Instant cree = instant(t, "cree_le");
			assertThat(cree).isBeforeOrEqualTo(MI_JOURNEE);
			if (t.get("appele_le") != null) {
				assertThat(instant(t, "appele_le")).isAfterOrEqualTo(cree);
			}
			// La grâce ne court que pour un ticket appelé et pas encore présent :
			// Ticket.present() la remet à null, et un état que le produit n'atteint
			// jamais se voit comme un défaut.
			if ("APPELE".equals(t.get("statut"))) {
				assertThat(instant(t, "grace_expire_le")).isAfter(instant(t, "appele_le"));
			}
			else {
				assertThat(t.get("grace_expire_le")).as("grace_expire_le d'un ticket %s",
						t.get("statut")).isNull();
			}
			if (t.get("consultation_le") != null) {
				// Dans le produit, on n'entre en consultation qu'après avoir été appelé :
				// sans appele_le, le tableau de bord ne verrait aucun retard.
				assertThat(t.get("appele_le")).as("appele_le d'un ticket en consultation")
						.isNotNull();
				assertThat(instant(t, "appele_le")).isBeforeOrEqualTo(instant(t, "consultation_le"));
				// Trois minutes au plus entre l'appel et l'entrée en consultation :
				// c'est la VRAISEMBLANCE, et non plus la grâce. Depuis que les
				// démonstrations portent 1800 s, la grâce ne borne plus rien ici —
				// mais un client qui met un quart d'heure à entrer après son appel
				// ne ressemble à aucun comptoir.
				assertThat(java.time.Duration.between(instant(t, "appele_le"),
						instant(t, "consultation_le"))).isLessThanOrEqualTo(
								java.time.Duration.ofSeconds(180));
			}
			if ("TERMINE".equals(t.get("statut"))) {
				assertThat(((Number) t.get("minutes")).doubleValue()).isBetween(10.0, 30.0);
			}
		}
	}

	@Test
	@DisplayName("la grâce des tickets appelés est celle de la clinique")
	void graceDeLaClinique() {
		installer(MI_JOURNEE);

		Long ecarts = proprietaire.queryForObject("""
				SELECT count(*) FROM ticket t JOIN tenant c ON c.id = t.tenant_id
				WHERE t.grace_expire_le IS NOT NULL
				  AND t.grace_expire_le <> t.appele_le + make_interval(secs => c.delai_grace_secondes)
				""", Long.class);

		assertThat(ecarts).isZero();
		assertThat(compter("ticket")).isPositive();
	}

	@Test
	@DisplayName("les carnets sont ceux d'un vétérinaire : sigle complet, rage triennale dite")
	void carnetsVraisemblables() {
		installer(MI_JOURNEE);

		assertThat(proprietaire.queryForList("SELECT vaccin FROM vaccination", String.class))
				.anyMatch(v -> v.startsWith("CHPPi") && v.contains("parainfluenza"));
		assertThat(proprietaire.queryForObject(
				"SELECT note FROM vaccination WHERE vaccin = 'Rage'", String.class))
				.contains("triennal");
	}

	@Test
	@DisplayName("la file de 11 h est celle de 11 h, à la minute : l'horloge injectée, pas celle du système")
	void lHorlogeInjecteeFixeLaFile() {
		installer(MI_JOURNEE);

		Instant dernier = proprietaire.queryForObject(
				"SELECT max(cree_le) FROM ticket WHERE jour = ?", java.sql.Timestamp.class,
				Date.valueOf(LocalDate.of(2027, 3, 10))).toInstant();

		// Le dernier arrivé a six minutes d'attente à 11 h : 10 h 54. Une heure exacte,
		// parce qu'une borne large ne rougirait que selon l'heure où tournent les tests.
		assertThat(dernier.atZone(PARIS).toLocalTime()).isEqualTo(java.time.LocalTime.of(10, 54));
	}

	@Test
	@DisplayName("la priorité est respectée : personne n'est appelé devant un ticket plus prioritaire qui attend")
	void aucuneInversionDePriorite() {
		installer(MI_JOURNEE);

		Long inversions = proprietaire.queryForObject("""
				SELECT count(*) FROM ticket t JOIN ticket u
				  ON u.tenant_id = t.tenant_id AND u.jour = t.jour
				WHERE t.appele_le IS NOT NULL
				  AND u.priorite > t.priorite
				  AND u.cree_le <= t.appele_le
				  AND u.statut <> 'PARTI'
				  AND (u.appele_le IS NULL OR u.appele_le > t.appele_le)
				""", Long.class);

		assertThat(inversions).isZero();
		// La garde a de quoi mordre : la file compte bien des niveaux différents.
		assertThat(proprietaire.queryForObject(
				"SELECT count(DISTINCT priorite) FROM ticket", Long.class)).isGreaterThan(2);
	}

	@Test
	@DisplayName("la mesure du jour va dans le sens de celle de la veille : 6 comptoir pour 3 accueil")
	void origineDuJourCoherenteAvecLaVeille() {
		installer(MI_JOURNEE);

		UUID tenantId = clinique();
		var duJour = ContexteTenant.avec(tenantId,
				() -> mesure.duJour(tenantId, LocalDate.of(2027, 3, 10)));
		assertThat(duJour.ticketsComptoir()).isEqualTo(6);
		assertThat(duJour.ticketsAccueil()).isEqualTo(3);
		// Si l'accueil saisit ses neuf arrivants, le taux (67 %) est valide : un taux
		// en zone grise aujourd'hui démentirait les 62 % valides d'hier.
		var avecArrivants = new ai.attenso.mesure.MesureJour(duJour.jour(), 9,
				duJour.ticketsComptoir(), duJour.ticketsAccueil(), duJour.departs());
		assertThat(avecArrivants.zone()).isEqualTo("VALIDE");
	}

	@Test
	@DisplayName("un rappel de vaccin tombe dans la fenêtre : le carnet montre ce à quoi il sert")
	void unRappelDeVaccinEstProche() {
		installer(MI_JOURNEE);

		Long proches = proprietaire.queryForObject("""
				SELECT count(*) FROM vaccination
				WHERE rappel_le >= ? AND rappel_le <= ? AND rappel_envoye_le IS NULL
				""", Long.class, Date.valueOf(LocalDate.of(2027, 3, 10)),
				Date.valueOf(LocalDate.of(2027, 3, 10)
						.plusDays(ai.attenso.carnet.ServiceCarnet.JOURS_AVANT_RAPPEL)));

		assertThat(proches).isPositive();
	}

	@Test
	@DisplayName("personne ne renonce devant une salle vide : une consultation couvre chaque départ")
	void chaqueDepartAUneConsultationEnCours() {
		installer(MI_JOURNEE);

		Long sansConsultation = proprietaire.queryForObject("""
				SELECT count(*) FROM ticket p
				WHERE p.statut = 'PARTI' AND NOT EXISTS (
				  SELECT 1 FROM ticket c
				  WHERE c.consultation_le IS NOT NULL
				    AND c.consultation_le <= p.clos_le
				    AND (c.clos_le IS NULL OR c.clos_le >= p.clos_le))
				""", Long.class);

		assertThat(proprietaire.queryForObject(
				"SELECT count(*) FROM ticket WHERE statut = 'PARTI'", Long.class)).isEqualTo(2);
		assertThat(sansConsultation).isZero();
	}

	@Test
	@DisplayName("aucun numéro de téléphone nulle part, quel que soit le statut : aucun SMS ne peut partir")
	void aucunNumeroPourAucunSms() {
		installer(MI_JOURNEE);

		assertThat(proprietaire.queryForObject("""
				SELECT count(*) FROM ticket
				WHERE telephone_e164 IS NOT NULL
				""", Long.class)).isZero();
		assertThat(proprietaire.queryForObject(
				"SELECT count(*) FROM rendez_vous WHERE telephone_e164 IS NOT NULL",
				Long.class)).isZero();
		assertThat(proprietaire.queryForObject(
				"SELECT count(*) FROM animal WHERE telephone_e164 IS NOT NULL",
				Long.class)).isZero();
	}

	@Test
	@DisplayName("avant l'ouverture comme pendant la pause, la file reste dans les horaires")
	void laFileRespecteLesHoraires() {
		for (Instant moment : List.of(AVANT_OUVERTURE, PAUSE_DE_MIDI, MI_JOURNEE)) {
			proprietaire.execute("TRUNCATE ticket, utilisateur, tenant CASCADE");
			installer(moment);

			List<Map<String, Object>> tickets = proprietaire.queryForList("""
					SELECT cree_le, appele_le, consultation_le, clos_le FROM ticket WHERE jour = ?
					""", Date.valueOf(LocalDate.of(2027, 3, 10)));
			assertThat(tickets).as("file installée à %s", moment).isNotEmpty();
			for (Map<String, Object> t : tickets) {
				for (String colonne : List.of("cree_le", "appele_le", "consultation_le",
						"clos_le")) {
					if (t.get(colonne) == null) {
						continue;
					}
					java.time.LocalTime heure = instant(t, colonne).atZone(PARIS).toLocalTime();
					assertThat(heure).as("%s installée à %s", colonne, moment)
							.isBetween(java.time.LocalTime.of(9, 0), java.time.LocalTime.of(12, 0));
				}
			}
		}
	}

	@Test
	@DisplayName("un lundi, la veille est le vendredi : jamais un dimanche")
	void laVeilleEstUnJourOuvre() {
		installer(LUNDI);

		LocalDate vendredi = LocalDate.of(2027, 3, 12);
		UUID tenantId = clinique();
		assertThat(ContexteTenant.avec(tenantId, () -> mesure.duJour(tenantId, vendredi))
				.departs()).isEqualTo(2);
		assertThat(compterTicketsLe(LocalDate.of(2027, 3, 14))).isZero();
	}

	private static Instant instant(Map<String, Object> ligne, String colonne) {
		return ((java.sql.Timestamp) ligne.get(colonne)).toInstant();
	}

	@Test
	@DisplayName("le passage prioritaire porte un motif que la clinique connaît")
	void motifDuTicketPrioritaire() {
		installer(MI_JOURNEE);

		List<String> motifsPosesSurLesTickets = proprietaire.queryForList(
				"SELECT DISTINCT motif_priorite FROM ticket WHERE motif_priorite IS NOT NULL",
				String.class);

		assertThat(motifsPosesSurLesTickets).isNotEmpty();
		List<String> motifsDeLaClinique = proprietaire.queryForList(
				"SELECT libelle FROM motif_priorite WHERE tenant_id = ?", String.class,
				clinique());
		assertThat(motifsDeLaClinique).containsAll(motifsPosesSurLesTickets);
	}

	@Test
	@DisplayName("la priorité est graduée dans la file : 7 devant 5 devant la file normale")
	void prioriteGraduee() {
		installer(MI_JOURNEE);

		List<Short> rangs = proprietaire.queryForList("""
				SELECT priorite FROM ticket
				WHERE jour = ? AND statut IN ('EN_ATTENTE','PREVENU','APPELE','ABSENT')
				ORDER BY priorite DESC, ordre ASC
				""", Short.class, Date.valueOf(LocalDate.of(2027, 3, 10)));

		assertThat(rangs).startsWith((short) 7, (short) 5).contains((short) 0);
	}

	@Test
	@DisplayName("les départs d'hier se comptent depuis l'horloge de Paris, pas depuis UTC")
	void departsDHierSuiventLHorlogeDeLaClinique() {
		installer(APRES_MINUIT_A_PARIS);

		UUID tenantId = clinique();
		// À 0 h 30 à Paris, « hier » est la veille du jour de Paris — et non celle du
		// jour UTC, qui est encore un jour plus tôt.
		LocalDate hier = LocalDate.of(2027, 3, 9);
		assertThat(ContexteTenant.avec(tenantId, () -> mesure.duJour(tenantId, hier)).departs())
				.isEqualTo(2);
		assertThat(compterTicketsLe(LocalDate.of(2027, 3, 10))).isPositive();
		assertThat(compterTicketsLe(LocalDate.of(2027, 3, 8))).isZero();
		// La mesure a aussi son dénominateur, et le taux tombe franchement du côté
		// valide (8 tickets de comptoir pour 13 arrivants), pas en zone grise.
		var mesureDeHier = ContexteTenant.avec(tenantId, () -> mesure.duJour(tenantId, hier));
		assertThat(mesureDeHier.ticketsComptoir()).isEqualTo(8);
		assertThat(mesureDeHier.ticketsAccueil()).isEqualTo(2);
		assertThat(mesureDeHier.zone()).isEqualTo("VALIDE");
	}

	private long compterTicketsLe(LocalDate jour) {
		Long total = proprietaire.queryForObject("SELECT count(*) FROM ticket WHERE jour = ?",
				Long.class, Date.valueOf(jour));
		return total == null ? 0 : total;
	}

	@Test
	@DisplayName("les rendez-vous sont à venir, jamais un dimanche, et occupent leur créneau")
	void rendezVousAVenirUnJourOuvre() {
		installer(SAMEDI);

		List<Map<String, Object>> rendezVous = proprietaire.queryForList("""
				SELECT r.jour, c.prises FROM rendez_vous r JOIN creneau c ON c.id = r.creneau_id
				""");
		assertThat(rendezVous).hasSizeGreaterThanOrEqualTo(2);
		for (Map<String, Object> rdv : rendezVous) {
			LocalDate jour = ((Date) rdv.get("jour")).toLocalDate();
			assertThat(jour).isAfter(LocalDate.of(2027, 3, 13));
			assertThat(jour.getDayOfWeek()).isNotEqualTo(DayOfWeek.SUNDAY);
			assertThat(((Number) rdv.get("prises")).intValue()).isGreaterThanOrEqualTo(1);
		}
	}

	@Test
	@DisplayName("sans demande de démonstration, la clinique est créée mais reste vide")
	void sansDemandeRienNEstSeme() {
		amorce(MI_JOURNEE, false, false).run(new DefaultApplicationArguments(new String[0]));

		assertThat(compter("tenant")).isEqualTo(1);
		assertThat(compter("ticket")).isZero();
		assertThat(compter("rendez_vous")).isZero();
		assertThat(compter("animal")).isZero();
		assertThat(compter("motif_priorite")).isEqualTo(MotifDao.defauts(Metier.VETERINAIRE).size());
	}

	@Test
	@DisplayName("une vraie clinique, installée avec « active » seul, ne reçoit que les deux motifs du produit")
	void uneVraieCliniqueNeRecoitPasLaDemonstration() {
		// La configuration qu'aura une clinique réelle : l'amorce est active, la
		// démonstration n'est pas demandée.
		amorce(MI_JOURNEE, true, false).run(new DefaultApplicationArguments(new String[0]));

		assertThat(compter("tenant")).isEqualTo(1);
		assertThat(compter("ticket")).isZero();
		assertThat(compter("rendez_vous")).isZero();
		assertThat(compter("animal")).isZero();
		assertThat(compter("vaccination")).isZero();
		assertThat(compter("mesure_jour")).isZero();
		assertThat(compter("motif_priorite")).isEqualTo(MotifDao.defauts(Metier.VETERINAIRE).size());
	}

	@Test
	@DisplayName("ne sème pas deux fois : la garde par tickets, seule défense à une autre date")
	void semisDirectDeuxFoisNeDoublePas() {
		AmorceClinique amorce = amorce(MI_JOURNEE, true);
		amorce.run(new DefaultApplicationArguments(new String[0]));
		long tickets = compter("ticket");
		long rendezVous = compter("rendez_vous");
		long animaux = compter("animal");
		assertThat(tickets).isPositive();

		// Appel DIRECT, qui court-circuite le garde-fou du slug de run(), sous une
		// horloge décalée d'une semaine : aucun jour, aucun numéro de ticket ni
		// créneau ne se recoupe, donc aucune contrainte d'unicité ne peut venir
		// au secours de la garde. Si elle manque, les compteurs doublent.
		UUID tenantId = clinique();
		amorce(MI_JOURNEE.plus(java.time.Duration.ofDays(7)), true)
				.semerLaDemonstration(tenantId, Metier.VETERINAIRE);
		assertThat(compter("ticket")).isEqualTo(tickets);
		assertThat(compter("rendez_vous")).isEqualTo(rendezVous);
		assertThat(compter("animal")).isEqualTo(animaux);

		// Et à la même date : la base refuserait, mais le semis ne doit même pas essayer.
		assertThatCode(() -> amorce.semerLaDemonstration(tenantId, Metier.VETERINAIRE))
				.doesNotThrowAnyException();
		assertThat(compter("ticket")).isEqualTo(tickets);
	}

	@Test
	@DisplayName("relancer run ne touche à rien : le garde-fou du slug, pas la garde par tickets")
	void relancerRunNeTouchePasALaFile() {
		AmorceClinique amorce = amorce(MI_JOURNEE, true);
		amorce.run(new DefaultApplicationArguments(new String[0]));
		long avant = compter("ticket");

		amorce.run(new DefaultApplicationArguments(new String[0]));

		// Ce test garde le garde-fou du slug de run(), et lui seul : il resterait
		// vert si la garde par tickets de semerLaDemonstration disparaissait.
		assertThat(compter("ticket")).isEqualTo(avant);
	}

	/**
	 * La page publique de prise de rendez-vous a de quoi proposer.
	 *
	 * <p>Elle ne lit pas les PLAGES — les tranches d'ouverture hebdomadaires —
	 * mais les CRÉNEAUX matérialisés, et seulement ceux qui ont une place
	 * libre. Le semis posait bien les plages, et ne matérialisait que les trois
	 * créneaux de ses trois rendez-vous, chacun d'une place, chacune prise dans
	 * la foulée. Résultat mesuré en production le 2026-11-26 : « Aucun créneau
	 * n'est ouvert pour le moment », tous tests verts.
	 *
	 * <p>Rien ne le voyait parce que la seule garde de l'agenda vérifiait que
	 * les rendez-vous OCCUPENT leur créneau — la propriété voisine, et vraie.
	 * Ce qui manquait, c'est qu'il en reste un de libre.
	 *
	 * <p>La tâche de nuit de 3 h 15 réparait l'oubli chaque nuit, ce qui l'a
	 * rendu invisible : un réamorçage avant 3 h 15 passe inaperçu, un
	 * réamorçage après laisse la page vide jusqu'au lendemain. C'est-à-dire
	 * tous les jours de démonstration.
	 *
	 * <p>Passe par {@code disponibles}, la méthode que la page appelle
	 * vraiment, et non par un comptage SQL : c'est elle qui porte le filtre des
	 * créneaux complets.
	 */
	@Test
	@DisplayName("après le semis, il reste un créneau réservable : la page de rendez-vous n'est pas vide")
	void unCreneauResteReservableApresLeSemis() {
		installer(MI_JOURNEE);

		UUID tenantId = clinique();
		LocalDate jour = LocalDate.of(2027, 3, 10);
		List<Creneau> libres = ContexteTenant.avec(tenantId, () -> {
			Tenant clinique = tenants.findById(tenantId).orElseThrow();
			return serviceAgenda.disponibles(clinique, jour, jour.plusDays(28));
		});

		assertThat(libres).as("créneaux réservables proposés par /t/demo/creneaux").isNotEmpty();
	}

	/**
	 * Le même amorçage sous un autre slug : c'est le SLUG qui décide de la grâce,
	 * et non le drapeau {@code demonstration} — cette clinique-ci est semée
	 * comme la démonstration, et doit pourtant garder la grâce du produit.
	 */
	private void installerSous(String slug, Instant instant) {
		ProprietesAmorce proprietes = new ProprietesAmorce(true, true, slug,
				"Clinique des Cerisiers", "gerant@" + slug + ".attenso.test",
				"mdp-de-demonstration-de-test", null, null, null, false, null);
		new AmorceClinique(proprietes, tenants, applicatif, motsDePasse, jetons, motifs,
				agenda, serviceAgenda, carnets, Clock.fixed(instant, PARIS))
						.run(new DefaultApplicationArguments(new String[0]));
	}

	private int graceEnBase(String slug) {
		Integer secondes = proprietaire.queryForObject(
				"SELECT delai_grace_secondes FROM tenant WHERE slug = ?", Integer.class, slug);
		return secondes == null ? -1 : secondes;
	}

	/**
	 * Le défaut que ces tests ne voyaient pas, et qui a tenu jusqu'à ce qu'on
	 * lise {@code TacheGrace} : la file était juste, l'échéance cohérente avec la
	 * clinique, et la ligne « appelé » s'effaçait tout de même deux minutes après
	 * le semis.
	 *
	 * <p>{@code graceDeLaClinique} tenait déjà la RELATION — échéance = appel +
	 * grâce de la clinique — et {@code semeUnJeuDeDemonstration} que l'échéance
	 * est après l'appel. Les deux restaient vraies avec 180 s. Ce qui manquait
	 * est la DURÉE : la ligne appelée doit survivre au temps qu'on montre le
	 * tableau, pas au seul instant du semis.
	 *
	 * <p>Mesurée contre {@code MI_JOURNEE} et non contre {@code now()} : c'est
	 * l'instant que la file prend pour « maintenant » (11 h, dans les horaires et
	 * après 9 h 35), et l'horloge de ces tests est figée en 2027 — une
	 * comparaison au temps réel serait verte par accident.
	 */
	@Test
	@DisplayName("le ticket appelé survit à une démonstration entière, et non deux minutes")
	void leTicketAppeleSurvitALaDemonstration() {
		installer(MI_JOURNEE);

		Map<String, Object> ligne = proprietaire.queryForMap("""
				SELECT grace_expire_le FROM ticket
				WHERE tenant_id = ? AND statut = 'APPELE'
				""", clinique());

		assertThat(instant(ligne, "grace_expire_le"))
				.as("échéance de la grâce du ticket appelé, après l'instant de la file")
				.isAfter(MI_JOURNEE.plus(java.time.Duration.ofMinutes(20)));
	}

	@Test
	@DisplayName("la grâce vient du slug : une démonstration connue l'allonge, une vraie clinique non")
	void laGraceVientDuSlug() {
		installer(MI_JOURNEE);
		installerSous("cerisiers", MI_JOURNEE);

		// 1800, la valeur de RejeuDemonstration.GRACE_DEMONSTRATION_SECONDES,
		// écrite ici en clair : citer la constante rendrait cette garde verte au
		// moment même où quelqu'un la ramènerait à 180.
		assertThat(graceEnBase("demo")).as("une démonstration connue").isEqualTo(1800);
		// Semée comme une démonstration, et pourtant 180 s : sur un vrai comptoir,
		// personne n'attend une demi-heure qu'un absent se présente, et une
		// demi-heure de grâce y serait un défaut facturé.
		assertThat(graceEnBase("cerisiers")).as("une vraie clinique, semée pourtant")
				.isEqualTo(180);
	}
}
