package ai.attenso.tenant;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Résolution de la clinique. La table {@code tenant} est volontairement hors
 * RLS : il faut pouvoir résoudre le slug d'un QR code avant de savoir de quel
 * tenant il s'agit.
 */
@Service
public class ServiceTenant {

	private final TenantRepository tenants;

	public ServiceTenant(TenantRepository tenants) {
		this.tenants = tenants;
	}

	@Transactional(readOnly = true)
	public Tenant parSlug(String slug) {
		return tenants.findBySlugAndActifTrue(slug).orElseThrow(() -> new TenantInconnu(slug));
	}

	/**
	 * Résout la clinique depuis le jeton d'appairage de son écran (EF-601).
	 *
	 * <p>L'erreur rendue est la même que pour un slug inconnu — un 404 — et
	 * c'est voulu : distinguer « jeton faux » de « clinique sans écran »
	 * dirait à qui sonde laquelle des deux il vient de toucher.
	 */
	@Transactional(readOnly = true)
	public Tenant parJetonEcran(String jeton) {
		if (jeton == null || jeton.isBlank()) {
			throw new TenantInconnu("écran");
		}
		return tenants.findByJetonEcranAndActifTrue(jeton)
				.orElseThrow(() -> new TenantInconnu("écran"));
	}

	@Transactional(readOnly = true)
	public Tenant parId(UUID id) {
		return tenants.findById(id)
				.filter(Tenant::actif)
				.orElseThrow(() -> new TenantInconnu(id.toString()));
	}

	/**
	 * Le métier d'un locataire, SANS exiger qu'il soit actif.
	 *
	 * <p>Pour les écrans qui doivent parler même à un locataire désactivé.
	 * Un abonnement qui s'arrête pose {@code actif = false} sans révoquer les
	 * sessions ouvertes : la tablette garde un jeton valide, et son gérant
	 * doit pouvoir ouvrir « Mon compte » pour changer son mot de passe. Lire
	 * le métier par {@link #parId} y aurait rendu un 404 là où il n'y en avait
	 * pas avant.
	 *
	 * <p>Rien d'autre que le métier ne sort d'ici : ce n'est pas une porte
	 * dérobée vers un locataire fermé, c'est le mot qu'on emploie pour lui
	 * parler.
	 */
	@Transactional(readOnly = true)
	public Metier metierDe(UUID id) {
		return tenants.findById(id).map(Tenant::metier).orElse(Metier.VETERINAIRE);
	}

	/**
	 * Le slug d'un locataire, SANS exiger qu'il soit actif, et {@code null}
	 * quand la ligne n'existe pas.
	 *
	 * <p>Même raison que {@link #metierDe}, et elle vaut d'être répétée : « Mon
	 * compte » reste ouvert à une clinique dont l'abonnement s'est arrêté, donc
	 * tout ce que cette page lit doit survivre à {@code actif = false}. Passer
	 * par {@link #parId} y rendrait un 404 là où il n'y en avait pas.
	 *
	 * <p>Un slug n'est pas un secret : il est imprimé sur l'affiche qui porte
	 * le QR code.
	 */
	@Transactional(readOnly = true)
	public String slugDe(UUID id) {
		return tenants.findById(id).map(Tenant::slug).orElse(null);
	}
}
