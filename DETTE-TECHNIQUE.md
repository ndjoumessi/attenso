# Dette technique

Ce que le code porte et qu'on a choisi de ne pas traiter tout de suite, avec la raison.
Chaque point est vérifié, pas supposé : si une affirmation n'a pas été mesurée, elle le
dit.

**Ce fichier ne contient que de la dette de code.** L'état d'exploitation — ce qui est
activé, branché, configuré — vit hors du dépôt, qui est public. Un inventaire de ce qui
manque en production n'a rien à y faire.

---

## Le miroir du métier n'est gardé que du côté Java

Cinq tests pilotent sur `Metier.values()` : `NomExpediteurTest`, `PrixAfficheTest`,
`RetourDuMetierTest`, `MetierIntegrationTest`, `MotifsParMetierTest`. **Aucun test ne
relie l'énuméré Java au tableau `METIERS` de `front/src/composants/lexique.js`** —
vérifié, aucun fichier de `src/test/java` ne lit `lexique.js`.

Un troisième métier compilerait, passerait toute la suite Java, et le front ne le
connaîtrait pas. À traiter le jour où un troisième métier est envisagé : la conception
le veut « accueilli sans être prévu », ce qui n'est pas le cas aujourd'hui.

## `PrioriteParametrableIntegrationTest` est instable

Jamais élucidé. Piste retenue : contention locale plutôt qu'un défaut du code. Suspect
secondaire relevé en séance : `EnvoiApresCommit`. À surveiller en CI.

## Aucune route de changement de métier

Un locataire converti garderait ses lignes `animal` et `vaccination`. Décision produit,
pas défaut : aucune route de conversion n'existe, et rien ne la réclame encore.

## `front/contenu/confidentialite.html` est réécrit par la construction

Et suivi par git — vérifié, `git ls-files` le retourne. Il salit le diff à chaque
construction.

## Le dépassement est calculé et affiché, jamais facturé

Les 0,15 € la visite au-delà du palier sont calculés par Attenso et montrés à
l'établissement, mais aucun tarif Stripe ne les porte. Tant qu'aucun client ne dépasse,
c'est sans effet ; au premier qui dépasse, c'est du revenu perdu et un affichage qui ne
correspond à rien. Décider : facturer, ou cesser d'afficher.

## Les motifs de démonstration ne sont posés qu'à la création

`AmorceClinique.poserLesMotifsDeDemonstration` ne s'exécute qu'à l'installation d'un
locataire, et `ReinitialisationDemonstration` préserve délibérément les motifs. **Une
démonstration déjà installée ne recevra donc jamais un motif ajouté au code ensuite** —
il faut l'ajouter à la main depuis le produit.

Ce n'est pas un défaut en soi : la réinitialisation est chirurgicale par conception. Mais
c'est contre-intuitif, et ça se découvre au mauvais moment.

## Le slug d'une démonstration vit à deux endroits qui ne se parlent pas

Côté exploitation, `ATTENSO_AMORCE_SLUG` décide quel locataire l'amorce
installe. Côté code, `Slug.RESERVES` décide lequel l'inscription refuse de
distribuer — et, par le même ensemble, lequel la réinitialisation accepte de
vider. **Rien ne relie les deux.**

Installer une démonstration en posant la variable sans toucher au code la laisse
distribuable à un vrai client, et refusée par la commande qui sert à la rejouer.
Aucun test ne peut l'attraper : la variable n'existe qu'en production.

Palliatif en place : la garde d'inscription boucle sur `RESERVES` plutôt que sur
une liste recopiée, donc un slug ajouté au code est gardé sans qu'on y pense. Il
reste à ne pas oublier de l'ajouter.

## L'envoi de courriel est asynchrone, et le diagnostic doit l'être aussi

`ServiceReinitialisation.demander` remet tout à un fil d'exécution — y compris
la recherche de la clinique — pour que la requête reparte en temps constant et
ne trahisse pas, au chronomètre, l'existence d'un compte. Conséquence pour qui
diagnostique : **un journal lu dans la foulée de la requête ne montre rien
encore.** Mesuré le 2026-12-01 : l'échec d'authentification est arrivé six
secondes après le `204`, et une lecture immédiate avait conclu au succès.

Les trois chemins parlent désormais — lien envoyé, clinique inconnue, compte
inconnu — mais il faut toujours **attendre** avant de lire.

## Mineurs de la refonte de la page d'accueil

Tous encore vrais :

- un composant inséré entre `Heros` et `Cout` élargit la fenêtre de `vitrine.test.js` ;
- rien n'empêche de déplacer l'aperçu AVANT les appels à l'action, c'est-à-dire de
  produire le mal que le commentaire nomme ;
- balayages à une seule orthographe (`f.mdp.value = ""`, `aria-hidden={true}`) : faux
  rouges possibles, risque faible parce que le dépôt est homogène ;
- couture d'indentation dans `Connexion.jsx` — le `<form>` a été réindenté, pas ses
  enfants, et aucun formateur dans le dépôt ne rattrape ;
- `Pastille`/`Etiquette` duplique la pastille en ligne du héros alors que `base.jsx` se
  déclare « les primitives de la vitrine » ;
- `coquille.test.js` lit `front/prerender.mjs` en chemin relatif nu ;
- `vite.config.js:39` annonce 48 règles `@property` et 6 `color-mix` ; la feuille en
  porte 53 et 27.

---

## Deux façons dont une garde reste verte sur une propriété fausse

Relevées sur ce dépôt, en plus de celles que l'on connaissait déjà.

**Une garde qui lit par un chemin que le produit n'emprunte pas.** Les gardes de la
démonstration garage lisaient `MotifDao.tous()`. Or aucune route n'appelle `tous()` :
`GET /api/motifs` rend `actifs()`, et c'est la seule porte vers les motifs. La javadoc
de `tous()` annonce un « écran de réglage » qui n'existe pas. Une assertion passant par
une méthode morte peut rester verte pendant qu'un utilisateur voit autre chose.
**Vérifier qu'une garde lit l'état par la même porte que l'utilisateur.**

**Une garde qui n'exige que l'absence.** « Aucun mot vétérinaire parmi les motifs »
passe d'autant mieux qu'il n'y a aucun motif. Couplée à « les défauts du métier sont
là », elle déclarait conforme une démonstration réduite à ses défauts — vide de ce qui
la rend démonstrative. **Une garde d'absence doit être accompagnée d'une garde de
présence.**

Les deux ont été trouvées en regardant un écran, pas en relisant les tests.
