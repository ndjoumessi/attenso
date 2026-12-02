package ai.attenso.priorite;

import ai.attenso.tenant.Metier;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Les motifs de priorité d'une clinique. */
@Repository
public class MotifDao {

	/**
	 * Les motifs posés à l'installation, PAR MÉTIER.
	 *
	 * <p>C'était une liste unique, et c'était la cinquième face du miroir du
	 * métier — celle que la garde des quatre autres avait manquée. Un garage
	 * neuf recevait « Personne âgée » et « Personne handicapée », et rien de
	 * son travail : sa propre vitrine promet pourtant qu'« un véhicule
	 * immobilisé passe devant en un geste ». La page de vente était honnête,
	 * le produit ne tenait pas.
	 *
	 * <p>Les deux motifs de personne du cahier des charges (EF-407) restent
	 * dans TOUS les métiers. Ils avaient l'air d'être du vocabulaire de
	 * clinique, et c'est ce qui a fait croire un moment qu'il fallait les
	 * remplacer chez le garagiste : ils n'en sont pas. Une personne âgée
	 * attend aussi au comptoir d'un atelier. Ce qui manquait au garage
	 * n'était pas de perdre ces deux-là, c'était d'avoir celui de son métier.
	 *
	 * <p>Cette face échoue plus silencieusement que les quatre autres : un
	 * métier absent d'{@code ENSEIGNE} faisait un {@code NullPointerException}
	 * au démarrage, donc on le savait. Un métier absent d'ici ne casse rien —
	 * l'accueil ouvre juste un écran de priorités qui ne parle pas de son
	 * travail. D'où {@code MotifsParMetierTest}, qui boucle sur l'énuméré.
	 */
	/*
	 * Visible dans le paquet, et c'est délibéré : {@code MotifsParMetierTest}
	 * lit ses CLÉS. Écrite d'abord comme « defauts(metier) n'est jamais vide »,
	 * la garde ne pouvait pas rougir — le repli ci-dessous garantit une liste
	 * non vide pour n'importe quelle valeur, y compris un métier sans entrée.
	 * Mesuré : l'entrée du garage retirée, la garde restait verte. Lire les
	 * clés est la seule façon de voir le trou que le repli masque.
	 */
	static final Map<Metier, List<String>> PAR_METIER = Map.of(
			Metier.VETERINAIRE, List.of("Personne âgée", "Personne handicapée"),
			Metier.GARAGE, List.of("Véhicule immobilisé", "Personne âgée",
					"Personne handicapée"),
			// « Contre-visite » est le motif que ce métier seul justifie : 19,3 %
			// des véhicules repassent, d'après le bilan annuel VL 2025 de
			// l'UTAC-OTC. Un client qui revient une seconde fois passe devant.
			// « Professionnel » vise les flottes et les garages qui amènent les
			// véhicules de leurs clients, dont la journée est plus contrainte.
			Metier.CONTROLE_TECHNIQUE, List.of("Contre-visite", "Professionnel",
					"Personne âgée", "Personne handicapée"));

	/**
	 * Les motifs d'un métier, ceux du vétérinaire quand il est inconnu.
	 *
	 * <p>Même repli que {@code lexique(metier)} côté front, et pour la même
	 * raison : le vétérinaire est le métier installé. Un locataire neuf dont
	 * le métier serait illisible doit recevoir des motifs utilisables, pas un
	 * écran vide — une ceinture, pas une excuse, la garde du haut restant ce
	 * qui empêche d'ajouter un métier sans les siens.
	 */
	public static List<String> defauts(Metier metier) {
		// Le test du repli a trouvé que `getOrDefault` seul NE SUFFIT PAS :
		// `Map.of` rejette les clés nulles et lève un NullPointerException à la
		// lecture, pas seulement à l'écriture. La ceinture écrite pour éviter
		// un NPE en aurait donc posé un. Le cas nul est traité en premier.
		if (metier == null) {
			return PAR_METIER.get(Metier.VETERINAIRE);
		}
		return PAR_METIER.getOrDefault(metier, PAR_METIER.get(Metier.VETERINAIRE));
	}

	private static final String COLONNES = "id, libelle, rang, ordre, actif";

	private final JdbcTemplate jdbc;

	public MotifDao(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Ceux que l'accueil peut choisir : les actifs, dans l'ordre voulu. */
	public List<MotifPriorite> actifs(UUID tenantId) {
		return jdbc.query("SELECT " + COLONNES + " FROM motif_priorite "
				+ "WHERE tenant_id = ? AND actif ORDER BY ordre, libelle",
				MotifDao::lire, tenantId);
	}

	/** Tous, actifs ou non : c'est l'écran de réglage qui les montre. */
	public List<MotifPriorite> tous(UUID tenantId) {
		return jdbc.query("SELECT " + COLONNES + " FROM motif_priorite "
				+ "WHERE tenant_id = ? ORDER BY ordre, libelle", MotifDao::lire, tenantId);
	}

	public Optional<MotifPriorite> actifParId(UUID tenantId, UUID id) {
		return jdbc.query("SELECT " + COLONNES + " FROM motif_priorite "
				+ "WHERE tenant_id = ? AND id = ? AND actif", MotifDao::lire, tenantId, id)
				.stream().findFirst();
	}

	public UUID ajouter(UUID tenantId, String libelle, short rang, short ordre) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO motif_priorite (id, tenant_id, libelle, rang, ordre)
				VALUES (?, ?, ?, ?, ?)
				""", id, tenantId, libelle.trim(), rang, ordre);
		return id;
	}

	/**
	 * Désactive plutôt que supprimer : les tickets déjà émis portent le
	 * libellé en clair, mais l'historique des réglages a une valeur quand on
	 * se demande pourquoi la file était dans cet ordre-là ce jour-là.
	 */
	public void desactiver(UUID tenantId, UUID id) {
		jdbc.update("UPDATE motif_priorite SET actif = false WHERE tenant_id = ? AND id = ?",
				tenantId, id);
	}

	/** Pose les motifs par défaut d'un établissement neuf, selon son métier. */
	public void poserLesDefauts(UUID tenantId, Metier metier) {
		short ordre = 1;
		for (String libelle : defauts(metier)) {
			ajouter(tenantId, libelle, (short) 5, ordre++);
		}
	}

	private static MotifPriorite lire(java.sql.ResultSet ligne, int i)
			throws java.sql.SQLException {
		return new MotifPriorite(ligne.getObject("id", UUID.class), ligne.getString("libelle"),
				ligne.getShort("rang"), ligne.getShort("ordre"), ligne.getBoolean("actif"));
	}
}
