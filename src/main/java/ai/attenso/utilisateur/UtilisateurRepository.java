package ai.attenso.utilisateur;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, UUID> {

	Optional<Utilisateur> findByTenantIdAndEmailAndActifTrue(UUID tenantId, String email);

	/**
	 * Les comptes actifs d'une clinique. Lue au démarrage par la veille des
	 * comptes récupérables, DANS le contexte du locataire : hors contexte, le
	 * cloisonnement par <em>row level security</em> ne rendrait rien.
	 */
	java.util.List<Utilisateur> findByTenantIdAndActifTrue(UUID tenantId);
}
