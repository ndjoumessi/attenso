package ai.attenso.web;

/**
 * Ce que la tablette retient d'une connexion réussie.
 *
 * <p>Le métier est là pour la même raison que le nom de l'établissement : le
 * tableau de bord s'affiche AVANT d'avoir réussi un appel, et il range les deux
 * dans le stockage local pour pouvoir parler hors réseau. Sans ce champ, un
 * garagiste dont la tablette a perdu le réseau lirait les mots du vétérinaire.
 *
 * @param metier la valeur de base du métier, telle que
 *        {@link ai.attenso.tenant.Metier#valeurBase()} l'écrit
 */
public record ReponseConnexion(String jeton, String role, String clinique, String slug,
		String metier) {
}
