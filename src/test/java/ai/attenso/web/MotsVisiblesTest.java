package ai.attenso.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le serveur ne nomme pas le métier dans ce qu'un client lit.
 *
 * <p>La mesure de la conception ne regardait que le front, et neuf chaînes
 * visibles vivaient côté Java — dont le courriel d'invitation, la première
 * chose qu'un employé de garage reçoit du produit.
 *
 * <p>Neutralisées plutôt que lexicalisées : un second lexique côté Java serait
 * un second endroit où les deux métiers peuvent diverger, pour moins de dix
 * phrases. Et l'un des cas ne peut pas être lexicalisé du tout — « aucun
 * établissement actif » se déclenche quand AUCUN locataire n'a été résolu, donc
 * sans métier à lire.
 */
class MotsVisiblesTest {

	private static final Path SOURCES = Path.of("src/main/java/ai/attenso");

	/** Le mot cherché dans les chaînes littérales, accents compris. */
	private static final Pattern MOT = Pattern.compile("cliniqu|v[ée]t[ée]rinaire|animal|animaux",
			Pattern.CASE_INSENSITIVE);

	/**
	 * Les fichiers qui ont le DROIT de nommer le monde vétérinaire, nommés un
	 * par un et jamais par un motif de chemin — un motif exempterait en
	 * silence le prochain fichier ajouté à côté.
	 */
	private static final List<String> EXEMPTS = List.of(
			// Le carnet de santé reste vétérinaire : non-but assumé.
			//
			// `web/ControleurCarnet.java` n'y figure PAS, et c'est l'exemption
			// qui a dit elle-même qu'elle ne servait pas : toutes ses chaînes
			// portant « animaux » sont des ROUTES, et une route n'est pas du
			// texte lu. L'exempter aurait laissé passer, demain, un message
			// d'erreur vétérinaire écrit dans ce fichier.
			"carnet/",
			// L'amorce installe la clinique de démonstration, nommée telle
			// quelle dans le cahier des charges.
			"amorce/");

	// `notification/ModeleMessage.java` n'y figure pas non plus : ses gabarits
	// de SMS interpolent le NOM de l'établissement et ne nomment aucun métier.
	// Le mot « clinique » n'y est qu'un nom de paramètre, et le renommage
	// s'arrête au texte visible.

	/**
	 * Les chaînes littérales d'un source Java, hors journaux.
	 *
	 * <p>Hors journaux parce qu'ils sont lus par l'éditeur et non par un
	 * client : les rendre neutres coûterait une relecture de quarante lignes
	 * pour personne. La ligne entière est écartée dès qu'elle porte un appel
	 * au journal — grossier, mais dans le sens prudent : une ligne de journal
	 * oubliée ne crée pas de faux négatif ailleurs.
	 */
	/**
	 * Le nombre de lignes au-delà duquel une instruction de journal est
	 * réputée close, quoi qu'il arrive.
	 *
	 * <p>Une borne dure, parce que la borne logique — « la ligne se termine
	 * par un point-virgule » — se laisse désarmer par un commentaire de fin
	 * de ligne, et que le reste du fichier devient alors invisible. Mesuré
	 * par mutation : la même faute, plus un `// tracé pour le support` en
	 * fin du JOURNAL qui la précède, et la garde passait au vert.
	 */
	private static final int LIGNES_MAX_DUN_JOURNAL = 8;

	/** Le `//` qui ouvre un commentaire, c'est-à-dire hors d'une chaîne. */
	private static String sansCommentaireDeFinDeLigne(String ligne) {
		boolean dansUneChaine = false;
		for (int i = 0; i < ligne.length() - 1; i++) {
			char c = ligne.charAt(i);
			if (c == '\\') {
				i++;
			}
			else if (c == '"') {
				dansUneChaine = !dansUneChaine;
			}
			else if (!dansUneChaine && c == '/' && ligne.charAt(i + 1) == '/') {
				return ligne.substring(0, i);
			}
		}
		return ligne;
	}

	private static List<String> chainesVisibles(String source) {
		List<String> trouvees = new ArrayList<>();
		boolean dansUnJournal = false;
		int lignesDeJournal = 0;
		for (String brute : source.split("\n")) {
			String ligne = sansCommentaireDeFinDeLigne(brute);
			String nue = ligne.stripLeading();
			if (nue.startsWith("*") || nue.isBlank()) {
				continue;
			}
			// L'état suit l'INSTRUCTION et non la ligne : un message de
			// journal s'écrit souvent sur quatre lignes, et filtrer ligne par
			// ligne laissait passer ses continuations. Mesuré : deux faux
			// constats sur `ControleExpediteurs` et `ServiceNotification`.
			if (ligne.contains("JOURNAL.")) {
				dansUnJournal = true;
				lignesDeJournal = 0;
			}
			boolean journal = dansUnJournal;
			lignesDeJournal++;
			if (nue.stripTrailing().endsWith(";")
					|| lignesDeJournal >= LIGNES_MAX_DUN_JOURNAL) {
				dansUnJournal = false;
			}
			if (journal) {
				continue;
			}
			Matcher chaines = Pattern.compile("\"([^\"]*)\"").matcher(ligne);
			while (chaines.find()) {
				String chaine = chaines.group(1);
				if (!estVisible(chaine)) {
					continue;
				}
				trouvees.add(chaine);
			}
		}
		return trouvees;
	}

	/**
	 * Ce qui, dans une chaîne littérale, n'est PAS lu par un client.
	 *
	 * <p>Le renommage décidé pour ce travail s'arrête au texte visible : ni
	 * routes, ni clés, ni identifiants. `/t/{slug}/clinique` est une route,
	 * `"clinique"` seul est une clé de métadonnée chez le prestataire de
	 * paiement, et `{}` est un emplacement de journal.
	 */
	private static boolean estVisible(String chaine) {
		// « contient une barre » écartait toute PHRASE portant une URL, une
		// date « 12/03 » ou un « et/ou ». Mesuré par mutation : « Ce compte
		// n'existe pas dans votre clinique (voir aide/comptes). » passait au
		// vert, la même sans la barre rougissait. Le discriminant doit
		// ressembler à un chemin, pas simplement en porter le séparateur.
		if (chaine.contains("{}") || chaine.startsWith("/") || chaine.contains("://")) {
			return false;
		}
		// `forward:/app/veterinaire.html` est un nom de vue Spring, pas une
		// phrase. Il commence par « forward: » et non par une barre, donc la
		// règle ci-dessus ne le voyait pas — constaté en ajoutant la route de
		// la page vétérinaire, dont le chemin contient le mot « vétérinaire ».
		if (chaine.startsWith("forward:") || chaine.startsWith("redirect:")) {
			return false;
		}
		// Un jeton nu, en minuscules et sans espace : une clé, pas une phrase.
		return !chaine.matches("[a-z0-9_.\\-]+");
	}

	@Test
	@DisplayName("aucune chaîne visible du serveur ne nomme le métier")
	void aucuneChaineVisibleNeNommeLeMetier() throws IOException {
		List<String> fautes = new ArrayList<>();
		try (Stream<Path> fichiers = Files.walk(SOURCES)) {
			for (Path fichier : fichiers.filter((p) -> p.toString().endsWith(".java"))
					.toList()) {
				String chemin = SOURCES.relativize(fichier).toString();
				if (EXEMPTS.stream().anyMatch(chemin::startsWith)
						|| EXEMPTS.contains(chemin)) {
					continue;
				}
				String source = Files.readString(fichier, StandardCharsets.UTF_8);
				// Le bloc de commentaires est retiré AVANT : c'est là que
				// vivent les raisons, et une raison a le droit de dire
				// « clinique ».
				String net = source.replaceAll("(?s)/\\*.*?\\*/", "");
				for (String chaine : chainesVisibles(net)) {
					if (MOT.matcher(chaine).find()) {
						fautes.add(chemin + " : « " + chaine + " »");
					}
				}
			}
		}
		assertThat(fautes)
				.as("%d chaîne(s) visible(s) nomment encore le métier", fautes.size())
				.isEmpty();
	}

	/**
	 * Une exemption qui ne sert plus est une porte laissée ouverte : elle
	 * exempterait le jour où quelqu'un réécrit le fichier.
	 */
	@Test
	@DisplayName("chaque exemption sert encore à quelque chose")
	void chaqueExemptionSertEncore() throws IOException {
		for (String exempt : EXEMPTS) {
			Path cible = SOURCES.resolve(exempt);
			List<Path> fichiers;
			if (Files.isDirectory(cible)) {
				try (Stream<Path> dans = Files.walk(cible)) {
					fichiers = dans.filter((p) -> p.toString().endsWith(".java")).toList();
				}
			}
			else {
				fichiers = List.of(cible);
			}
			boolean trouve = false;
			for (Path fichier : fichiers) {
				String net = Files.readString(fichier, StandardCharsets.UTF_8)
						.replaceAll("(?s)/\\*.*?\\*/", "");
				trouve = trouve || chainesVisibles(net).stream()
						.anyMatch((c) -> MOT.matcher(c).find());
			}
			assertThat(trouve)
					.as("« %s » n'a plus aucune chaîne du métier : retirer son exemption",
							exempt)
					.isTrue();
		}
	}
}
