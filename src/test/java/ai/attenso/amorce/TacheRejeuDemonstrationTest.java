package ai.attenso.amorce;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

/**
 * La BOUCLE de la tâche de nuit, sans base de données.
 *
 * <p>Ce que le rejeu fait d'une démonstration est éprouvé en intégration
 * ({@code RejeuQuotidienIntegrationTest}, sur un vrai PostgreSQL). Ce qui se
 * teste ici, et seulement ici, c'est ce qui arrive quand UNE démonstration
 * tombe en panne : aucune donnée ne peut provoquer cette panne à la demande, et
 * un test d'intégration qui prétendrait la provoquer mentirait sur ce qu'il
 * garde.
 */
class TacheRejeuDemonstrationTest {

	private RejeuDemonstration rejeu;

	private TacheRejeuDemonstration tache;

	private ListAppender<ILoggingEvent> collecteur;

	@BeforeEach
	void preparer() {
		rejeu = mock(RejeuDemonstration.class);
		tache = new TacheRejeuDemonstration(rejeu);
		collecteur = new ListAppender<>();
		collecteur.start();
		((Logger) LoggerFactory.getLogger(TacheRejeuDemonstration.class))
				.addAppender(collecteur);
	}

	@AfterEach
	void ranger() {
		((Logger) LoggerFactory.getLogger(TacheRejeuDemonstration.class))
				.detachAppender(collecteur);
	}

	private List<String> messages() {
		return collecteur.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
	}

	private List<String> slugsVises() {
		ArgumentCaptor<String> vus = ArgumentCaptor.forClass(String.class);
		org.mockito.Mockito.verify(rejeu, org.mockito.Mockito.atLeastOnce())
				.rejouer(vus.capture(), any());
		return new ArrayList<>(vus.getAllValues());
	}

	@Test
	@DisplayName("une démonstration en panne n'emporte pas les autres")
	void unePanneNEmportePasLesAutres() {
		when(rejeu.rejouer(any(), any())).thenReturn(true);
		when(rejeu.rejouer(eq("demo-atelier"), any()))
				.thenThrow(new IllegalStateException("créneau de démonstration plein"));

		tache.rejouerLesDemonstrations();

		// Les trois ont été tentées, celle d'après la panne comprise.
		assertThat(slugsVises()).containsExactlyInAnyOrder("demo", "demo-atelier", "demo-garage");
		assertThat(messages()).as("le compte distingue les rejouées des tombées")
				.anyMatch(m -> m.contains("2 démonstration(s) rejouée(s) et 1 en échec, "
						+ "sur 3 slug(s) réservé(s)"));
		assertThat(messages()).as("et la panne est nommée, sinon elle serait invisible")
				.anyMatch(m -> m.contains("demo-atelier") && m.contains("les autres continuent"));
	}

	@Test
	@DisplayName("l'ordre est trié : deux nuits se comparent sans trier à la main")
	void lOrdreEstTrie() {
		when(rejeu.rejouer(any(), any())).thenReturn(true);

		tache.rejouerLesDemonstrations();

		// `Slug.RESERVES` est un `Set.of`, dont l'ordre d'itération est brouillé
		// par un sel tiré à chaque démarrage de JVM : sans le tri, le journal
		// d'une nuit ne se lirait pas dans le même ordre que celui de la veille.
		assertThat(slugsVises()).containsExactly("demo", "demo-atelier", "demo-garage");
	}

	@Test
	@DisplayName("aucune grâce imposée : la configuration ne vise qu'une installation")
	void aucuneGraceImposee() {
		when(rejeu.rejouer(any(), any())).thenReturn(true);

		tache.rejouerLesDemonstrations();

		ArgumentCaptor<Integer> graces = ArgumentCaptor.forClass(Integer.class);
		org.mockito.Mockito.verify(rejeu, org.mockito.Mockito.times(3))
				.rejouer(any(), graces.capture());
		// Aligner trois démonstrations sur `attenso.amorce.delai-grace-secondes`
		// serait un effet de bord que personne n'a demandé : chacune garde la
		// sienne.
		assertThat(graces.getAllValues()).containsOnlyNulls();
	}

	@Test
	@DisplayName("tout va bien : une ligne par nuit, même sans rien à signaler")
	void uneLigneParNuit() {
		when(rejeu.rejouer(any(), any())).thenReturn(true);

		tache.rejouerLesDemonstrations();

		// Sans cette ligne, « la démo est vide ce matin » ne se distingue pas de
		// « la tâche n'a pas tourné ».
		assertThat(messages())
				.anyMatch(m -> m.equals("rejeu quotidien : 3 démonstration(s) rejouée(s) "
						+ "sur 3 slug(s) réservé(s)"));
	}
}
