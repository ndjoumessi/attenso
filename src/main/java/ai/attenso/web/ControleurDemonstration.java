package ai.attenso.web;

import ai.attenso.amorce.RejeuDemonstration;
import ai.attenso.securite.PrincipalPersonnel;
import ai.attenso.tenant.ServiceTenant;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Remettre la démonstration à l'heure, à la demande.
 *
 * <p><strong>Pourquoi un geste, et pas un ordonnanceur de plus.</strong> La
 * file semée est datée de l'instant du semis — c'est
 * {@code AmorceClinique.momentDeLaFile} qui le garantit, et son propre test le
 * tient à la minute. Le rejeu de nuit tombe donc hors horaires, où cet instant
 * retombe sur l'ouverture plus la durée de la file : 10 h 35. La file ne bouge
 * plus ensuite, et à 16 h le tableau montre une salle où tout le monde attend
 * depuis six heures.
 *
 * <p>Rejouer pendant les horaires corrigerait la date et viderait la file sous
 * les yeux de qui la regarde — ce que {@code HeureDuRejeuTest} interdit
 * expressément, et c'est précisément la personne qui fait la démonstration qui
 * la regarde. Ce geste tranche autrement : la file n'est remplacée que quand
 * quelqu'un le demande, juste avant de la montrer.
 *
 * <p>Le rejeu de nuit reste, pour sa raison d'origine : sans lui, une
 * démonstration que personne n'a visitée depuis la veille sert une salle vide.
 *
 * <p><strong>Les verrous ne sont pas ici.</strong> {@link RejeuDemonstration}
 * lit le slug EN BASE sur la ligne qu'il s'apprête à vider, et refuse tout ce
 * qui n'est pas une démonstration connue : c'est lui qui protège, pas ce
 * contrôleur. Le drapeau rendu par {@code /api/compte} ne décide que de
 * l'affichage du bouton.
 */
@RestController
@RequestMapping("/api/demonstration")
public class ControleurDemonstration {

	private final RejeuDemonstration rejeu;

	private final ServiceTenant cliniques;

	public ControleurDemonstration(RejeuDemonstration rejeu, ServiceTenant cliniques) {
		this.rejeu = rejeu;
		this.cliniques = cliniques;
	}

	/**
	 * Vide la démonstration de l'appelant et la ressème à l'instant.
	 *
	 * <p>La grâce passée est {@code null}, donc celle que la clinique porte en
	 * base et non {@code attenso.amorce.delai-grace-secondes}, qui ne vise
	 * qu'une installation. Aligner la grâce d'une démonstration parce qu'on
	 * remet sa file à l'heure serait un effet de bord que personne n'a demandé.
	 * Même geste que la tâche de nuit, pour la même raison.
	 *
	 * <p>Le slug vient du jeton et d'aucun paramètre : on ne rejoue que sa
	 * propre clinique, jamais celle d'un autre.
	 */
	@PostMapping("/rejouer")
	public ReponseRejeu rejouer(@AuthenticationPrincipal PrincipalPersonnel principal) {
		String slug = cliniques.slugDe(principal.tenantId());
		if (!rejeu.rejouer(slug, null)) {
			throw new RejeuRefuse();
		}
		return new ReponseRejeu(slug);
	}
}
