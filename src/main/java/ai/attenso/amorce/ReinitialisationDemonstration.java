package ai.attenso.amorce;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * La commande de DÉMARRAGE qui rejoue la démonstration : un passage, sur la
 * clinique que la configuration désigne.
 *
 * <p>La mécanique — effacement chirurgical, semis, transaction unique, verrou
 * du slug lu en base — vit dans {@link RejeuDemonstration}, partagée avec le
 * rejeu quotidien. Ce qui reste ici, ce sont les verrous propres à la commande.
 *
 * <p><strong>Elle détruit des données. Trois verrous, cumulatifs.</strong>
 * <ol>
 * <li>Le bean n'existe que si {@code attenso.amorce.reinitialiser} est vrai
 *     (fausse par défaut). C'est la condition de classe ci-dessous, et rien
 *     d'autre : relire la propriété dans {@link #run} serait du code mort,
 *     toujours vrai là où il est lu (c'était le défaut de l'ancien
 *     {@code if (proprietes.active())} d'{@link AmorceClinique}). Ce verrou-là
 *     est donc tenu par un test qui interroge le conteneur, pas par un
 *     {@code if}.</li>
 * <li>{@code attenso.amorce.demonstration} doit être vrai aussi. Ce n'est PAS
 *     une condition de classe, donc ce {@code if} est vivant : le bean existe
 *     bien avec {@code demonstration} à faux.</li>
 * <li>Le slug visé doit appartenir aux démonstrations connues, lu <em>en base</em>
 *     sur la ligne qu'on s'apprête à vider, et pas seulement dans la
 *     configuration : {@code slug=cerisiers} avec les deux autres verrous posés
 *     ne vide pas une vraie clinique. Ce verrou-là est celui de
 *     {@link RejeuDemonstration#estUneDemonstration(String)}.</li>
 * </ol>
 *
 * <p>Chaque refus est journalisé en {@code WARN} avec sa raison, et ne touche
 * à rien — ceux du service portent son journal à lui, ce que le décor de test
 * couvre en écoutant le paquet entier.
 *
 * <p>Elle passe avant {@link AmorceClinique} : sur une base neuve elle ne
 * trouve rien à vider et le semis d'installation s'en charge ; sur une clinique
 * existante, {@code run} d'{@link AmorceClinique} sort ensuite au garde-fou du
 * slug.
 *
 * <p><strong>Un passage, et c'est sa limite.</strong> La démonstration semée
 * est datée du jour : le lendemain, sa file du jour est vide, et
 * {@code semerLaDemonstration} refuse de ressemer tant que des tickets
 * existent. Mesuré en production le 2026-12-02 : la démonstration installée le
 * 24 novembre servait une salle vide depuis le 25, et un écran Mesure sans la
 * moindre mesure. C'est {@link TacheRejeuDemonstration} qui répond à ça.
 */
@Component
@ConditionalOnProperty(name = "attenso.amorce.reinitialiser", havingValue = "true")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReinitialisationDemonstration implements ApplicationRunner {

	private static final Logger JOURNAL = LoggerFactory
			.getLogger(ReinitialisationDemonstration.class);

	private final ProprietesAmorce proprietes;

	private final RejeuDemonstration rejeu;

	public ReinitialisationDemonstration(ProprietesAmorce proprietes, RejeuDemonstration rejeu) {
		this.proprietes = proprietes;
		this.rejeu = rejeu;
	}

	@Override
	public void run(ApplicationArguments arguments) {
		if (!proprietes.demonstration()) {
			JOURNAL.warn("réinitialisation REFUSÉE, rien n'a été touché : {}",
					"attenso.amorce.demonstration n'est pas vrai : ce n'est pas une "
							+ "clinique de démonstration");
			return;
		}
		// Le reste des verrous — l'amorce disponible, le slug désigné, et surtout
		// la ligne EN BASE qui doit être une démonstration connue — vit dans
		// RejeuDemonstration, parce que le rejeu quotidien en a besoin aussi et
		// qu'une copie finirait par diverger de celle-ci.
		rejeu.rejouer(proprietes.slug(), proprietes.delaiGraceSecondes());
	}
}
