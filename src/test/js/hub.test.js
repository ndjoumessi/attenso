import assert from 'node:assert/strict';
import { execSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { sansBruit } from './aide/mots-en-dur.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const HUB = 'front/src/vitrine.jsx';

/**
 * Les métiers lus dans l'énuméré Java, qui en est la source de vérité.
 *
 * <p>Même lecture que `lexique.test.js`, et pour la même raison : la page qui
 * VEND la modularité est la dernière qui ait le droit d'ignorer un métier.
 * Recopier la liste ici la laisserait se périmer en silence.
 */
function metiersDeLEnumere() {
  const source = lire('src/main/java/ai/attenso/tenant/Metier.java')
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/(^|[^:'"`])\/\/[^\n]*/g, '$1');
  const corps = source.slice(source.indexOf('enum Metier'));
  const constantes = corps.slice(0, corps.indexOf(';')).match(/\b[A-Z][A-Z_]+\b/g) ?? [];
  assert.ok(constantes.length >= 2, `énuméré Metier illisible : ${constantes}`);
  return constantes.map((c) => c.toLowerCase());
}

/**
 * Le héros du hub : le corps de `Vitrine()`, jusqu'à sa première section.
 *
 * <p>Borné sur la FONCTION et non sur le fichier. Écrit d'abord comme « du
 * début du fichier au premier `<Bande` », l'extracteur s'arrêtait sur la
 * balise qui vit dans `Etat`, déclaré plus haut : la fenêtre excluait
 * exactement le héros qu'elle devait lire, et la garde rougissait sur un
 * code juste.
 */
function heros(source) {
  const debut = source.indexOf('export function Vitrine()');
  assert.notEqual(debut, -1, "la page d'accueil n'existe plus");
  const apres = source.slice(debut);
  const fin = apres.indexOf('<Etat');
  assert.notEqual(fin, -1, 'le héros ne se referme sur aucune section');
  return apres.slice(0, fin);
}

describe("la page d'accueil", () => {
  /**
   * L'anti-but de la conception : le hub a le droit d'être générique À
   * CONDITION que chaque visiteur y trouve en deux secondes la porte vers son
   * monde. Un vétérinaire qui atterrit ici et ne voit nulle part sa page est
   * un vétérinaire perdu — et le gain de positionnement se paierait en
   * inscriptions.
   */
  it('mène aux deux pages de métier, depuis le héros', () => {
    const haut = heros(sansBruit(lire(HUB)));
    for (const route of ['/veterinaire', '/garage']) {
      assert.ok(haut.includes(`href="${route}"`),
        `le héros du hub ne mène pas à ${route}`);
    }
  });

  /**
   * Une porte par métier de l'énuméré, ni plus ni moins. Un troisième métier
   * ajouté côté serveur laisserait sinon la page d'accueil n'en annoncer que
   * deux, sans que rien ne rougisse.
   */
  it("n'annonce que les métiers de l'énuméré, et les annonce tous", () => {
    const haut = sansBruit(lire(HUB));
    const portes = [...haut.matchAll(/href="\/(veterinaire|garage)"/g)]
      .map((m) => m[1]);
    assert.deepEqual([...new Set(portes)].sort(), metiersDeLEnumere().sort(),
      "les portes du hub ne correspondent pas aux métiers de l'énuméré Metier");
  });

  /**
   * La modularité est MONTRÉE, pas affirmée : deux captures du même écran,
   * une par métier. Deux fois la même figure « prouverait » la modularité
   * avec une capture qui ne la montre pas.
   */
  it('montre deux figures différentes', () => {
    const haut = heros(sansBruit(lire(HUB)));
    assert.match(haut, /figure=\{FIGURE_VETERINAIRE\}/,
      'le hub ne montre pas la figure du vétérinaire');
    assert.match(haut, /figure=\{FIGURE_GARAGE\}/,
      'le hub ne montre pas celle du garage');
  });

  /** Le hub est pré-rendu sans hydratation : le moindre état le rend muet. */
  it('ne lit aucune donnée : le pré-rendu suffit', () => {
    const source = sansBruit(lire(HUB));
    for (const interdit of ['useState', 'useEffect', 'localStorage', 'appel(',
      'location.', 'fetch(']) {
      assert.ok(!source.includes(interdit),
        `le hub lit « ${interdit} » : il n'est plus pré-rendable en HTML pur`);
    }
  });

  /**
   * Le hub devient la porte d'entrée du site. Les mentions légales doivent y
   * être joignables — la loi l'impose, et aucun test ne le vérifiait ailleurs
   * que sur la vitrine.
   */
  it("porte l'en-tête et la bande légale", () => {
    const source = lire(HUB);
    assert.match(source, /<Entete\b/, "le hub n'a pas d'en-tête");
    assert.match(source, /<Pied\b/, 'le hub ne porte pas de pied de page');
    assert.match(lire('front/src/composants/chrome.jsx'), /export function BandeLegale/,
      'la bande légale partagée a disparu');
  });

  /**
   * Un pont mène à un MÉTIER, jamais au hub : un panneau indicateur qui
   * dépose sur du générique ne tient pas sa promesse.
   */
  it('aucun pont du site ne mène au hub', () => {
    const fichiers = execSync("grep -rl 'AutreMetier' front/src --include='*.jsx'",
      { cwd: RACINE }).toString().trim().split('\n');
    for (const chemin of fichiers) {
      for (const pont of sansBruit(lire(chemin)).match(/<AutreMetier\b[^>]*\/>/g) ?? []) {
        assert.ok(!/href="\/"/.test(pont),
          `${chemin} : un pont dépose sur le hub — « ${pont} »`);
      }
    }
  });
});
