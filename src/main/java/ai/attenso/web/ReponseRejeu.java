package ai.attenso.web;

/**
 * Ce que le geste de rejeu rend : le slug qui vient d'être rejoué.
 *
 * <p>Rien d'autre n'aurait de sens. La page recharge derrière, et c'est le
 * tableau rechargé qui montre le résultat ; le slug est là pour qu'un appel
 * fait en ligne de commande dise ce qu'il a touché.
 */
public record ReponseRejeu(String slug) {
}
