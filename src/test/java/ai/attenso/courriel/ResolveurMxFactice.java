package ai.attenso.courriel;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Un résolveur qui ne demande rien à personne.
 *
 * <p>Sans lui, {@code VeilleComptesRecuperables} — un {@code ApplicationRunner}
 * — ferait de VRAIES résolutions DNS au démarrage de chaque test
 * d'intégration. Les tests dépendraient alors du réseau, de la configuration
 * DNS de la machine et du jour, et paieraient deux secondes de délai par
 * domaine muet. C'est précisément ce que l'interface existe pour éviter.
 *
 * <p>Rend {@code JOIGNABLE} par défaut : le cas normal, et celui qui ne
 * journalise rien.
 */
@TestConfiguration
public class ResolveurMxFactice {

	@Bean
	@Primary
	ResolveurMx resolveurMxFactice() {
		return domaine -> ResolveurMx.Joignabilite.JOIGNABLE;
	}
}
