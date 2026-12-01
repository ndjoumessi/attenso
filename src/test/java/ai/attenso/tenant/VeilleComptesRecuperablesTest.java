package ai.attenso.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ai.attenso.courriel.ResolveurMx;
import ai.attenso.courriel.ResolveurMx.Joignabilite;
import ai.attenso.utilisateur.Role;
import ai.attenso.utilisateur.Utilisateur;
import ai.attenso.utilisateur.UtilisateurRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La veille qui nomme les comptes irrécupérables.
 *
 * <p>Aucune résolution DNS réelle ici, et c'est la raison d'être de
 * {@link ResolveurMx} : un test qui interroge le vrai DNS dépend du réseau et
 * du jour, et finit désactivé.
 */
class VeilleComptesRecuperablesTest {

	private static final UUID CLINIQUE = UUID.randomUUID();

	/** Chaque domaine réellement interrogé, pour compter les résolutions. */
	private final List<String> resolutions = new java.util.ArrayList<>();

	/** Figée par défaut : le budget ne s'épuise pas tout seul. */
	private Clock horloge = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);

	private VeilleComptesRecuperables veille(String email, Joignabilite verdict) {
		return veille(Map.of(email, verdict));
	}

	private VeilleComptesRecuperables veille(Map<String, Joignabilite> parAdresse) {
		TenantRepository tenants = mock(TenantRepository.class);
		when(tenants.findAllByActifTrue())
				.thenReturn(List.of(new Tenant(CLINIQUE, "demo", "Clinique de démonstration")));

		UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);
		when(utilisateurs.findByTenantIdAndActifTrue(any()))
				.thenReturn(parAdresse.keySet().stream()
						.map(email -> new Utilisateur(UUID.randomUUID(), CLINIQUE, email,
								"empreinte", Role.GERANT, Instant.now()))
						.toList());

		// Le résolveur est indexé par DOMAINE : le test déclare ses verdicts
		// par adresse, on les transpose.
		Map<String, Joignabilite> parDomaine = parAdresse.entrySet().stream()
				.collect(java.util.stream.Collectors.toMap(
						e -> e.getKey().substring(e.getKey().lastIndexOf('@') + 1),
						Map.Entry::getValue, (a, b) -> a));
		ResolveurMx resolveur = domaine -> {
			resolutions.add(domaine);
			return parDomaine.getOrDefault(domaine, Joignabilite.JOIGNABLE);
		};

		return new VeilleComptesRecuperables(tenants, utilisateurs, resolveur, horloge);
	}

	@Test
	@DisplayName("un domaine sans MX rend un constat SANS_MX, avec le slug et l'adresse")
	void domaineSansMxEstSignale() {
		var constats = veille("accueil@attenso.fr", Joignabilite.SANS_MX).examiner();

		assertThat(constats).hasSize(1);
		assertThat(constats.get(0).verdict()).isEqualTo(Joignabilite.SANS_MX);
		assertThat(constats.get(0).slug()).isEqualTo("demo");
		assertThat(constats.get(0).email()).isEqualTo("accueil@attenso.fr");
		assertThat(constats.get(0).domaine()).isEqualTo("attenso.fr");
	}

	@Test
	@DisplayName("un domaine joignable ne produit aucun constat à signaler")
	void domaineJoignableEstMuet() {
		var constats = veille("romel.djoumessi@gmail.com", Joignabilite.JOIGNABLE).examiner();

		assertThat(constats).hasSize(1);
		assertThat(constats.get(0).verdict()).isEqualTo(Joignabilite.JOIGNABLE);
	}

	/**
	 * Distinguer les deux n'est pas un raffinement : SANS_MX accuse un compte
	 * d'être perdu, INDETERMINE dit seulement que le DNS n'a pas répondu. Les
	 * confondre ferait crier la veille à chaque hoquet réseau du démarrage, et
	 * on cesserait de la lire.
	 */
	@Test
	@DisplayName("un DNS muet rend INDETERMINE, et surtout pas SANS_MX")
	void dnsMuetNEstPasUneCondamnation() {
		var constats = veille("accueil@clinique.test", Joignabilite.INDETERMINE).examiner();

		assertThat(constats.get(0).verdict()).isEqualTo(Joignabilite.INDETERMINE);
		assertThat(constats.get(0).verdict()).isNotEqualTo(Joignabilite.SANS_MX);
	}

	/**
	 * Le domaine se prend après le DERNIER arobase. Une adresse en contient
	 * rarement deux, mais la découper au premier donnerait un domaine faux,
	 * donc une résolution fausse, donc un verdict faux.
	 */
	@Test
	@DisplayName("le domaine est ce qui suit le dernier arobase")
	void domainePrisApresLeDernierArobase() {
		var constats = veille(Map.of("prenom\"@\"nom@clinique.test", Joignabilite.SANS_MX))
				.examiner();

		assertThat(constats.get(0).domaine()).isEqualTo("clinique.test");
	}

	/**
	 * Un domaine n'est interrogé qu'une fois. Sans ça, cent comptes sur le même
	 * domaine muet feraient cent attentes de deux secondes au démarrage.
	 */
	@Test
	@DisplayName("un domaine partagé n'est résolu qu'UNE fois")
	void domainePartageResoluUneSeuleFois() {
		veille(Map.of(
				"gerant@clinique.test", Joignabilite.SANS_MX,
				"accueil@clinique.test", Joignabilite.SANS_MX)).examiner();

		assertThat(resolutions)
				.as("deux comptes, un seul domaine : une seule résolution")
				.containsExactly("clinique.test");
	}

	/**
	 * L'inscription est ouverte : n'importe qui peut créer un locataire dont le
	 * domaine ne répond jamais. Passé le budget, la veille cesse d'interroger
	 * et l'avoue, plutôt que de retarder le démarrage.
	 */
	@Test
	@DisplayName("budget épuisé : INDETERMINE, et AUCUNE résolution de plus")
	void budgetEpuiseArreteLesResolutions() {
		// Une horloge déjà au-delà du budget au premier regard.
		horloge = new Clock() {
			private final Instant debut = Instant.parse("2026-12-01T10:00:00Z");
			private int regards = 0;

			@Override
			public ZoneId getZone() {
				return ZoneOffset.UTC;
			}

			@Override
			public Clock withZone(ZoneId zone) {
				return this;
			}

			@Override
			public Instant instant() {
				// Le premier regard pose l'échéance, le suivant est déjà après.
				return (regards++ == 0) ? debut : debut.plusSeconds(3600);
			}
		};

		var constats = veille("gerant@clinique.test", Joignabilite.SANS_MX).examiner();

		assertThat(constats.get(0).verdict()).isEqualTo(Joignabilite.INDETERMINE);
		assertThat(resolutions).as("hors budget, le DNS n'est pas interrogé").isEmpty();
	}

	@Test
	@DisplayName("l'adresse masquée garde le domaine et perd le reste")
	void adresseMasquee() {
		assertThat(VeilleComptesRecuperables.masquer("accueil@attenso.fr"))
				.isEqualTo("a…@attenso.fr")
				.doesNotContain("ccueil");
	}

	/**
	 * La règle que {@code CourrielSmtp} porte déjà en commentaire : un journal
	 * d'erreurs finit souvent ailleurs que sur la machine qui l'a écrit.
	 */
	@Test
	@DisplayName("le journal ne porte JAMAIS l'adresse entière, mais bien le domaine")
	void journalNeDivulguePasLAdresse() {
		ch.qos.logback.classic.Logger journal = (ch.qos.logback.classic.Logger)
				org.slf4j.LoggerFactory.getLogger(VeilleComptesRecuperables.class);
		var collecteur = new ch.qos.logback.core.read.ListAppender
				<ch.qos.logback.classic.spi.ILoggingEvent>();
		collecteur.start();
		journal.addAppender(collecteur);
		try {
			veille("accueil@attenso.fr", Joignabilite.SANS_MX).run(null);
		}
		finally {
			journal.detachAppender(collecteur);
		}

		List<String> lignes = collecteur.list.stream()
				.map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage).toList();

		assertThat(lignes)
				.as("la veille doit avoir quelque chose à dire, sinon la garde "
						+ "passerait sur une absence de journalisation")
				.isNotEmpty();
		assertThat(lignes).noneSatisfy(l -> assertThat(l).contains("accueil@attenso.fr"));
		// Borné à l'EMPLACEMENT du domaine, entre guillemets. Chercher
		// « attenso.fr » nu passerait grâce à l'adresse masquée
		// « a…@attenso.fr », qui le contient : le motif tomberait ailleurs.
		assertThat(lignes).anySatisfy(l -> assertThat(l).contains("« attenso.fr »"));
		assertThat(lignes).anySatisfy(l -> assertThat(l).contains("« demo »"));
	}

	@Test
	@DisplayName("chaque compte actif de la clinique est examiné, pas seulement le premier")
	void tousLesComptesSontExamines() {
		var constats = veille(Map.of(
				"gerant@attenso.fr", Joignabilite.SANS_MX,
				"accueil@gmail.com", Joignabilite.JOIGNABLE)).examiner();

		assertThat(constats).hasSize(2);
		assertThat(constats).anySatisfy(c ->
				assertThat(c.verdict()).isEqualTo(Joignabilite.SANS_MX));
		assertThat(constats).anySatisfy(c ->
				assertThat(c.verdict()).isEqualTo(Joignabilite.JOIGNABLE));
	}
}
