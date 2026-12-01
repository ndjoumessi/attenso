package ai.attenso.courriel;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Deux propriétés qui ne vivent pas dans du code Java, et que rien d'autre ne
 * garde.
 *
 * <p><strong>Les trois délais d'attente SMTP.</strong> Sans eux JavaMail attend
 * indéfiniment. Mesuré en production le 2026-12-01 : une connexion qui
 * n'aboutit pas immobilise l'exécuteur différé de la demande d'oubli deux
 * minutes et demie, et les demandes suivantes font la queue derrière. Les
 * délais avaient été posés par variables d'environnement, donc dans un endroit
 * qu'une réinstallation n'hérite pas — c'est ce passage dans le fichier que
 * cette garde protège.
 *
 * <p><strong>Le nom du prestataire dans la politique de confidentialité.</strong>
 * La page ne listait que trois destinataires et aucun prestataire de courriel.
 * Appeler une API d'envoi sans l'y nommer rendrait la page fausse, et la
 * fausseté d'une page légale ne se voit pas à l'exécution.
 */
class ReglagesCourrielTest {

	private static final Path REGLAGES = Path.of("src/main/resources/application.properties");

	private static final Path POLITIQUE = Path.of("front/contenu/confidentialite.html");

	/** Le défaut doit être un entier de millisecondes, pas une valeur vide. */
	private static final Pattern DELAI = Pattern.compile(
			"^spring\\.mail\\.properties\\.mail\\.smtp\\.(connectiontimeout|timeout|writetimeout)"
					+ "=\\$\\{[A-Z_]+:(\\d+)}$",
			Pattern.MULTILINE);

	private static String lire(Path chemin) throws Exception {
		return Files.readString(chemin, StandardCharsets.UTF_8);
	}

	@Test
	@DisplayName("les trois délais SMTP sont dans le fichier, avec un défaut non nul")
	void lesTroisDelaisSontPerennises() throws Exception {
		Matcher m = DELAI.matcher(lire(REGLAGES));

		java.util.List<String> trouves = new java.util.ArrayList<>();
		while (m.find()) {
			trouves.add(m.group(1));
			assertThat(Integer.parseInt(m.group(2)))
					.as("le délai %s doit être strictement positif : « 0 » vaut "
							+ "« attendre indéfiniment » chez JavaMail", m.group(1))
					.isPositive();
		}

		assertThat(trouves)
				.as("aucun délai lu : le motif est cassé, et la garde passerait "
						+ "sur un fichier qui n'en contient aucun")
				.containsExactlyInAnyOrder("connectiontimeout", "timeout", "writetimeout");
	}

	@Test
	@DisplayName("le transport par défaut reste SMTP : aucune installation ne bascule seule")
	void leTransportParDefautResteSmtp() throws Exception {
		assertThat(lire(REGLAGES))
				.as("un défaut « brevo » ferait appeler un prestataire à une "
						+ "installation qui ne l'a pas choisi")
				.contains("attenso.courriel.transport=${COURRIEL_TRANSPORT:smtp}");
	}

	/**
	 * Le nom d'expéditeur a un DÉFAUT, et c'est le point : il doit fonctionner
	 * sans que personne ait à poser une variable. Sans domaine authentifié,
	 * c'est la seule part de l'identité d'expéditeur qu'on maîtrise.
	 */
	@Test
	@DisplayName("le nom d'expéditeur a un défaut non vide")
	void leNomDExpediteurAUnDefaut() throws Exception {
		java.util.regex.Matcher m = java.util.regex.Pattern.compile(
				"^attenso\\.courriel\\.nom=\\$\\{[A-Z_]+:([^}]*)}$",
				java.util.regex.Pattern.MULTILINE).matcher(lire(REGLAGES));

		assertThat(m.find())
				.as("ligne « attenso.courriel.nom » introuvable : le motif est cassé")
				.isTrue();
		assertThat(m.group(1).trim())
				.as("un défaut vide laisserait les courriels partir sans nom, "
						+ "donc sous un sous-domaine numérique de brevosend.com")
				.isNotEmpty();
	}

	/**
	 * Bornée à la liste des destinataires, délibérément : « Brevo » présent
	 * n'importe où dans la page ne prouverait pas qu'il est déclaré comme
	 * destinataire des données.
	 */
	@Test
	@DisplayName("la politique nomme le prestataire de courriel parmi les destinataires")
	void laPolitiqueNommeLePrestataire() throws Exception {
		String page = lire(POLITIQUE);
		int debut = page.indexOf("<h2>Qui d'autre y a accès</h2>");
		assertThat(debut)
				.as("section « Qui d'autre y a accès » introuvable : la garde "
						+ "lirait la page entière et passerait pour de mauvaises raisons")
				.isNotNegative();
		int fin = page.indexOf("</dl>", debut);
		assertThat(fin).isGreaterThan(debut);
		String destinataires = page.substring(debut, fin);

		assertThat(destinataires)
				.as("l'envoi par API appelle un tiers : il doit figurer dans la liste")
				.contains("<dt>Prestataire d'envoi de courriels</dt>")
				.contains("Brevo");
	}
}
