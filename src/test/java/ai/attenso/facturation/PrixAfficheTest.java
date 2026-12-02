package ai.attenso.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import ai.attenso.tenant.Metier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La vitrine écrit la grille tarifaire en dur, et ce test est ce qui l'empêche
 * de mentir.
 *
 * <p>Pourquoi en dur : la page d'accueil est la première qu'un vétérinaire
 * ouvre, souvent sur un réseau médiocre. Y ajouter un appel à l'API pour trois
 * noms, trois prix et trois volumes qui changent une fois par an imposerait un
 * état de chargement et une requête de plus à tout le monde.
 *
 * <p>Pourquoi le test : {@link PalierTest} épingle la grille du §13, mais il ne
 * voit pas la vitrine. Et ce n'est pas théorique — la première version de ce
 * test ne vérifiait QUE les prix, qui étaient justes ; elle est passée au vert
 * alors que la page annonçait « Cabinet » pour le palier Comptoir, « jusqu'à
 * 400 visites » au lieu de 300 et « 1 000 » au lieu de 800. Une clinique
 * pouvait s'abonner sur une promesse de 400 visites et recevoir du dépassement
 * dès la 301<sup>e</sup>. D'où la vérification des TROIS colonnes.
 */
class PrixAfficheTest {

	/**
	 * Chaque vitrine, avec le métier dont elle porte les noms.
	 *
	 * <p>TOUTES, parce qu'un garagiste ne doit pas lire un tarif « Clinique »
	 * ni un contrôleur un palier « Centre » ambigu. Ce test n'en lisait qu'une,
	 * et une page non gardée a déjà été exactement le trou qu'il a laissé
	 * passer une fois — avec « Cabinet » et 400 visites au lieu de 300.
	 */
	private static final Map<Metier, Path> VITRINES = Map.of(
			Metier.VETERINAIRE, Path.of("src/main/resources/static/app/veterinaire.html"),
			Metier.GARAGE, Path.of("src/main/resources/static/app/garage.html"),
			Metier.CONTROLE_TECHNIQUE,
			Path.of("src/main/resources/static/app/controle-technique.html"));

	/**
	 * La page d'accueil ne porte pas la grille — ce serait une troisième copie
	 * à tenir alignée, dont le palier du milieu change de nom selon le métier.
	 * Elle porte UN chiffre : le prix du palier le moins cher, pour que
	 * personne n'ait à déclarer son métier avant d'avoir un ordre de grandeur.
	 */
	private static final Path ACCUEIL =
			Path.of("src/main/resources/static/app/vitrine.html");

	/**
	 * Les espaces de groupement des milliers sont insécables ou fines selon qui
	 * écrit la page ; les comparer à l'octet rendrait ce test cassant pour une
	 * raison qui n'intéresse personne.
	 */
	private static String sansEspaces(String texte) {
		return texte.replaceAll("[\\s\\u00a0\\u202f]", "");
	}

	private String vitrine(Metier metier) throws IOException {
		return Files.readString(VITRINES.get(metier), StandardCharsets.UTF_8);
	}

	/**
	 * Le nom attendu vient de {@link Palier#nomAffiche(Metier)} et non d'une
	 * table recopiée ici : une table à part se périmerait au premier palier
	 * ajouté, sans que rien ne rougisse.
	 */
	private static String nomAffiche(Palier palier, Metier metier) {
		return palier.nomAffiche(metier);
	}

	@Test
	@DisplayName("chaque vitrine annonce le nom, le prix et le volume de chaque palier")
	void laVitrineAnnonceChaquePalier() throws IOException {
		for (Metier metier : Metier.values()) {
			laVitrineAnnonceChaquePalier(metier);
		}
	}

	private void laVitrineAnnonceChaquePalier(Metier metier) throws IOException {
		String page = vitrine(metier);
		String compacte = sansEspaces(page);
		for (Palier palier : Palier.values()) {
			assertThat(page)
					.as("la vitrine %s n'annonce pas le palier %s sous son nom",
							metier, palier)
					.contains(">" + nomAffiche(palier, metier) + "<");

			// Les trois prix sont des euros ronds et le resteront : le §13 n'en
			// fixe aucun au centime. Si cela changeait, échouer ici valait mieux
			// que d'afficher un arrondi muet.
			assertThat(palier.prixCentimes() % 100)
					.as("le palier %s n'est plus un euro rond : la vitrine doit "
							+ "afficher les centimes", palier)
					.isZero();
			assertThat(compacte)
					.as("la vitrine n'annonce pas le prix du palier %s", palier)
					.contains(sansEspaces(palier.prixCentimes() / 100 + " €"));

			assertThat(compacte)
					.as("la vitrine n'annonce pas le volume inclus du palier %s", palier)
					.contains(sansEspaces(palier.visitesIncluses() + " visites"));
		}
	}

	@Test
	@DisplayName("elle annonce le tarif du dépassement, qui s'applique aux trois")
	void elleAnnonceLeDepassement() throws IOException {
		for (Metier metier : Metier.values()) {
			elleAnnonceLeDepassement(metier);
		}
	}

	private void elleAnnonceLeDepassement(Metier metier) throws IOException {
		// Il ne dépend d'aucun palier mais c'est un PRIX affiché : une clinique
		// qui déborde le paie, et le découvrir sur la facture serait le pire
		// moment. Écrit « 0,15 € » à la française, donc on compare sur la
		// virgule plutôt que sur un point.
		String attendu = String.format("%d,%02d €", Palier.DEPASSEMENT_CENTIMES / 100,
				Palier.DEPASSEMENT_CENTIMES % 100);
		assertThat(sansEspaces(vitrine(metier)))
				.as("la vitrine %s n'annonce pas le tarif de dépassement", metier)
				.contains(sansEspaces(attendu));
	}

	@Test
	@DisplayName("elle n'annonce ni prix ni volume qui ne corresponde à un palier")
	void elleNAnnonceRienQuiNeCorrespondeAUnPalier() throws IOException {
		for (Metier metier : Metier.values()) {
			elleNAnnonceRienQuiNeCorrespondeAUnPalier(metier);
		}
	}

	private void elleNAnnonceRienQuiNeCorrespondeAUnPalier(Metier metier)
			throws IOException {
		// Le pendant du test précédent : sans lui, une ancienne valeur laissée
		// sur la page passerait inaperçue tant que la nouvelle y figure aussi.
		// Le <small> peut porter des attributs — la vitrine est rendue par
		// React, qui y pose une classe. Ce qui est gardé ici, c'est que les
		// prix affichés sont EXACTEMENT ceux des paliers, pas la forme du
		// balisage ; coupler le garde à un attribut près le rendrait fragile
		// sans rien protéger de plus.
		assertThat(nombresDe(metier, "(\\d+) €<small[^>]*> / mois</small>"))
				.as("les prix d'abonnement affichés sur la vitrine %s", metier)
				.isNotEmpty()
				.containsExactlyInAnyOrder(Arrays.stream(Palier.values())
						.map(p -> p.prixCentimes() / 100).toArray(Integer[]::new));

		// L'apostrophe peut arriver échappée : la vitrine est rendue par React,
		// qui écrit « &#x27; » là où la page écrite à la main écrivait « \' ».
		// C'est le MÊME caractère une fois affiché ; anchorer le garde sur son
		// encodage le ferait échouer sur une page pourtant juste.
		assertThat(nombresDe(metier, "Jusqu(?:'|\u2019|&#x27;|&#39;)"
				+ "à ([\\d\\s\\u00a0\\u202f]+) visites par mois"))
				.as("les volumes inclus affichés sur la vitrine %s", metier)
				.isNotEmpty()
				.containsExactlyInAnyOrder(Arrays.stream(Palier.values())
						.map(Palier::visitesIncluses).toArray(Integer[]::new));
	}

	private List<Integer> nombresDe(Metier metier, String motif) throws IOException {
		Matcher trouve = Pattern.compile(motif).matcher(vitrine(metier));
		List<Integer> valeurs = new ArrayList<>();
		while (trouve.find()) {
			valeurs.add(Integer.parseInt(sansEspaces(trouve.group(1))));
		}
		return valeurs;
	}

	/**
	 * Le CORPS de la page, sans son en-tête.
	 *
	 * <p>Lire le fichier entier ne garde rien : la balise
	 * {@code <meta name="description">} a porté un temps « à partir de 69 € »,
	 * et la garde restait verte pendant que le corps annonçait 49. Une
	 * deuxième copie d'un chiffre, hors de vue, satisfaisait le test à la
	 * place de celle qu'on lit. Mesuré par mutation.
	 */
	private static String corps(Path page) throws IOException {
		String html = Files.readString(page, StandardCharsets.UTF_8);
		int debut = html.indexOf("<body");
		assertThat(debut).as("%s n'a pas de corps", page).isNotNegative();
		return html.substring(debut);
	}

	@Test
	@DisplayName("la page d'accueil annonce le prix du palier le moins cher")
	void laPageDAccueilAnnonceLePrixDePlancher() throws IOException {
		String page = corps(ACCUEIL);
		Palier plancher = Arrays.stream(Palier.values())
				.min((a, b) -> Integer.compare(a.prixCentimes(), b.prixCentimes()))
				.orElseThrow();
		assertThat(sansEspaces(page))
				.as("la page d'accueil n'annonce pas « à partir de %d € »",
						plancher.prixCentimes() / 100)
				.contains(sansEspaces(plancher.prixCentimes() / 100 + " €"));

		// Et pas la grille : les deux autres prix n'y sont pas. Les y voir
		// signifierait une troisième copie de la grille, que rien ne tient
		// alignée sur l'énuméré.
		for (Palier autre : Palier.values()) {
			if (autre == plancher) {
				continue;
			}
			assertThat(sansEspaces(page))
					.as("la page d'accueil annonce aussi le prix du palier %s : "
							+ "c'est la grille, pas un ordre de grandeur", autre)
					.doesNotContain(sansEspaces(autre.prixCentimes() / 100 + " €"));
		}
	}
}
