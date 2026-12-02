package ai.attenso.carnet;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Un animal tel que la LISTE du tableau de bord le montre : ses identités, et
 * l'essentiel de son carnet.
 *
 * <p><strong>Pourquoi ce record existe à côté de {@link Animal}.</strong> La
 * liste rendait exactement {@code Animal} — nom, espèce, jeton — pendant que le
 * carnet PUBLIC, celui que le propriétaire ouvre en scannant le QR, rendait
 * chaque vaccin avec sa date et son rappel. Le professionnel en voyait donc
 * MOINS que son client, et ne pouvait pas dire d'un coup d'œil quel animal est
 * bientôt à rappeler — alors que le produit connaît ces échéances, puisqu'il en
 * envoie les rappels par SMS.
 *
 * <p>Un record à part plutôt que deux composants de plus sur {@code Animal} :
 * {@code Animal} est relu aussi par le carnet public et par la création, où un
 * nombre de vaccins et une échéance n'auraient aucun sens et vaudraient
 * {@code 0} et {@code null} — un zéro qui ment est pire qu'une absence.
 *
 * @param vaccins le NOMBRE de vaccins du carnet, celui sans date de rappel
 *        compris : il est au carnet, il se compte.
 * @param prochainRappel l'échéance la plus PROCHE, pas la dernière saisie —
 *        c'est elle qui décide s'il faut agir. {@code null} quand aucun vaccin
 *        n'a de rappel. Une date passée est rendue telle quelle : un rappel en
 *        retard est l'information la plus utile de cette liste, et la masquer
 *        reviendrait à cacher le seul cas qui demande un geste.
 */
public record AnimalEnListe(UUID id, String nom, String espece, String telephoneE164,
		String jetonCarnet, boolean actif, int vaccins, LocalDate prochainRappel) {

	public boolean carnetOuvert() {
		return actif && jetonCarnet != null;
	}
}
