package ai.attenso.inscription;

/**
 * Un métier hors de l'énuméré est posté à l'inscription.
 *
 * <p>Refusé AVANT l'écriture, et pas laissé à la contrainte de la base : un
 * locataire dont le métier ne se relit pas est inutilisable — l'interface ne
 * saurait plus quoi lui dire — et une violation de contrainte ne rendrait au
 * client qu'une erreur serveur, là où c'est sa demande qui est fautive.
 */
public class MetierInconnu extends RuntimeException {

	public MetierInconnu(String valeur) {
		super("métier inconnu : " + valeur);
	}
}
