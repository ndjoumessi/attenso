package ai.attenso.web;

import java.util.List;

/**
 * L'écran de la salle d'attente. Ne porte que des numéros : aucune donnée
 * personnelle n'est affichée au mur, donc rien à protéger au-delà du slug de
 * la clinique — c'est pourquoi il n'y a pas de jeton d'appairage.
 */
/**
 * @param metier la valeur de base du métier : la légende sous le grand nombre
 *        le nomme — « consultation en cours » ou « intervention en cours ».
 *        Le mur n'a pas de session, donc le métier ne peut venir que d'ici.
 */
public record VueEcran(String clinique, List<Integer> appeles, List<Integer> prochains,
		long attenteMedianeMinutes, String metier) {
}
