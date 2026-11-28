import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { motsEnDur, sansBruit } from './aide/mots-en-dur.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const PAGE = 'front/src/garage.jsx';
const APERCU = 'front/src/composants/apercu-file.jsx';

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
    const source = sansBruit(lire(PAGE));
    const ancre = source.indexOf('<p className="mb-4 text-sm text-sur-fond-doux">');
    assert.notEqual(ancre, -1, "l'accroche du héros n'existe plus");
    const accroche = source.slice(ancre, source.indexOf('</p>', ancre));
    assert.match(accroche, /garages?\b/i,
      `l'accroche ne nomme pas le garage : « ${accroche.slice(0, 120)} »`);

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

    const fautes = motsEnDur(PAGE)
      .filter((t) => MOTS_DU_VETERINAIRE.test(t.mot))
      .map((t) => `${t.ligne}: ${t.extrait}`);
    assert.deepEqual(fautes, [],
      'la vitrine garage parle du monde vétérinaire');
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
   * Le partage est la raison pour laquelle cette page ne duplique pas 350
   * lignes de mise en page : l'en-tête, le pied, la section « Où en est
   * Attenso » et les tracés d'icônes viennent de la vitrine vétérinaire, avec
   * les raisons qui y sont commentées. Si le partage se défait, les deux
   * pages divergeront en silence.
   */
  it('partage le chrome de la vitrine vétérinaire', () => {
    const source = lire(PAGE);
    for (const partage of ['Entete', 'Etat', 'Icone', 'Pied', 'ONDE', 'BULLE',
      'COURBE']) {
      assert.match(source, new RegExp(`\\b${partage}\\b`),
        `${partage} n'est plus repris de la vitrine : les deux pages divergeront`);
    }
    assert.match(source, /from '\.\/vitrine\.jsx'/,
      'la page ne reprend plus rien de la vitrine vétérinaire');
  });
});
