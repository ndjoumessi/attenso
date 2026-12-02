package ai.attenso.equipe;

/**
 * Ce compte a déjà son mot de passe : il n'y a plus d'invitation à renvoyer.
 *
 * <p>Le refus n'est pas une précaution de forme. Renvoyer sur un compte ouvert
 * reviendrait à déclencher une réinitialisation de mot de passe pour quelqu'un
 * d'autre : le gérant couperait l'accès d'une collègue sans qu'elle l'ait
 * demandé. Le geste n'existe que pour « l'invitation n'est jamais arrivée ».
 */
public class InvitationDejaSuivie extends RuntimeException {

	public InvitationDejaSuivie() {
		super("ce compte a déjà choisi son mot de passe");
	}
}
