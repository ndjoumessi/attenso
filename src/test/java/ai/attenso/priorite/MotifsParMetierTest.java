package ai.attenso.priorite;

import static org.assertj.core.api.Assertions.assertThat;

import ai.attenso.tenant.Metier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La CINQUIÈME face du miroir du métier.
 *
 * <p>La garde des quatre faces — l'énuméré, le lexique du front,
 * {@code NomExpediteur.ENSEIGNE} et {@code Palier.nomAffiche} — avait manqué
 * celle-ci. {@code MotifDao.DEFAUTS} était une liste unique, posée à
 * l'identique pour tous les métiers : un garage neuf recevait « Personne âgée »
 * et « Personne handicapée », et rien d'autre.
 *
 * <p>Elle échoue PLUS SILENCIEUSEMENT que les quatre autres. Un métier absent
 * d'{@code ENSEIGNE} faisait un {@code NullPointerException} au démarrage, donc
 * on le savait ; un métier absent d'ici ne casse rien du tout. L'accueil d'un
 * atelier ouvre simplement un écran de priorités qui ne parle pas de son
 * travail, et personne ne relie jamais ça à une ligne de code.
 *
 * <p>C'est la vitrine qui l'a révélé : elle promet qu'« un véhicule immobilisé
 * passe devant en un geste », et le produit ne proposait pas ce motif. La page
 * de vente était honnête, le produit ne tenait pas.
 */
class MotifsParMetierTest {

	/**
	 * Chaque métier de l'énuméré a ses motifs, et c'est l'énuméré qui mène la
	 * boucle : un sixième métier ajouté sans entrée ici fait rougir ce test, au
	 * lieu de livrer un écran de priorités muet.
	 */
	@Test
	@DisplayName("chaque métier de l'énuméré a ses motifs par défaut")
	void chaqueMetierASesMotifs() {
		// Les CLÉS, et non ce que `defauts()` rend. Écrite d'abord comme
		// « `defauts(metier)` n'est jamais vide », cette garde ne POUVAIT pas
		// rougir : le repli sur le vétérinaire garantit une liste non vide pour
		// n'importe quelle valeur. Mesuré — l'entrée du garage retirée de la
		// carte, la garde restait verte, et seule celle de la vitrine tombait.
		// C'est la garde qui aurait masqué le trou qu'elle devait montrer.
		assertThat(MotifDao.PAR_METIER.keySet())
				.as("un métier sans entrée reçoit en silence les motifs du "
						+ "vétérinaire : rien ne casse, et l'accueil d'un atelier "
						+ "ouvre un écran de priorités qui ne parle pas de son travail")
				.containsExactlyInAnyOrder(Metier.values());

		for (Metier metier : Metier.values()) {
			assertThat(MotifDao.defauts(metier))
					.as("les motifs par défaut de « %s »", metier.valeurBase())
					.isNotEmpty()
					.doesNotContainNull()
					.allSatisfy((libelle) -> assertThat(libelle).isNotBlank());
		}
	}

	/**
	 * Et le garage propose le motif que sa vitrine promet.
	 *
	 * <p>L'assertion nomme le libellé parce que c'est lui que la page annonce :
	 * la propriété gardée est l'ACCORD entre la promesse et le produit, comme
	 * pour la tuile de la figure et le libellé du champ de connexion. Un
	 * synonyme casserait l'accord sans casser le test, donc le libellé est
	 * exigé tel quel.
	 */
	@Test
	@DisplayName("le garage propose le motif que sa vitrine promet")
	void leGarageProposeLeMotifDeSaVitrine() throws Exception {
		// Les deux SOURCES sont reliées, le mot n'est pas épinglé : c'est leur
		// ACCORD qui est la propriété, comme pour la tuile de la figure et le
		// libellé du champ de connexion. Épinglé, le motif pourrait être
		// renommé des deux côtés sans que la garde ne voie qu'ils ont cessé de
		// se répondre — ou renommé d'un seul côté sans rougir.
		String vitrine = Files.readString(
				Path.of("front/src/garage.jsx"), StandardCharsets.UTF_8);
		assertThat(vitrine)
				.as("la vitrine garage ne promet plus de priorité opérationnelle")
				.containsIgnoringCase("véhicule immobilisé");

		assertThat(MotifDao.defauts(Metier.GARAGE))
				.as("la vitrine garage promet qu'« un véhicule immobilisé passe "
						+ "devant en un geste », et le produit ne proposait pas ce "
						+ "motif : la page de vente était honnête, le produit ne "
						+ "tenait pas")
				.anySatisfy((libelle) -> assertThat(vitrine)
						.containsIgnoringCase(libelle));
	}

	/**
	 * Le motif que ce métier seul justifie.
	 *
	 * <p>19,3 % des véhicules repassent en contre-visite, d'après le bilan
	 * annuel VL 2025 de l'UTAC-OTC. Un client qui revient une seconde fois
	 * passe devant : c'est la règle que la démonstration raconte.
	 *
	 * <p>Cette assertion est nécessaire PARCE QUE le repli masque le défaut :
	 * sans entrée dans {@code PAR_METIER}, {@code defauts()} rend la liste du
	 * vétérinaire, qui porte déjà les deux motifs de personne — donc
	 * {@code lesMotifsDePersonneValentPartout} reste verte sur un métier non
	 * posé. Seule la clé manquante le trahit.
	 */
	@Test
	@DisplayName("le contrôle technique priorise la contre-visite")
	void leControleTechniquePrioriseLaContreVisite() {
		assertThat(MotifDao.defauts(Metier.CONTROLE_TECHNIQUE)).contains("Contre-visite");
	}

	/**
	 * Les motifs qui nomment une PERSONNE restent partout.
	 *
	 * <p>Ils avaient l'air d'être du vocabulaire de clinique, et c'est ce qui
	 * avait fait croire qu'il fallait les remplacer chez le garagiste. Ils n'en
	 * sont pas : une personne âgée ou handicapée attend aussi au comptoir d'un
	 * atelier. Ce qui manquait au garage n'était pas de perdre ces deux-là,
	 * c'était d'avoir en plus le motif de son métier.
	 */
	@Test
	@DisplayName("les motifs qui nomment une personne valent pour tous les métiers")
	void lesMotifsDePersonneValentPartout() {
		for (Metier metier : Metier.values()) {
			assertThat(MotifDao.defauts(metier))
					.as("les motifs de « %s »", metier.valeurBase())
					.contains("Personne âgée", "Personne handicapée");
		}
	}

	/**
	 * Un métier inconnu retombe sur le vétérinaire, et non sur le vide.
	 *
	 * <p>Même repli que {@code lexique(metier)} côté front, et pour la même
	 * raison : le vétérinaire est le métier installé. Un locataire neuf dont le
	 * métier serait illisible doit recevoir des motifs utilisables, pas un
	 * écran vide. La ceinture ne remplace pas la garde du haut — elle la double.
	 */
	@Test
	@DisplayName("un métier sans entrée retombe sur les motifs du vétérinaire")
	void unMetierSansEntreeRetombeSurLeVeterinaire() {
		List<String> repli = MotifDao.defauts(null);
		assertThat(repli).isEqualTo(MotifDao.defauts(Metier.VETERINAIRE));
		assertThat(repli).isNotEmpty();
	}
}
