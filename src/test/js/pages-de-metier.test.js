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

/**
 * Les sections de la page : TOUTES les balises du `<main>`, dans l'ordre.
 *
 * <p>Bornée sur le `<main>` et non sur la fonction, pour laisser dehors
 * `<Entete />`, qui est du chrome. Et surtout : elle ne filtre RIEN. La
 * version d'avant gardait les balises « par appartenance à la liste des cinq
 * noms attendus », donc une sixième section nommée autrement était invisible
 * aux deux gardes de ce fichier. Mesuré : `<Temoignages />` ajoutée au seul
 * `garage.jsx` laissait la suite verte à 435/435, et les deux gardes
 * déclaraient conformes une page à six bandes divergeant de sa jumelle —
 * exactement les deux propriétés qu'elles portent dans leur nom.
 */
function sectionsDuMain(chemin, composant) {
  const corps = composition(chemin, composant);
  const ouvre = corps.indexOf('<main');
  const ferme = corps.indexOf('</main>');
  assert.ok(ouvre !== -1 && ferme > ouvre,
    `${chemin} : le <main> de ${composant} est introuvable`);
  return [...corps.slice(ouvre, ferme).matchAll(/<([A-Z]\w+)\s*\/>/g)]
    .map((m) => m[1]);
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
      const sections = sectionsDuMain(chemin, composant);
      assert.deepEqual(sections, ['Heros', ...SUITE],
        `${chemin} porte ${sections.length} sections dans son <main> `
        + `(${sections.join(', ')}) au lieu du héros et des cinq attendues`);
    }
  });

  /**
   * Et la MÊME suite dans les deux. Elles partagent leur chrome et leur
   * argumentaire ; n'en resserrer qu'une donnerait deux pages de vente de
   * structures différentes à tenir en parallèle — exactement la divergence
   * que le partage de `Entete`, `Etat` et `Pied` a été écrit pour empêcher.
   */
  it('portent la même suite de sections, dans le même ordre', () => {
    const suites = PAGES.map(([chemin, composant]) =>
      [chemin, sectionsDuMain(chemin, composant)]);
    const [[, reference]] = suites;
    for (const [chemin, suite] of suites) {
      assert.deepEqual(suite, ['Heros', ...SUITE],
        `${chemin} ne suit pas l'ordre du héros et des cinq sections `
        + `(lu : ${suite.join(', ')})`);
      assert.deepEqual(suite, reference,
        `${chemin} diverge de sa jumelle : ${suite.join(', ')}`);
    }
  });

  /**
   * Les titres d'une liste sont PLUS PROFONDS que le titre qui l'introduit.
   *
   * <p>Classe de défaut sans aucune garde dans ce dépôt : rien n'y lisait un
   * niveau de titre. La fusion du coût et des bénéfices avait laissé « Ce que
   * ça change » en `h3` à 30 px et les trois titres de cartes en `h3` à
   * 18 px — frères alors qu'ils sont enfants. À la navigation par titres, la
   * section se lit comme vide, suivie de trois sections sœurs.
   *
   * <p>La propriété gardée est la STRUCTURE, pas la taille. Une première
   * version exigeait « une seule taille par niveau » : elle rougissait sur
   * les titres d'étapes de `Comment`, qui sont des `h3` de 18 px légitimes
   * sous leur `h2`. Elle pinait la mise en forme là où le défaut est dans
   * l'imbrication.
   */
  it('imbriquent les titres de liste sous celui qui les introduit', () => {
    for (const [chemin] of PAGES) {
      const source = sansBruit(lire(chemin));
      const listes = [...source.matchAll(/<(ul|ol)\b[\s\S]*?<\/\1>/g)];
      assert.ok(listes.length >= 2,
        `${chemin} : ${listes.length} liste(s) lue(s), extracteur cassé`);
      for (const liste of listes) {
        const dedans = [...liste[0].matchAll(/<h([1-6])\b/g)].map((m) => +m[1]);
        if (dedans.length === 0) continue;
        const avant = [...source.slice(0, liste.index).matchAll(/<h([1-6])\b/g)];
        assert.notEqual(avant.length, 0,
          `${chemin} : une liste à titres n'est introduite par aucun titre`);
        const introduit = +avant[avant.length - 1][1];
        for (const niveau of dedans) {
          assert.ok(niveau > introduit,
            `${chemin} : une liste introduite par h${introduit} porte des `
            + `h${niveau} — frères au lieu d'enfants, la section se lit vide `
            + 'à la navigation par titres');
        }
      }
    }
  });

  /**
   * La moitié haute de la page change de surface au moins une fois.
   *
   * <p>La conception §5 liste « le fond alterne » parmi les quatre remèdes
   * concrets au « ça ne fait pas sérieux », et constatait que la page ne
   * l'utilisait qu'une fois. Après la fusion, elle ne l'utilisait plus du
   * tout avant la quatrième section : `Benefices` portait `bg-surface-douce`
   * et a disparu en fusionnant, et descendre `Etat` a repoussé la bande
   * contrastée encore plus bas. Mesuré alors : 3 218 px d'un seul fond à
   * 1280 px, 4 463 px à 375 px, soit 6,7 écrans de téléphone sans une seule
   * rupture.
   *
   * <p>La garde s'arrête à `Etat` : au-delà, la bande contrastée et le voile
   * de `Souscrire` tiennent la fin de page, et c'est le HAUT qui était plat.
   */
  it('changent de surface avant la bande contrastée', () => {
    for (const [chemin, composant] of PAGES) {
      const source = sansBruit(lire(chemin));
      const corps = composition(chemin, composant);
      const avantEtat = [...corps.matchAll(/<([A-Z]\w+)\s*\/>/g)]
        .map((m) => m[1]);
      const coupe = avantEtat.indexOf('Etat');
      assert.notEqual(coupe, -1, `${chemin} : la bande contrastée a disparu`);
      const hautes = avantEtat.slice(0, coupe);
      assert.ok(hautes.length >= 3,
        `${chemin} : ${hautes.length} section(s) avant Etat, extracteur cassé`);

      const surfaces = hautes.map((nom) => {
        const i = source.indexOf(`function ${nom}()`);
        if (i === -1) return null;        // section partagée, hors de ce fichier
        const ouvrante = source.slice(i).match(/<(?:Bande|section)\b[^>]*>/);
        return /\bbg-[a-z-]+/.exec(ouvrante?.[0] ?? '')?.[0] ?? '';
      }).filter((v) => v !== null);
      assert.ok(surfaces.length >= 3,
        `${chemin} : ${surfaces.length} surface(s) lue(s), extracteur cassé`);
      assert.ok(surfaces.some((s) => s !== ''),
        `${chemin} : les ${surfaces.length} sections avant la bande `
        + "contrastée partagent un seul fond — c'est la platitude que la "
        + 'conception nomme comme première cause du « ça ne fait pas sérieux »');
    }
  });
});
