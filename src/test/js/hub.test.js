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
  // Le `replace` RECOPIE `Metier.valeurBase()`, qui rend un tiret et jamais un
  // souligné : la route d'une vitrine est liée au nom de la constante, et les
  // extracteurs de ce dépôt lisent `[a-z-]*`. Ce n'est donc pas un
  // assouplissement de la garde, c'est le miroir exact de la production.
  return constantes.map((c) => c.toLowerCase().replace(/_/g, '-'));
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
   * Une porte par métier de l'énuméré, ni plus ni moins — et chaque porte
   * mène quelque part.
   *
   * <p>La version d'avant cherchait `href="/(veterinaire|garage)"` : elle ne
   * POUVAIT rendre que ces deux-là. La moitié « les annonce tous » tenait, la
   * moitié « n'annonce que » était décorative. Mutation mesurée :
   * `<Appel href="/boulangerie">Je suis boulanger</Appel>` ajouté au héros
   * laissait 435/435 vert — le hub promettait un métier que le produit n'a
   * pas, et pointait vers un 404.
   *
   * <p>D'où deux lectures sans liste en dur : toutes les adresses internes du
   * héros, puis la part d'entre elles qui ne sont pas des routes hors métier.
   * Les routes servies viennent de `ControleurPages`, les métiers de
   * `Metier.java` : la garde n'a aucune vérité à elle qui puisse se périmer.
   */
  it("n'annonce que les métiers de l'énuméré, et les annonce tous", () => {
    const servies = [...lire('src/main/java/ai/attenso/web/ControleurPages.java')
      .matchAll(/@GetMapping\("(\/[a-z-]*)"\)/g)].map((m) => m[1]);
    assert.ok(servies.length >= 5,
      `${servies.length} route(s) lue(s) dans ControleurPages, extracteur cassé`);

    const metiers = metiersDeLEnumere();
    const horsMetier = servies.filter((r) => r !== '/'
      && !metiers.includes(r.slice(1)));

    const adresses = [...new Set([...heros(sansBruit(lire(HUB)))
      .matchAll(/href="(\/[a-z-]*)"/g)].map((m) => m[1]))];
    assert.ok(adresses.length >= 2,
      `${adresses.length} adresse(s) interne(s) dans le héros, extracteur cassé`);

    const mortes = adresses.filter((a) => !servies.includes(a));
    assert.deepEqual(mortes, [],
      `le héros du hub mène à des adresses que le serveur ne sert pas : `
      + `${mortes.join(', ')} — un 404 promis depuis la page d'acquisition`);

    const portes = adresses.filter((a) => a !== '/' && !horsMetier.includes(a))
      .map((a) => a.slice(1)).sort();
    assert.deepEqual(portes, [...metiers].sort(),
      "les portes du hub ne correspondent pas aux métiers de l'énuméré Metier");
  });

  /**
   * Les portes passent AVANT les figures.
   *
   * <p>La règle est déjà écrite dans ce dépôt, sur la figure de
   * `veterinaire.jsx` : « Il vient APRÈS les appels à l'action, et non entre
   * le titre et eux : sur un téléphone, s'intercaler les repousserait sous la
   * ligne de flottaison. » Le hub l'avait enfreinte en s'intercalant deux
   * figures de haut : les portes tombaient à y=865 à 1280x720, soit sous le
   * pli, et à y=1232 à 375x667, soit 1,85 écran. La page qui vend la
   * modularité est la dernière qui ait le droit de cacher ses portes.
   */
  it('ouvre ses portes avant de montrer ses figures', () => {
    const haut = heros(sansBruit(lire(HUB)));
    const porte = haut.search(/<Appel\s+href="\/(veterinaire|garage)"/);
    const figure = haut.indexOf('<ApercuFile');
    assert.notEqual(porte, -1, 'le héros du hub ne porte plus de porte');
    assert.notEqual(figure, -1, 'le héros du hub ne montre plus de figure');
    assert.ok(porte < figure,
      "les figures s'intercalent entre le titre et les portes : sur un "
      + 'téléphone, elles repoussent les portes sous la ligne de flottaison');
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
   * Le hub devient la porte d'entrée du site : il porte le chrome.
   *
   * <p>Que les mentions légales y soient JOIGNABLES — la loi l'impose — est
   * tenu par `PagesLegalesIntegrationTest`, qui lit les trois liens dans
   * `static/app/vitrine.html`, c'est-à-dire dans le hub construit. Le
   * commentaire d'avant affirmait le contraire (« aucun test ne le vérifiait
   * ailleurs que sur la vitrine ») et portait une troisième assertion qui
   * vérifiait l'existence de `BandeLegale` dans `chrome.jsx` : elle ne
   * pouvait pas rougir à cause du hub, et elle doublait un test qui existait
   * déjà. Retirée plutôt que rapiécée.
   */
  it("porte l'en-tête et le pied", () => {
    const source = lire(HUB);
    assert.match(source, /<Entete\b/, "le hub n'a pas d'en-tête");
    assert.match(source, /<Pied\b/, 'le hub ne porte pas de pied de page');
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
