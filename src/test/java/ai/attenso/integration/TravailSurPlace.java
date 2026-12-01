package ai.attenso.integration;

import ai.attenso.courriel.TravailDiffere;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Un exécuteur qui exécute sur place, pour TOUS les tests d'intégration.
 *
 * <p>Il existait déjà, mais dans deux classes seulement sur une vingtaine. Les
 * autres laissaient le vrai exécuteur applicatif de Spring lancer leur travail
 * différé — et ce travail SURVIVAIT à son test.
 *
 * <p><strong>Ce que ça coûtait.</strong> Le {@code TRUNCATE} de
 * {@link SocleIntegration#preparerLeSocle()} tourne sur une connexion séparée,
 * en propriétaire, et prend un verrou exclusif sur six tables. Une tâche lancée
 * par la classe précédente, encore en train d'écrire dans {@code utilisateur}
 * ou {@code tenant}, entrait en blocage mortel avec lui : « deadlock
 * detected ». Trois CI rouges le 2026-12-01, sur trois classes différentes
 * dont aucune n'avait de rapport avec le code modifié.
 *
 * <p>Les tests d'intégration sont SÉQUENTIELS — vérifié, aucun parallélisme
 * Surefire. L'asynchrone était donc la seule chose qui pouvait tourner pendant
 * un nettoyage.
 *
 * <p>Ce que ça change pour un test : la demande d'oubli travaille hors du fil
 * de la requête, c'est ce qui rend son temps de réponse constant et donc muet
 * sur l'existence du compte. Les tests, eux, ont besoin de savoir que c'est
 * fini avant de regarder. Aucun ne dépend de l'inverse.
 */
@TestConfiguration
public class TravailSurPlace {

	@Bean
	@Primary
	TravailDiffere travailSurPlace() {
		return Runnable::run;
	}
}
