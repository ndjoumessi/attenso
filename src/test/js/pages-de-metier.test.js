import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { sansBruit } from './aide/mots-en-dur.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const PAGES = [
  ['front/src/veterinaire.jsx', 'Veterinaire'],
  ['front/src/garage.jsx', 'Garage'],
];

/**
 * La suite des cinq sections, dans son ordre.
 *
 * <p>Le coût et les bénéfices sont RÉUNIS : le coût est le problème, les
 * bénéfices sont la réponse, et les séparer sur deux écrans casse
 * l'argument en deux. « Où en est Attenso » descend juste avant la
 * souscription — c'est une levée d'objection, elle appartient au moment de
 * décider, pas au milieu de la démonstration.
 */
const SUITE = ['CoutEtRemede', 'Comment', 'Tarifs', 'Etat', 'Souscrire'];

/** Le corps de la fonction qui compose la page. */
function composition(chemin, composant) {
  const source = sansBruit(lire(chemin));
  const debut = source.indexOf(`export function ${composant}()`);
  assert.notEqual(debut, -1, `${chemin} : ${composant} n'existe plus`);
  return source.slice(debut);
}

describe('les pages de métier', () => {
  /**
   * La page d'accueil a été resserrée pour faire sérieux ; les pages qui
   * VENDENT le sont aussi. Sept sections de même poids sur 4,9 écrans, c'est
   * la platitude qui faisait amateur, et c'est là que l'argument se joue.
   */
  it('tiennent en cinq sections', () => {
    for (const [chemin, composant] of PAGES) {
      const corps = composition(chemin, composant);
      const bandes = corps.match(/<Bande\b/g) ?? [];
      assert.equal(bandes.length, 0,
        `${chemin} : la composition déclare des <Bande> en direct ; elles `
        + 'appartiennent aux sections');
      const sections = [...corps.matchAll(/<([A-Z]\w+)\s*\/>/g)]
        .map((m) => m[1])
        .filter((n) => SUITE.includes(n));
      assert.equal(sections.length, 5,
        `${chemin} porte ${sections.length} sections sur les cinq attendues`);
    }
  });

  /**
   * Et la MÊME suite dans les deux. Elles partagent leur chrome et leur
   * argumentaire ; n'en resserrer qu'une donnerait deux pages de vente de
   * structures différentes à tenir en parallèle — exactement la divergence
   * que le partage de `Entete`, `Etat` et `Pied` a été écrit pour empêcher.
   */
  it('portent la même suite de sections, dans le même ordre', () => {
    const suites = PAGES.map(([chemin, composant]) => [
      chemin,
      [...composition(chemin, composant).matchAll(/<([A-Z]\w+)\s*\/>/g)]
        .map((m) => m[1])
        .filter((n) => SUITE.includes(n)),
    ]);
    for (const [chemin, suite] of suites) {
      assert.deepEqual(suite, SUITE,
        `${chemin} ne suit pas l'ordre des cinq sections`);
    }
  });
});
