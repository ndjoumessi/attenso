import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { sansBruit } from './aide/mots-en-dur.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const COMPOSANT = 'front/src/composants/page-de-metier.jsx';
const PAGES = [
  ['front/src/veterinaire.jsx', 'Veterinaire'],
  ['front/src/garage.jsx', 'Garage'],
  ['front/src/controle-technique.jsx', 'ControleTechnique'],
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

/**
 * Les sections rendues : TOUTES les balises du `<main>`, dans l'ordre.
 *
 * <p>Bornée sur le `<main>` et non sur la fonction, pour laisser dehors
 * `<Entete />`, qui est du chrome. Et surtout : elle ne filtre RIEN. Une
 * version d'avant gardait les balises « par appartenance à la liste des cinq
 * noms attendus », donc une sixième section nommée autrement était invisible.
 * Mesuré : `<Temoignages />` ajoutée à une page laissait la suite verte à
 * 435/435, et les gardes déclaraient conforme une page à six bandes.
 */
function sectionsDuMain(chemin, composant) {
  const corps = sansBruit(lire(chemin));
  const debut = corps.indexOf(`export function ${composant}(`);
  assert.notEqual(debut, -1, `${chemin} : ${composant} n'existe plus`);
  const ouvre = corps.indexOf('<main', debut);
  const ferme = corps.indexOf('</main>', debut);
  assert.ok(ouvre !== -1 && ferme > ouvre,
    `${chemin} : le <main> de ${composant} est introuvable`);
  return [...corps.slice(ouvre, ferme).matchAll(/<([A-Z]\w+)[\s/>]/g)]
    .map((m) => m[1]);
}

/**
 * Les clés de premier niveau de l'objet `MOTS` d'une page.
 *
 * <p>`node --test` ne sait pas importer un `.jsx`, et ces fichiers en sont :
 * leurs données citent `FIGURE_GARAGE` et les tracés d'icônes, qui vivent
 * dans des modules JSX. La lecture est donc textuelle, et la garde qui s'en
 * sert a été vue rougir sur une clé retirée.
 */
function clesDesMots(chemin) {
  const source = sansBruit(lire(chemin));
  const debut = source.indexOf('export const MOTS = {');
  assert.notEqual(debut, -1, `${chemin} : l'objet MOTS n'existe plus`);
  const fin = source.indexOf('\n};', debut);
  assert.ok(fin > debut, `${chemin} : l'objet MOTS ne se referme pas`);
  return [...source.slice(debut, fin).matchAll(/^ {2}(\w+):/gm)].map((m) => m[1]);
}

describe('les pages de métier', () => {
  /**
   * Elles ne sont plus que leurs MOTS.
   *
   * <p>Elles étaient deux fichiers identiques à 77 % — 225 lignes en double,
   * dont la section du coût à un mot près et `Comment` au commentaire près.
   * La règle était pourtant écrite en tête de `vitrine.jsx` : « ce qui se
   * partage, c'est la mise en page et ses raisons ; ce qui ne se partage pas,
   * ce sont les mots. » Les deux pages faisaient l'inverse.
   *
   * <p>La garde interdit le balisage de section dans une page : c'est ainsi
   * qu'une copie reviendrait, section par section, sans que rien ne rougisse.
   */
  it('ne portent aucune mise en page, seulement leurs mots', () => {
    for (const [chemin] of PAGES) {
      const source = sansBruit(lire(chemin));
      for (const balise of ['<Bande', '<section', '<main', '<h1', '<h2']) {
        assert.ok(!source.includes(balise),
          `${chemin} reprend ${balise} : la mise en page est redescendue dans `
          + 'une page, et les deux vitrines peuvent rediverger');
      }
      assert.match(source, /<PageDeMetier mots=\{MOTS\} \/>/,
        `${chemin} ne rend plus la page de métier partagée`);
    }
  });

  /**
   * Les deux pages déclarent les MÊMES clés.
   *
   * <p>C'est le mode de panne que la factorisation introduit, et il est plus
   * sournois que la divergence qu'elle supprime : une clé absente ne casse
   * rien, elle rend `undefined` au milieu d'une page de vente. Un garagiste
   * lirait « undefined » sous le titre, et la construction passerait.
   *
   * <p>`veterinaire.jsx` est la référence commentée de la forme ; cette garde
   * est ce qui l'empêche d'être une référence que personne ne suit.
   */
  it("déclarent la même forme, pour qu'aucune ne rende « undefined »", () => {
    const [reference, ...autres] = PAGES
      .map(([chemin]) => [chemin, clesDesMots(chemin)]);
    assert.ok(reference[1].length >= 10,
      `${reference[0]} : ${reference[1].length} clés lues, extracteur cassé`);
    for (const [chemin, cles] of autres) {
      const manquants = reference[1].filter((c) => !cles.includes(c));
      const enTrop = cles.filter((c) => !reference[1].includes(c));
      assert.deepEqual([...cles].sort(), [...reference[1]].sort(),
        `${chemin} ne déclare pas les mêmes mots que ${reference[0]} : `
        + `manquants ${manquants.join(', ') || '—'}, `
        + `en trop ${enTrop.join(', ') || '—'}`);
    }
  });

  /**
   * Et le composant partagé tient la suite des cinq sections.
   *
   * <p>La page d'accueil a été resserrée pour faire sérieux ; les pages qui
   * VENDENT le sont aussi. Sept sections de même poids sur 4,9 écrans, c'est
   * la platitude qui faisait amateur, et c'est là que l'argument se joue.
   *
   * <p>Un seul endroit la déclare désormais, donc il n'y a qu'un endroit où
   * elle peut changer — et plus de « même suite dans les deux pages » à
   * surveiller, puisque les deux pages n'en ont plus qu'une.
   */
  it('tiennent en cinq sections, déclarées une seule fois', () => {
    const sections = sectionsDuMain(COMPOSANT, 'PageDeMetier');
    assert.deepEqual(sections, ['Heros', ...SUITE],
      `le composant partagé porte ${sections.length} sections dans son <main> `
      + `(${sections.join(', ')}) au lieu du héros et des cinq attendues`);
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
    const source = sansBruit(lire(COMPOSANT));
    const listes = [...source.matchAll(/<(ul|ol)\b[\s\S]*?<\/\1>/g)];
    assert.ok(listes.length >= 2,
      `${COMPOSANT} : ${listes.length} liste(s) lue(s), extracteur cassé`);
    for (const liste of listes) {
      const dedans = [...liste[0].matchAll(/<h([1-6])\b/g)].map((m) => +m[1]);
      if (dedans.length === 0) continue;
      const avant = [...source.slice(0, liste.index).matchAll(/<h([1-6])\b/g)];
      assert.notEqual(avant.length, 0,
        `${COMPOSANT} : une liste à titres n'est introduite par aucun titre`);
      const introduit = +avant[avant.length - 1][1];
      for (const niveau of dedans) {
        assert.ok(niveau > introduit,
          `${COMPOSANT} : une liste introduite par h${introduit} porte des `
          + `h${niveau} — frères au lieu d'enfants, la section se lit vide `
          + 'à la navigation par titres');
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
   * rupture. Après correction : 1 947 px et 2 696 px.
   *
   * <p>La garde s'arrête à `Etat` : au-delà, la bande contrastée et le voile
   * de `Souscrire` tiennent la fin de page, et c'est le HAUT qui était plat.
   */
  it('changent de surface avant la bande contrastée', () => {
    const source = sansBruit(lire(COMPOSANT));
    const sections = sectionsDuMain(COMPOSANT, 'PageDeMetier');
    const coupe = sections.indexOf('Etat');
    assert.notEqual(coupe, -1, `${COMPOSANT} : la bande contrastée a disparu`);
    const hautes = sections.slice(0, coupe);
    assert.ok(hautes.length >= 3,
      `${COMPOSANT} : ${hautes.length} section(s) avant Etat, extracteur cassé`);

    const surfaces = hautes.map((nom) => {
      const i = source.indexOf(`function ${nom}(`);
      if (i === -1) return null;        // section partagée, hors de ce fichier
      const ouvrante = source.slice(i).match(/<(?:Bande|section)\b[^>]*>/);
      return /\bbg-[a-z-]+/.exec(ouvrante?.[0] ?? '')?.[0] ?? '';
    }).filter((v) => v !== null);
    assert.ok(surfaces.length >= 3,
      `${COMPOSANT} : ${surfaces.length} surface(s) lue(s), extracteur cassé`);
    assert.ok(surfaces.some((s) => s !== ''),
      `${COMPOSANT} : les ${surfaces.length} sections avant la bande `
      + "contrastée partagent un seul fond — c'est la platitude que la "
      + 'conception nomme comme première cause du « ça ne fait pas sérieux »');
  });

  /**
   * Le chiffre du problème n'est pas transposé d'un métier à l'autre.
   *
   * <p>Il l'était : la vitrine garage affichait les 400 € de la clinique,
   * recopiés tels quels. Or les deux pages font le même calcul — panier moyen
   * × deux clients par semaine × 4,33 semaines — et un ordre de réparation
   * n'est pas une consultation. La page de vente du garagiste sous-estimait
   * sa perte d'un facteur cinq, c'est-à-dire vendait moins bien qu'elle ne
   * pouvait, avec un chiffre faux.
   *
   * <p>La garde est volontairement grossière : elle ne sait pas calculer un
   * panier moyen, elle constate seulement que deux métiers ne portent pas le
   * MÊME montant. C'est ce qui attrape la recopie, qui est la façon dont le
   * défaut est arrivé — et la seule qu'un test puisse voir sans connaître le
   * marché. Deux métiers au panier réellement identique devraient lever cette
   * garde à la main, ce qui est exactement le moment où quelqu'un doit y
   * penser.
   */
  it("n'affichent pas le même coût d'un métier à l'autre", () => {
    const montants = PAGES.map(([chemin]) => {
      const source = sansBruit(lire(chemin));
      const trouve = source.match(/montant:\s*'([^']*)'/);
      assert.ok(trouve, `${chemin} : le montant du coût est introuvable`);
      return [chemin, trouve[1]];
    });
    const vus = new Map();
    for (const [chemin, montant] of montants) {
      const jumeau = vus.get(montant);
      assert.ok(!jumeau,
        `${chemin} affiche le même coût que ${jumeau} — « ${montant} » : `
        + "le chiffre a été recopié d'un métier à l'autre, et il ne décrit "
        + "pas le panier moyen du second");
      vus.set(montant, chemin);
    }
  });

  /**
   * La figure porte la légende DE LA PAGE, pas celle par défaut.
   *
   * <p>`ApercuFile` a une légende par défaut — « L'écran que votre accueil
   * aura sous les doigts. » — et le composant partagé l'appelait sans en
   * passer aucune. Les deux métiers héritaient donc du mot « accueil », sur
   * une page garage qui dit « votre comptoir » partout ailleurs.
   *
   * <p>La garde porte sur le PASSAGE, qui est mécanique, et non sur les mots
   * de chaque légende, qui ne le sont pas : « accueil » n'est pas du
   * vocabulaire de clinique — un garage en a un — et la page vétérinaire
   * emploie « comptoir » de son côté. Une garde qui épinglerait un mot ici
   * serait arbitraire. Ce qui est vérifiable, c'est que la légende vienne des
   * mots de la page : la garde de forme ci-dessus oblige alors les deux à la
   * déclarer, et une légende absente rend « undefined » au lieu de glisser
   * silencieusement vers celle d'un seul métier.
   */
  it('passent leur propre légende à la figure', () => {
    const source = sansBruit(lire(COMPOSANT));
    const appel = source.match(/<ApercuFile\b[^>]*\/>/);
    assert.ok(appel, `${COMPOSANT} : la figure n'est plus rendue`);
    assert.match(appel[0], /legende=\{mots\.legende\}/,
      `${COMPOSANT} : la figure garde la légende par défaut — « ${appel[0]} » — `
      + "donc les deux métiers héritent des mots d'un seul");
  });
});

/**
 * Chaque vitrine emploie LA figure de son métier.
 *
 * <p><strong>Pourquoi, et comment ce trou a été trouvé.</strong> Une garde
 * venait d'être écrite pour que chaque `FIGURE_<METIER>` soit cohérente avec
 * son lexique. Mutation faite pour la croire : la vitrine du contrôle
 * technique repointée sur `FIGURE_GARAGE` laissait la suite ENTIÈREMENT
 * VERTE. La première garde vérifie qu'une figure est juste, pas qu'une page
 * utilise la sienne — et c'était précisément le défaut d'origine.
 *
 * <p>Le nom attendu est DÉRIVÉ du métier déclaré par la page, donc la
 * quatrième vitrine est gardée sans que personne y pense.
 */
describe('la figure de chaque vitrine', () => {
  it('est celle de son propre métier', () => {
    for (const [chemin] of PAGES) {
      const source = lire(chemin);

      const metier = source.match(/metier:\s*'([a-z-]+)'/);
      assert.ok(metier, `${chemin} ne déclare pas son métier`);

      const figure = source.match(/figure:\s*(FIGURE_[A-Z_]+)/);
      assert.ok(figure, `${chemin} ne déclare pas sa figure`);

      const attendue = `FIGURE_${metier[1].toUpperCase().replace(/-/g, '_')}`;
      assert.equal(figure[1], attendue,
        `${chemin} déclare le métier « ${metier[1]} » mais montre `
        + `${figure[1]} : la maquette parlerait la langue d'un autre métier, `
        + `et la page de vente promettrait ce que la file ne tient pas`);
    }
  });
});
