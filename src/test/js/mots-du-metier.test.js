import assert from 'node:assert/strict';
import { execSync } from 'node:child_process';
import { readFileSync, readdirSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { MOTS_DU_METIER, motsEnDur, sansBruit } from './aide/mots-en-dur.js';

const RACINE = resolve(import.meta.dirname, '../../..');

/**
 * Les écrans balayés : tout le front, plus les modules de vue hors React.
 *
 * <p>`static/app/assets/` est EXCLU : ce sont les paquets construits. Les lire
 * ferait rougir la garde pour du code déjà corrigé en amont, et c'est un piège
 * que ce dépôt a déjà payé — une mesure de jetons morts avait conclu à tort en
 * oubliant d'exclure le construit.
 */
function ecrans() {
  return execSync(
    "grep -rl -iE 'cliniqu|animal|animaux|espèce|vétérinaire|consultation'"
    + " front/src src/main/resources/static/app"
    + " --include='*.jsx' --include='*.js' | grep -v '/assets/'",
    { cwd: RACINE },
  ).toString().trim().split('\n');
}

/**
 * Les fichiers qui ont le DROIT de nommer le monde vétérinaire, et pourquoi.
 *
 * <p>Nommés un par un, jamais par un motif de chemin : un motif attraperait le
 * prochain écran ajouté à côté, et l'exempterait en silence.
 *
 * <p>`depuis` borne la fenêtre quand l'exemption ne vaut que pour une partie
 * du fichier.
 */
const EXEMPTES = {
  'front/src/composants/lexique.js':
    "c'est le lexique : les mots des deux métiers y vivent, c'est son objet",
  'front/src/vitrine.jsx':
    'la vitrine vétérinaire NOMME son monde — une vitrine qui ne nomme '
    + "personne ne convainc aucun des deux métiers, c'est un anti-but de la "
    + 'conception',
  'front/src/garage.jsx':
    'la vitrine garage NOMME son monde, pour la même raison que la '
    + 'vétérinaire : une vitrine qui ne nomme personne ne convainc aucun des '
    + 'deux métiers',
  'front/src/composants/apercu-file.jsx':
    'porte les deux figures dessinées, une par métier, et leurs motifs sont '
    + "ce qui fait attendre dans chaque monde — `vitrine-garage.test.js` "
    + 'vérifie que la figure du garage ne parle pas de vétérinaire',
  'front/src/carnet.jsx':
    'le carnet de santé reste vétérinaire (non-but assumé) : il DOIT dire '
    + '« animal »',
  'front/src/accueil/vues/VueCarnets.jsx': 'la vue du carnet, même raison',
  'front/src/accueil/Sections.jsx': {
    raison: 'la section Carnets vit ici, et elle reste vétérinaire',
    depuis: 'export function Carnets(',
  },
};

/**
 * Les pages HTML d'entrée, qui portent le titre d'onglet et la description.
 *
 * <p>Elles ne sont pas du JSX et aucune garde ne les lisait. Trouvé en
 * OUVRANT l'écran, pas en relisant : la page d'inscription affichait
 * « Inscrire mon établissement » en titre et « Inscrire ma clinique » dans
 * l'onglet. Les gardes lisent les écrans ; elles ne regardaient pas la
 * coquille qui les enveloppe.
 */
/**
 * Le même motif, SANS le drapeau `g`.
 *
 * <p>`MOTS_DU_METIER` est global, parce que `motsEnDur` itère dessus. Mais
 * `assert.match` et `String.prototype.match` passent par `test()`, qui
 * AVANCE `lastIndex` sur un motif global : l'appel suivant reprend au milieu
 * du texte précédent. Mesuré à l'instant — la garde « chaque exemption sert
 * encore » a déclaré `apercu-file.jsx` vide alors qu'il ne l'est pas. Le
 * dépôt avait déjà payé ce piège une fois ; il se repaie à chaque motif
 * global partagé.
 */
const UN_MOT_DU_METIER = new RegExp(MOTS_DU_METIER.source, 'i');

const ENTREES_EXEMPTES = {
  'front/app/vitrine.html': 'la vitrine vétérinaire nomme son monde',
  'front/app/garage.html': 'la vitrine garage nomme le sien',
};

describe("les pages d'entrée ne nomment pas de métier", () => {
  it("aucun titre ni aucune description ne nomme un métier", () => {
    const fautes = [];
    for (const chemin of readdirSync(resolve(RACINE, 'front/app'))
      .filter((f) => f.endsWith('.html'))
      .map((f) => `front/app/${f}`)) {
      if (chemin in ENTREES_EXEMPTES) continue;
      const source = readFileSync(resolve(RACINE, chemin), 'utf8');
      for (const ligne of source.split('\n')) {
        if (!/<title|<meta name="description"/.test(ligne)) continue;
        const trouve = ligne.match(UN_MOT_DU_METIER);
        if (trouve) fautes.push(`${chemin} : « ${trouve.join(', ')} » dans ${ligne.trim()}`);
      }
    }
    assert.deepEqual(fautes, [],
      `${fautes.length} page(s) d'entrée nomment un métier dans leur coquille`);
  });

  it('chaque exemption sert encore à quelque chose', () => {
    for (const [chemin, raison] of Object.entries(ENTREES_EXEMPTES)) {
      const source = readFileSync(resolve(RACINE, chemin), 'utf8');
      assert.match(source, UN_MOT_DU_METIER,
        `${chemin} ne nomme plus personne : retirer son exemption (« ${raison} »)`);
    }
  });
});

describe('les mots du métier ne sont pas écrits en dur', () => {
  it('aucun écran non exempté ne nomme un métier', () => {
    const fautes = [];
    for (const chemin of ecrans()) {
      if (typeof EXEMPTES[chemin] === 'string') continue;
      const borne = EXEMPTES[chemin]?.depuis;
      // `Infinity` et non `0` : le seuil est la ligne À PARTIR DE LAQUELLE
      // l'exemption court, et un fichier sans borne n'en exempte aucune.
      // Écrit `0` au premier jet, il rendait la garde VERTE sur les quatre
      // modules de vue qui portaient encore « consultation » et « clinique »,
      // puisque toute ligne est supérieure à zéro.
      let seuil = Number.POSITIVE_INFINITY;
      if (borne) {
        const net = sansBruit(readFileSync(resolve(RACINE, chemin), 'utf8'));
        const i = net.indexOf(borne);
        assert.notEqual(i, -1,
          `la borne « ${borne} » n'existe plus dans ${chemin} : l'exemption `
          + 'ne borne plus rien');
        seuil = net.slice(0, i).split('\n').length;
      }
      for (const trouve of motsEnDur(chemin)) {
        if (trouve.ligne >= seuil) continue;
        fautes.push(`${chemin}:${trouve.ligne} [${trouve.mot}] ${trouve.extrait}`);
      }
    }
    assert.deepEqual(fautes, [],
      `${fautes.length} mot(s) du métier écrits en dur hors du lexique`);
  });

  /**
   * Une exemption qui ne sert plus est une porte laissée ouverte : elle
   * exempterait le jour où quelqu'un réécrit le fichier.
   */
  it('chaque exemption sert encore à quelque chose', () => {
    for (const [chemin, exemption] of Object.entries(EXEMPTES)) {
      const trouves = motsEnDur(chemin);
      assert.ok(trouves.length > 0,
        `${chemin} n'a plus aucun mot du métier : retirer son exemption `
        + `(« ${exemption.raison ?? exemption} »)`);
    }
  });

  /**
   * L'exemption de `Sections.jsx` ne vaut que pour la section Carnets. Sans
   * cette garde, un « clinique » écrit dans `Agenda` — au-dessus — passerait
   * sous couvert d'une exemption qui ne le concerne pas.
   */
  it("l'exemption de Sections.jsx ne couvre que la section Carnets", () => {
    const chemin = 'front/src/accueil/Sections.jsx';
    const net = sansBruit(readFileSync(resolve(RACINE, chemin), 'utf8'));
    const seuil = net.slice(0, net.indexOf('export function Carnets('))
      .split('\n').length;
    const avant = motsEnDur(chemin).filter((t) => t.ligne < seuil);
    assert.deepEqual(avant.map((t) => `${t.ligne}: ${t.extrait}`), [],
      'un mot du métier est écrit avant la section Carnets, là où '
      + "l'exemption ne s'applique pas");
  });
});
