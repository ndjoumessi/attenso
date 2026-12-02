package ai.attenso.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.tenant.Metier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les prix du §13, et l'arithmétique qui produit une facture lisible. */
class PalierTest {

	@Test
	@DisplayName("les trois paliers portent les prix du cahier des charges")
	void lesPrixSontCeuxDuCahierDesCharges() {
		assertThat(Palier.COMPTOIR.visitesIncluses()).isEqualTo(300);
		assertThat(Palier.COMPTOIR.prixCentimes()).isEqualTo(6900);
		assertThat(Palier.CLINIQUE.visitesIncluses()).isEqualTo(800);
		assertThat(Palier.CLINIQUE.prixCentimes()).isEqualTo(14900);
		assertThat(Palier.CENTRE.visitesIncluses()).isEqualTo(1500);
		assertThat(Palier.CENTRE.prixCentimes()).isEqualTo(23900);
	}

	@Test
	@DisplayName("sous le volume inclus, on ne paie que l'abonnement")
	void sousLeVolumeIlNYAPasDeDepassement() {
		assertThat(Palier.COMPTOIR.depassementCentimes(300)).isZero();
		assertThat(Palier.COMPTOIR.totalCentimes(120)).isEqualTo(6900);
	}

	@Test
	@DisplayName("le dépassement est de 15 centimes par visite au-delà du palier")
	void leDepassementEstAuTarifDuCahierDesCharges() {
		assertThat(Palier.COMPTOIR.depassementCentimes(310)).isEqualTo(150);
		assertThat(Palier.COMPTOIR.totalCentimes(310)).isEqualTo(7050);
	}

	@Test
	@DisplayName("les montants restent des entiers de centimes, jamais des flottants")
	void lesMontantsSontDesCentimesEntiers() {
		// 333 visites sur COMPTOIR : 33 x 15 = 495 centimes, soit 4,95 EUR pile.
		// En flottants, ce calcul produit regulierement 4,949999999999999.
		assertThat(Palier.COMPTOIR.totalCentimes(333)).isEqualTo(6900 + 495);
	}

	@Test
	@DisplayName("le palier conseillé est le moins cher qui couvre le volume")
	void lePalierConseilleEstLeMoinsCherQuiCouvre() {
		assertThat(Palier.pour(1)).isEqualTo(Palier.COMPTOIR);
		assertThat(Palier.pour(300)).isEqualTo(Palier.COMPTOIR);
		assertThat(Palier.pour(301)).isEqualTo(Palier.CLINIQUE);
		assertThat(Palier.pour(800)).isEqualTo(Palier.CLINIQUE);
		assertThat(Palier.pour(801)).isEqualTo(Palier.CENTRE);
	}

	@Test
	@DisplayName("au-delà du plus grand palier, c'est CENTRE plus dépassement")
	void auDelaDuPlusGrandPalierOnResteAuCentre() {
		// Il n'y a rien au-dessus : rendre null obligerait chaque appelant a
		// traiter un cas qui n'a pas de reponse commerciale.
		assertThat(Palier.pour(5000)).isEqualTo(Palier.CENTRE);
		assertThat(Palier.CENTRE.totalCentimes(2000)).isEqualTo(23900 + 500 * 15);
	}

	@Test
	@DisplayName("CONSTAT SUR LE §13 : le palier CLINIQUE n'est le moins cher à AUCUN volume")
	void lePalierCliniqueEstDomine() {
		// Avec les prix du cahier des charges, le dépassement à 0,15 € est si
		// bas que rester au COMPTOIR et payer le dépassement bat CLINIQUE
		// partout, et que CENTRE ne devient intéressant qu'au-delà de ~1 434
		// visites. CLINIQUE est donc un palier dominé : aucun client qui
		// compte n'a de raison de le prendre.
		//
		// Ce test ne corrige rien — il fige le constat pour qu'une révision
		// des prix le fasse échouer, et donc qu'on le revoie à ce moment-là.
		for (int visites = 1; visites <= 2000; visites++) {
			int comptoir = Palier.COMPTOIR.totalCentimes(visites);
			int clinique = Palier.CLINIQUE.totalCentimes(visites);
			int centre = Palier.CENTRE.totalCentimes(visites);
			assertThat(clinique)
					.as("à %d visites, CLINIQUE devrait être battu", visites)
					.isGreaterThan(Math.min(comptoir, centre));
		}
	}

	@Test
	@DisplayName("CONSTAT : CENTRE ne devient le moins cher qu'au-delà de 1 434 visites")
	void centreNeDevientInteressantQueTard() {
		assertThat(Palier.CENTRE.totalCentimes(1433))
				.isGreaterThan(Palier.COMPTOIR.totalCentimes(1433));
		assertThat(Palier.CENTRE.totalCentimes(1434))
				.isLessThanOrEqualTo(Palier.COMPTOIR.totalCentimes(1434));
	}

	/**
	 * Le nom affiché varie, la CONSTANTE non.
	 *
	 * <p>La constante est persistée en base et porte un prix chez le
	 * prestataire de paiement : la renommer demanderait une migration et un
	 * nouveau prix pour un mot. Mais un garagiste ne doit pas lire un tarif
	 * « Clinique », d'où un nom d'affichage par métier.
	 */
	@Test
	@DisplayName("le nom affiché suit le métier, la constante ne bouge pas")
	void leNomAfficheSuitLeMetier() {
		assertThat(Palier.CLINIQUE.nomAffiche(Metier.VETERINAIRE)).isEqualTo("Clinique");
		assertThat(Palier.CLINIQUE.nomAffiche(Metier.GARAGE)).isEqualTo("Atelier");
		// La constante, elle, est la même des deux côtés : c'est ce qui part
		// chez le prestataire de paiement et ce qui est écrit en base.
		assertThat(Palier.CLINIQUE.name()).isEqualTo("CLINIQUE");
	}

	@Test
	@DisplayName("Comptoir et Centre ne varient pas entre le vétérinaire et le garage")
	// Bornée à ces DEUX métiers, et ce n'est plus accessoire : « Centre »
	// varie bel et bien pour le contrôle technique, dont l'établissement est
	// un centre. La propriété générale — trois paliers, trois noms distincts
	// dans chaque métier — est gardée par
	// `lesTroisPaliersPortentTroisNomsDistincts`.
	void lesDeuxAutresNeVarientPas() {
		for (Palier palier : new Palier[] { Palier.COMPTOIR, Palier.CENTRE }) {
			assertThat(palier.nomAffiche(Metier.GARAGE))
					.as("le palier %s change de nom sans raison", palier)
					.isEqualTo(palier.nomAffiche(Metier.VETERINAIRE));
		}
		assertThat(Palier.COMPTOIR.nomAffiche(Metier.GARAGE)).isEqualTo("Comptoir");
		assertThat(Palier.CENTRE.nomAffiche(Metier.GARAGE)).isEqualTo("Centre");
	}

	/**
	 * Le palier du milieu ET le palier haut changent pour ce métier.
	 *
	 * <p>Le javadoc de {@code nomAffiche} affirmait que « Comptoir » et
	 * « Centre » conviennent aux deux métiers, « ni l'un ni l'autre ne
	 * nommant un monde ». Le contrôle technique rend cette phrase fausse :
	 * son établissement EST un centre, et un tarif « palier Centre » devient
	 * ambigu face à « votre centre ».
	 *
	 * <p>« Multisite » et non « Réseau » : le segment visé est les 1 289
	 * centres NON rattachés à un réseau, d'après le bilan UTAC-OTC cité par la
	 * spec. Leur vendre le palier haut sous le nom de ce qu'ils ne sont pas
	 * répéterait la faute du « palier Clinique » montré à un garagiste.
	 */
	@Test
	@DisplayName("un centre de contrôle technique ne lit ni « Clinique » ni un « Centre » ambigu")
	void unCentreDeControleTechniqueLitCentreEtMultisite() {
		assertThat(Palier.COMPTOIR.nomAffiche(Metier.CONTROLE_TECHNIQUE))
				.isEqualTo("Comptoir");
		assertThat(Palier.CLINIQUE.nomAffiche(Metier.CONTROLE_TECHNIQUE))
				.isEqualTo("Centre");
		assertThat(Palier.CENTRE.nomAffiche(Metier.CONTROLE_TECHNIQUE))
				.isEqualTo("Multisite");
	}

	@Test
	@DisplayName("les deux métiers installés gardent leurs noms de palier")
	void lesDeuxMetiersInstallesGardentLeursNoms() {
		assertThat(Palier.CLINIQUE.nomAffiche(Metier.VETERINAIRE)).isEqualTo("Clinique");
		assertThat(Palier.CLINIQUE.nomAffiche(Metier.GARAGE)).isEqualTo("Atelier");
		assertThat(Palier.CENTRE.nomAffiche(Metier.GARAGE)).isEqualTo("Centre");
		assertThat(Palier.CENTRE.nomAffiche(Metier.VETERINAIRE)).isEqualTo("Centre");
	}

	/** Aucun métier ne doit lire deux paliers du même nom. */
	@Test
	@DisplayName("les trois paliers portent trois noms distincts, dans chaque métier")
	void lesTroisPaliersPortentTroisNomsDistincts() {
		for (Metier metier : Metier.values()) {
			assertThat(java.util.Arrays.stream(Palier.values())
					.map((palier) -> palier.nomAffiche(metier))
					.distinct()
					.count())
					.as("les paliers de « %s » ne sont pas tous nommés différemment",
							metier.valeurBase())
					.isEqualTo(Palier.values().length);
		}
	}
}
