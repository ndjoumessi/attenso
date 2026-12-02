import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { motsEnDur, sansBruit } from './aide/mots-en-dur.js';
import { lexique } from '../../../front/src/composants/lexique.js';
import { metiersDeLEnumere } from './aide/metiers.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const PAGE = 'front/src/garage.jsx';
const APERCU = 'front/src/composants/apercu-file.jsx';
const COMPOSANT = 'front/src/composants/page-de-metier.jsx';

/**
 * Le bloc d'une figure, BORNÉ à sa propre déclaration.
 *
 * <p>`node --test` ne sait pas importer un `.jsx` — c'est pourquoi tous les
 * tests de ce dépôt lisent le source. Et la fenêtre est bornée parce que le
 * fichier porte LES DEUX figures : sans borne, « Chat stressé en caisse » de
 * la figure vétérinaire ferait rougir la garde sur celle du garage, ou pire,
 * la satisferait.
 */
function figure(nom) {
  const source = sansBruit(lire(APERCU));
  const debut = source.indexOf(`export const ${nom} = {`);
  assert.notEqual(debut, -1, `la figure ${nom} n'existe plus`);
  const fin = source.indexOf('\n};', debut);
  assert.notEqual(fin, -1, `la figure ${nom} n'est pas fermée`);
  return source.slice(debut, fin);
}
const MOTS_DU_VETERINAIRE =
  /cliniqu[a-zé]*|animal|animaux|esp[èe]ces?|v[ée]t[ée]rinaires?|consultations?/i;

describe('la vitrine garage', () => {
  /**
   * Déclarée dans les DEUX listes, et dérivées des fichiers plutôt que
   * recopiées : une page absente de `vite.config.js` ne serait pas construite,
   * et absente de `prerender.mjs` elle serait servie en coquille React vide —
   * un prospect sur un réseau lent n'y lirait rien.
   */
  it('est déclarée dans la construction et dans le pré-rendu', () => {
    assert.match(lire('front/vite.config.js'),
      /garage: resolve\(import\.meta\.dirname, 'app\/garage\.html'\)/,
      "la page n'est pas une entrée de construction : elle ne sera pas bâtie");
    assert.match(lire('front/prerender.mjs'),
      /nom: 'garage', composant: 'Garage', source: 'src\/garage\.jsx'/,
      "la page n'est pas pré-rendue : elle serait servie vide");
    assert.match(lire('src/main/java/ai/attenso/web/ControleurPages.java'),
      /@GetMapping\("\/garage"\)/,
      "aucune route ne sert la page");
  });

  /**
   * Le pré-rendu tourne à la CONSTRUCTION, sans serveur et sans navigateur.
   * Une page qui lirait une requête, le stockage ou `location` y échouerait —
   * ou, pire, rendrait un HTML qui diverge de ce que le client reconstruit.
   * Celle-ci est déclarée `hydrate: false` : elle ne charge aucun JavaScript,
   * donc le moindre état la rendrait muette pour de bon.
   */
  it('ne lit aucune donnée : le pré-rendu suffit', () => {
    const source = sansBruit(lire(PAGE));
    for (const interdit of ['useState', 'useEffect', 'localStorage', 'appel(',
      'location.', 'fetch(']) {
      assert.ok(!source.includes(interdit),
        `la page lit « ${interdit} » : elle n'est plus pré-rendable en HTML pur`);
    }
  });

  /**
   * L'anti-but de la conception : une vitrine qui ne nomme personne ne
   * convainc aucun des deux métiers. Celle-ci doit donc nommer le garage —
   * et ne jamais parler d'animal à un garagiste.
   */
  it('nomme son monde, et jamais celui du vétérinaire', () => {
    // L'accroche, dans une fenêtre BORNÉE à elle-même. Écrite d'abord comme
    // « le source contient “garage” », l'assertion passait au vert alors que
    // l'accroche ne nommait plus personne : le mot restait dans le chemin
    // d'import, dans `FIGURE_GARAGE` et dans `export function Garage`. Un
    // identifiant compté comme preuve d'un texte lu — le même défaut qu'une
    // ligne d'import comptée comme preuve d'un usage.
    // Le surtitre est devenu une DONNÉE le jour où les deux pages ont cessé
    // d'être deux copies : la fenêtre suit donc la clé et non le balisage,
    // qui vit maintenant dans le composant partagé. Elle reste bornée au
    // surtitre seul, ce qui était tout l'objet de la leçon ci-dessus.
    const source = sansBruit(lire(PAGE));
    const ancre = source.indexOf('kicker:');
    assert.notEqual(ancre, -1, "le surtitre du héros n'existe plus");
    const accroche = source.slice(ancre, source.indexOf('\n', ancre));
    assert.match(accroche, /garages?\b/i,
      `le surtitre ne nomme pas le garage : « ${accroche.slice(0, 120)} »`);

    // Et le reste de la page en parle aussi, en TEXTE VISIBLE : `motsEnDur`
    // écarte les identifiants, les routes et les chemins d'import.
    const nommages = motsEnDur(PAGE)
      .filter((t) => /garages?|garagistes?|v[ée]hicules?|interventions?|ateliers?/i
        .test(t.mot));
    // Un PLANCHER et non un compte exact : un compte exact rougirait à chaque
    // retouche de la page sans rien garder de plus. C'est l'accroche,
    // ci-dessus, qui est la garde tranchante ; ce plancher attrape le cas où
    // la page aurait été vidée de son vocabulaire en bloc.
    assert.ok(nommages.length >= 4,
      `la page ne nomme son monde que ${nommages.length} fois en texte visible`);

    // Le PONT vers l'autre vitrine a le droit de nommer l'autre métier :
    // c'est un panneau indicateur, et le taire reviendrait à écrire « Attenso
    // existe aussi pour autre chose ». L'exemption est bornée à cette seule
    // ligne, et le test suivant vérifie que le pont y est bien.
    const pont = source.split('\n').findIndex((l) => l.includes('pont:'));
    assert.notEqual(pont, -1, 'le pont vers la vitrine vétérinaire a disparu');
    const fautes = motsEnDur(PAGE)
      .filter((t) => MOTS_DU_VETERINAIRE.test(t.mot))
      .filter((t) => t.ligne !== pont + 1)
      .map((t) => `${t.ligne}: ${t.extrait}`);
    assert.deepEqual(fautes, [],
      'la vitrine garage parle du monde vétérinaire hors de son panneau');
  });

  /**
   * La figure est dessinée à la main, donc rien ne l'empêche de montrer un
   * chat stressé à un garagiste. Elle vit dans un fichier exempté de la garde
   * transversale — il porte les deux figures —, d'où cette garde-ci.
   */
  it('dessine une file de garage, pas une file de clinique', () => {
    const bloc = figure('FIGURE_GARAGE');
    const trouve = bloc.match(MOTS_DU_VETERINAIRE);
    assert.equal(trouve, null,
      `la figure du garage parle du monde vétérinaire : « ${trouve?.[0]} »`);
    // Les motifs sont ce qui fait attendre dans un atelier, et c'est ce qui
    // distingue une page écrite d'une page transposée.
    assert.match(bloc, /motif: 'Diagnostic à rendre'/,
      "aucun motif ne nomme une situation d'atelier");
    // Et la figure du vétérinaire garde les siens : la borne sert aussi à
    // prouver que ce test ne lit pas l'autre figure.
    assert.match(figure('FIGURE_VETERINAIRE'), /Chat stressé en caisse/,
      'la figure du vétérinaire a perdu ses motifs');
  });

  /**
   * Le partage n'est plus repris : il est STRUCTUREL.
   *
   * <p>Les deux pages étaient identiques à 77 % — 225 lignes en double — et
   * cette garde listait les pièces que la page garage devait « reprendre » de
   * la vitrine vétérinaire. Elle surveillait une divergence que la
   * duplication rendait possible. Depuis, les deux pages ne sont plus que
   * leurs mots : la mise en page vit une seule fois dans `PageDeMetier`, et
   * la divergence n'est plus surveillée, elle est impossible.
   *
   * <p>Ce qui reste à garder, c'est que la page passe bien par le composant
   * au lieu d'avoir reconstitué une copie, et que le composant porte les
   * pièces partagées.
   */
  it('partage le chrome de la vitrine vétérinaire', () => {
    assert.match(lire(PAGE), /<PageDeMetier\b/,
      'la vitrine garage a repris une copie de la mise en page : les deux '
      + 'pages peuvent rediverger');
    const partage = lire(COMPOSANT);
    for (const piece of ['Entete', 'Etat', 'Icone', 'Pied']) {
      assert.match(partage, new RegExp(`<${piece}\\b`),
        `le composant partagé ne rend plus ${piece}`);
    }
    assert.match(partage, /from '\.\.\/vitrine\.jsx'/,
      'le composant partagé ne reprend plus rien de la vitrine');
    // Les tracés d'icônes restent repris PAR LA PAGE : ils voyagent dans ses
    // données, puisque chaque bénéfice porte le sien.
    for (const trace of ['ONDE', 'BULLE', 'COURBE']) {
      assert.match(lire(PAGE), new RegExp(`\\b${trace}\\b`),
        `${trace} n'est plus repris de la vitrine`);
    }
  });

  /**
   * Les deux vitrines se répondent.
   *
   * <p>Livrée seule, `/garage` n'était atteignable qu'en tapant son adresse :
   * rien dans tout le produit n'y menait. Une seconde vitrine que personne ne
   * trouve ne sert à rien — et c'est la même leçon que le lien de connexion a
   * apprise ici, quand un client est resté « devant une vitrine sans porte ».
   *
   * <p>La garde exige le pont DANS LE HÉROS et non n'importe où : au pied de
   * page, personne ne le lit. La fenêtre s'arrête donc au premier `<Bande`,
   * qui ouvre la section suivante.
   */
  it('mènent chacune à l\'autre, et depuis le héros', () => {
    const ponts = [
      ['front/src/veterinaire.jsx', '/garage', 'garagiste'],
      [PAGE, '/veterinaire', 'vétérinaire'],
    ];
    // Le PLACEMENT est garanti une fois pour toutes : la balise vit dans le
    // héros du composant partagé, donc aucune page ne peut la déposer au pied
    // de page, où personne ne la lit. La fenêtre s'arrête au premier `<Bande`,
    // qui ouvre la section suivante.
    const partage = sansBruit(lire(COMPOSANT));
    const heros = partage.slice(0, partage.indexOf('<Bande'));
    assert.notEqual(heros.length, 0, 'le héros partagé est introuvable');
    assert.match(heros, /<AutreMetier\b[^>]*\/>/,
      'le héros partagé ne rend plus le pont vers l\'autre vitrine');

    // La DESTINATION reste propre à chaque page : c'est un de ses mots.
    for (const [chemin, cible, qui] of ponts) {
      const source = sansBruit(lire(chemin));
      const pont = source.match(/pont:\s*\{[^}]*\}/);
      assert.ok(pont, `${chemin} ne mène pas à l'autre vitrine`);
      assert.ok(pont[0].includes(`href: '${cible}'`),
        `${chemin} : le pont ne mène pas à ${cible} — « ${pont[0]} »`);
      assert.ok(pont[0].includes(qui),
        `${chemin} : le pont ne nomme pas à qui il s'adresse`);
    }
  });

  /**
   * Un pont à sens unique laisse l'autre moitié sans retour : quelqu'un qui
   * s'est trompé de page une fois se trompera deux fois.
   */
  it('emploient le même composant, pour ne pas diverger', () => {
    assert.match(lire(COMPOSANT), /<AutreMetier\b/,
      'le pont a quitté le composant partagé : chaque page peut reprendre sa '
      + 'propre version');
    assert.match(lire('front/src/vitrine.jsx'), /export function AutreMetier/,
      'le pont n\'est plus partagé entre les deux pages');
    // Et la page entière, pas seulement le pont : c'est ce qui a remplacé
    // 225 lignes dupliquées.
    for (const page of ['front/src/veterinaire.jsx', PAGE]) {
      assert.match(lire(page), /<PageDeMetier mots=\{MOTS\} \/>/,
        `${page} ne rend plus la page de métier partagée`);
    }
  });

  /**
   * La figure de la vitrine doit montrer le PRODUIT, pas une variante.
   *
   * <p>Trouvé en ouvrant le tableau d'un garage pour de vrai : la vitrine
   * promettait une tuile « Au comptoir » et le produit affichait « En
   * salle », écrit en dur pour les deux métiers. Un garagiste n'a pas de
   * salle, et surtout notre propre page de vente ne montrait pas notre
   * propre écran.
   *
   * <p>La garde relie les deux SOURCES plutôt que d'épingler le mot : c'est
   * leur accord qui est la propriété, comme pour le libellé du champ de
   * connexion cité par la page d'inscription.
   */
  /**
   * La maquette de CHAQUE métier parle sa langue, et promet ce que le produit
   * tient.
   *
   * <p><strong>Pourquoi cette garde boucle désormais sur l'énuméré.</strong>
   * Elle nommait deux figures. Le troisième métier a donc réutilisé
   * `FIGURE_GARAGE`, et sa page de vente a livré « Intervention médiane »,
   * « Diagnostic à rendre » et « Restitution » à un contrôleur technique —
   * trois mots d'atelier — tout en promettant « Les contre-visites, devant »
   * dans ses bénéfices. La page était honnête, la maquette ne l'était pas :
   * exactement le défaut que l'en-tête de `MotifsParMetierTest` raconte avoir
   * déjà payé, vu de l'autre côté.
   *
   * <p>Les motifs sont contrôlés contre `MotifDao.PAR_METIER`, lu dans le
   * source Java : une maquette ne doit pas montrer un motif que le produit ne
   * pose pas.
   */
  it('dessine, pour chaque métier, la tuile et les motifs du produit', () => {
    for (const metier of metiersDeLEnumere()) {
      const nom = `FIGURE_${metier.toUpperCase().replace(/-/g, '_')}`;
      const bloc = figure(nom);
      const { phrases } = lexique(metier);

      const tuiles = [...bloc.matchAll(/\['([^']+)',\s*'[^']*'\]/g)].map((m) => m[1]);
      assert.ok(tuiles.length >= 3, `${nom} : ${tuiles.length} tuile(s) lue(s)`);
      assert.equal(tuiles[0], phrases.compteurPresents,
        `${nom} annonce une tuile que le tableau de « ${metier} » n'affiche pas`);
      assert.equal(tuiles[2], phrases.medianePriseEnCharge,
        `${nom} annonce « ${tuiles[2]} » là où le tableau de « ${metier} » `
        + `affiche « ${phrases.medianePriseEnCharge} »`);

      // Aucun mot d'un AUTRE métier dans la maquette.
      //
      // Et non « seulement des motifs par défaut » : la figure vétérinaire
      // montre « Chat stressé en caisse », qu'une clinique crée elle-même, et
      // c'est légitime — une maquette a le droit de montrer un motif réaliste.
      // Ce qu'elle n'a pas le droit de faire, c'est parler la langue du voisin.
      const sansAccent = (t) => t.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
      const texte = sansAccent(bloc);
      const etrangers = metiersDeLEnumere()
        .filter((autre) => autre !== metier)
        .flatMap((autre) => {
          const m = lexique(autre).mots;
          return [m.priseEnCharge.nom, m.objet.nom, m.etablissement.nom,
            m.professionnel.nom];
        })
        .filter((mot) => !Object.values(lexique(metier).mots)
          .some((propre) => sansAccent(propre.nom) === sansAccent(mot)))
        .filter((mot) => texte.includes(sansAccent(mot)));

      assert.deepEqual([...new Set(etrangers)], [],
        `${nom} parle la langue d'un autre métier : un prospect de `
        + `« ${metier} » lirait ces mots-là dans la maquette qu'on lui montre`);
    }
  });
});
