package ai.attenso.amorce;

import ai.attenso.inscription.Slug;
import ai.attenso.tenant.ContexteTenant;
import ai.attenso.tenant.Metier;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Rejoue UNE démonstration : efface ce qu'elle a accumulé, puis ressème la file
 * du jour, la veille, l'agenda et les carnets.
 *
 * <p><strong>Pourquoi ce service existe, alors que le code vivait dans
 * {@link ReinitialisationDemonstration}.</strong> Ce bean-là n'existe que si
 * {@code attenso.amorce.reinitialiser} est vrai — c'est une condition de
 * CLASSE, et c'est bien ainsi pour une commande de démarrage qui détruit. Mais
 * le rejeu quotidien ne peut pas en dépendre : il doit tourner sans que le
 * verrou de démarrage soit levé, sinon chaque déploiement rejouerait la
 * démonstration sous le nez d'un visiteur. Les deux appelants partagent donc la
 * mécanique et gardent chacun son verrou.
 *
 * <p><strong>Elle détruit des données.</strong> Le verrou qui compte est ici :
 * le slug visé doit appartenir aux démonstrations connues, lu <em>en base</em>
 * sur la ligne qu'on s'apprête à vider, et pas seulement dans la configuration.
 * {@code slug=cerisiers} ne vide pas une vraie clinique, quel que soit
 * l'appelant.
 *
 * <p><strong>Chirurgicale.</strong> Aucun {@code TRUNCATE}, aucun
 * {@code DELETE} sur {@code tenant} : les lignes de cette seule clinique, dans
 * l'ordre des clés étrangères (aucune n'a de {@code ON DELETE CASCADE}). Le
 * tout, effacement et semis, dans une seule transaction : un semis qui échoue
 * rend la démonstration d'avant, pas une clinique vide.
 *
 * <p><strong>Le métier vient de la CLINIQUE, pas de la configuration.</strong>
 * {@code semerLaDemonstration} le lisait dans {@code attenso.amorce.metier},
 * ce qui convenait tant qu'il ne servait qu'à l'installation — la clinique
 * qu'on sème est alors celle qu'on vient de créer. Rejouer {@code demo-garage}
 * sous une configuration vétérinaire y aurait planté des motifs de clinique et
 * des carnets de santé. Le même défaut, « Chat stressé en caisse » sur une
 * vitrine qui ne l'a jamais, a déjà coûté une correction.
 */
@Service
public class RejeuDemonstration {

	private static final Logger JOURNAL = LoggerFactory.getLogger(RejeuDemonstration.class);

	/**
	 * Les seuls slugs que ce service accepte de vider.
	 *
	 * <p>Volontairement la MÊME liste que {@link Slug#RESERVES}, et non une
	 * copie : ce qui est effaçable ici doit être exactement ce que l'inscription
	 * refuse de distribuer. Deux listes jumelles finiraient par diverger, et la
	 * divergence ne se verrait qu'au moment où un vrai client perdrait ses
	 * données.
	 *
	 * <p>Une liste CLOSE, et jamais un préfixe. Un {@code demo-%} ferait passer
	 * un vrai locataire nommé {@code demo-dupont} pour une démonstration — et il
	 * en existe un en production, {@code demo-essai}, qui est une vraie
	 * inscription.
	 */
	public static final java.util.Set<String> SLUGS_DE_DEMONSTRATION = Slug.RESERVES;

	/** Si ce slug désigne une démonstration, et donc s'il est effaçable. */
	public static boolean estUneDemonstration(String slug) {
		return Slug.estReserve(slug);
	}

	/** La bande de {@code tenant_delai_grace_positif} (V1__socle.sql). */
	static final int GRACE_MIN_SECONDES = 0;

	static final int GRACE_MAX_SECONDES = 3600;

	/**
	 * La grâce qu'une démonstration porte, faute de valeur configurée : une
	 * heure, c'est-à-dire le maximum que le schéma accepte.
	 *
	 * <p><strong>Pourquoi une démonstration n'a pas la grâce du produit.</strong>
	 * {@code TacheGrace} passe ABSENT tout ticket appelé dont la grâce est
	 * échue — toutes les cinq secondes, sur tous les locataires actifs. Une
	 * démonstration n'y échappe pas, et ne doit pas y échapper : c'est le
	 * produit qu'on montre. Or le semis appelle son ticket une minute avant
	 * l'instant de la file, donc avec les 180 s du produit la ligne « appelé »
	 * disparaît du tableau trois minutes après le semis. Ce n'est pas un réglage
	 * de confort, c'est ce qui rend la file montrable.
	 *
	 * <p><strong>Une heure, et non trente minutes, parce que c'est ce que les
	 * démonstrations portaient déjà.</strong> La valeur vivait dans une variable
	 * d'environnement, {@code ATTENSO_AMORCE_DELAI_GRACE_SECONDES}, posée à 3600
	 * sur l'installation de production — lue non pas dans la configuration, qui
	 * n'était pas consultable, mais DÉDUITE du journal : un rejeu daté, la
	 * référence que {@code momentDeLaFile} en tire, et le passage en ABSENT
	 * observé exactement 3600 s après l'appel. {@code V25} l'avait ramenée à
	 * 1800 en croyant l'allonger depuis 180 ; {@code V26} la remet. La valeur
	 * est ici désormais, et non dans l'environnement : une variable qui décide
	 * de ce qu'on montre à un prospect n'a rien à faire hors du dépôt.
	 *
	 * <p>Elle ne s'applique qu'aux SLUGS de {@link #SLUGS_DE_DEMONSTRATION}, et
	 * non à toute installation portant {@code attenso.amorce.demonstration}. Une
	 * vraie clinique qu'on sème pour un pilote doit garder les 180 s du produit :
	 * sur un vrai comptoir, personne n'attend une heure qu'un absent se
	 * présente, et une heure de grâce y serait un défaut facturé. Le pire que
	 * l'autre sens produise est une démonstration de développement dont la ligne
	 * appelée s'efface — un agacement, pas une facture.
	 *
	 * <p>Égale à {@link #GRACE_MAX_SECONDES}, et ce n'est pas fortuit : le
	 * schéma borne la colonne à 3600 s ({@code tenant_delai_grace_positif}).
	 * Allonger encore la grâce d'une démonstration demanderait de déplacer cette
	 * borne, donc de toucher au produit pour la vitrine — ce qu'il ne faut pas
	 * faire.
	 */
	public static final int GRACE_DEMONSTRATION_SECONDES = 3600;

	/**
	 * Ce qu'on efface, dans l'ordre : les enfants avant leurs parents. Chaque
	 * requête porte {@code tenant_id} en plus du RLS : la première barrière, au
	 * cas où la seconde serait contournée (rôle propriétaire).
	 *
	 * <p>{@code notification} d'abord (elle référence ticket, rendez-vous et
	 * vaccination), {@code creneau} après les rendez-vous, {@code animal} après
	 * ses vaccinations. Les deux journaux en ajout seul ne sont PAS vidés :
	 * leur lien vers un ticket est détaché, la ligne reste.
	 *
	 * <p>{@code motif} n'y est pas non plus, et c'est voulu : les trois motifs
	 * inventés pour la démonstration sont posés à l'INSTALLATION, pas au semis.
	 * Les effacer les ferait disparaître au premier rejeu.
	 */
	private static final List<String> ETAPES = List.of(
			"DELETE FROM notification WHERE tenant_id = ?",
			"DELETE FROM push_abonnement WHERE tenant_id = ?",
			"UPDATE journal_acces SET ticket_id = NULL WHERE tenant_id = ? AND ticket_id IS NOT NULL",
			"UPDATE commande SET ticket_id = NULL WHERE tenant_id = ? AND ticket_id IS NOT NULL",
			"DELETE FROM ticket WHERE tenant_id = ?",
			"DELETE FROM mesure_jour WHERE tenant_id = ?",
			"DELETE FROM rendez_vous WHERE tenant_id = ?",
			"DELETE FROM creneau WHERE tenant_id = ?",
			"DELETE FROM plage_horaire WHERE tenant_id = ?",
			"DELETE FROM vaccination WHERE tenant_id = ?",
			"DELETE FROM animal WHERE tenant_id = ?");

	private final JdbcTemplate jdbc;

	private final ObjectProvider<AmorceClinique> amorce;

	private final TransactionTemplate transaction;

	public RejeuDemonstration(JdbcTemplate jdbc, ObjectProvider<AmorceClinique> amorce,
			TransactionTemplate transaction) {
		this.jdbc = jdbc;
		this.amorce = amorce;
		this.transaction = transaction;
	}

	/**
	 * Rejoue la démonstration portant ce slug, si c'en est une.
	 *
	 * @param slug la clinique visée, telle que la configuration ou la liste des
	 *        démonstrations la nomme
	 * @param graceSecondes la grâce à poser avant le semis, ou {@code null} pour
	 *        laisser à la clinique la sienne. Ce n'est utile qu'à la commande de
	 *        démarrage, qui porte {@code attenso.amorce.delai-grace-secondes} ;
	 *        le rejeu quotidien passe {@code null}, parce qu'aligner trois
	 *        démonstrations sur une seule valeur configurée serait un effet de
	 *        bord que personne n'a demandé.
	 * @return vrai si la démonstration a été rejouée ; faux si elle a été
	 *         refusée ou si la clinique n'existe pas. Chaque refus est
	 *         journalisé avec sa raison, et ne touche à rien.
	 */
	public boolean rejouer(String slug, Integer graceSecondes) {
		if (slug == null || slug.isBlank()) {
			refuser("aucune clinique désignée");
			return false;
		}
		AmorceClinique semeur = amorce.getIfAvailable();
		if (semeur == null) {
			refuser("attenso.amorce.active n'est pas vrai : rien ne pourrait ressemer");
			return false;
		}

		// On lit la base : la configuration dit quelle clinique on VEUT vider, la
		// ligne dit laquelle on viderait.
		List<Map<String, Object>> lignes = jdbc.queryForList(
				"SELECT id, slug, metier FROM tenant WHERE slug = ?", slug);
		if (lignes.isEmpty()) {
			JOURNAL.info("rejeu : la clinique « {} » n'existe pas, rien à vider", slug);
			return false;
		}
		Map<String, Object> clinique = lignes.get(0);
		String enBase = (String) clinique.get("slug");
		if (!estUneDemonstration(enBase)) {
			refuser("la clinique « " + enBase + " » n'est pas une démonstration connue "
					+ SLUGS_DE_DEMONSTRATION + " : une vraie clinique ne se réinitialise pas");
			return false;
		}

		UUID tenantId = (UUID) clinique.get("id");
		// Le métier de la LIGNE, et non celui de la configuration : c'est tout
		// l'objet du paramètre ajouté à semerLaDemonstration.
		Metier metier = Metier.depuisBase((String) clinique.get("metier"));
		// Le tenant se lie AVANT la transaction : la connexion en reçoit le tenant à son
		// acquisition (SourceDonneesCloisonnee), c'est-à-dire à l'ouverture de la
		// transaction, et non au premier ordre SQL.
		ContexteTenant.executer(tenantId, () -> transaction.executeWithoutResult(statut -> {
			// AVANT le semis : le ticket appelé en tire son échéance.
			aligner(tenantId, graceSecondes);
			effacer(tenantId);
			semeur.semerLaDemonstration(tenantId, metier);
		}));
		JOURNAL.info("rejeu : démonstration « {} » ({}) rejouée", enBase, metier.valeurBase());
		return true;
	}

	/**
	 * Aligne la grâce de la clinique sur la valeur demandée, qui ne servait qu'à
	 * la création : le rejeu conserve le locataire, donc sa grâce d'origine. Sans
	 * valeur, la clinique garde la sienne. Une valeur hors de la contrainte du
	 * schéma est bornée plutôt que de faire échouer la transaction, et le dit.
	 */
	private void aligner(UUID tenantId, Integer demandee) {
		if (demandee == null) {
			return;
		}
		int appliquee = Math.max(GRACE_MIN_SECONDES, Math.min(GRACE_MAX_SECONDES, demandee));
		jdbc.update("UPDATE tenant SET delai_grace_secondes = ? WHERE id = ?", appliquee, tenantId);
		if (appliquee != demandee) {
			JOURNAL.warn("rejeu : grâce demandée {} s, appliquée {} s — la contrainte "
					+ "du schéma (tenant_delai_grace_positif) n'accepte que {} à {} s",
					demandee, appliquee, GRACE_MIN_SECONDES, GRACE_MAX_SECONDES);
		}
		else {
			JOURNAL.info("rejeu : grâce de la clinique portée à {} s", appliquee);
		}
	}

	private void effacer(UUID tenantId) {
		for (String requete : ETAPES) {
			jdbc.update(requete, tenantId);
		}
	}

	private static void refuser(String raison) {
		JOURNAL.warn("rejeu REFUSÉ, rien n'a été touché : {}", raison);
	}
}
