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
  // Le motif de DÉCOUVERTE dérive de celui du JUGEMENT, et ce n'est pas une
  // élégance. Écrites séparément, les deux listes avaient déjà divergé : la
  // découverte ne cherchait que les mots du vétérinaire, donc un écran
  // entièrement nettoyé — `Mesure.jsx` — sortait du périmètre de la garde, et
  // « Amenez votre véhicule au garage » pouvait y être écrit sans que rien ne
  // rougisse. Plus la correction avançait, plus la garde rétrécissait.
  return execSync(
    `grep -rlE '${MOTS_DU_METIER.source}'`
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
    "c'est le lexique : les mots de tous les métiers y vivent, c'est son objet",
  'front/src/vitrine.jsx':
    "la page d'accueil nomme TOUS les métiers, et c'est son objet : elle "
    + 'montre que le logiciel parle celui de son client, et ouvre une porte '
    + 'vers chacun. `hub.test.js` vérifie qu\'elle les nomme tous les deux, '
    + "et seulement ceux de l'énuméré",
  'front/src/veterinaire.jsx':
    'la vitrine vétérinaire NOMME son monde, comme celle du garage : une '
    + "vitrine qui ne nomme personne ne convainc personne. C'est le contenu "
    + "qui vivait à la racine, déménagé le jour où `/` est devenue le hub",
  'front/src/garage.jsx':
    'la vitrine garage NOMME son monde, pour la même raison que la '
    + 'vétérinaire : une vitrine qui ne nomme personne ne convainc aucun des '
    + 'métiers',
  'front/src/controle-technique.jsx':
    'la vitrine du contrôle technique NOMME son monde, pour la même raison '
    + 'que les deux autres : une vitrine qui ne nomme personne ne convainc '
    + 'aucun des trois métiers',
  'front/src/composants/apercu-file.jsx':
    'porte les figures dessinées, une par métier, et leurs motifs sont '
    + "ce qui fait attendre dans chaque monde — `vitrine-garage.test.js` "
    + 'vérifie que la figure du garage ne parle pas de vétérinaire',
  'front/src/carnet.jsx':
    'le carnet de santé reste vétérinaire (non-but assumé) : il DOIT dire '
    + '« animal »',
  'front/src/accueil/vues/VueCarnets.jsx': 'la vue du carnet, même raison',
  'front/src/accueil/carnet.js':
    'le résumé du carnet, même raison : `vuesPour` retire la vue `carnets` au '
    + 'garage et au contrôle technique, donc ce calcul ne tourne que chez un '
    + "vétérinaire. Et ce n'est pas du texte affiché — c'est le nom du "
    + 'paramètre, `animal`, que la garde voit',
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
const ENTREES_EXEMPTES = {
  // La raison était « la vitrine vétérinaire nomme son monde », et elle a
  // survécu au déménagement : `/` est devenue le hub, dont la description
  // annonce les trois mondes — TOUS, délibérément.
  // La garde du bas ne vérifie que la PRÉSENCE d'un mot de métier, jamais
  // l'exactitude du motif : c'est par là qu'une raison se périme en
  // silence, et il n'y a pas de garde mécanique pour ça.
  'front/app/vitrine.html':
    'le hub annonce TOUS les métiers dans sa description, et c\'est son objet. '
    + 'Resté à « deux » après l\'arrivée du troisième : exactement la péremption '
    + "silencieuse dont ce fichier s'avertit lui-même six lignes plus haut",
  'front/app/veterinaire.html': 'sa coquille, qui porte le même titre',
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
        const trouve = ligne.match(MOTS_DU_METIER);
        if (trouve) fautes.push(`${chemin} : « ${trouve.join(', ')} » dans ${ligne.trim()}`);
      }
    }
    assert.deepEqual(fautes, [],
      `${fautes.length} page(s) d'entrée nomment un métier dans leur coquille`);
  });

  it('chaque exemption sert encore à quelque chose', () => {
    for (const [chemin, raison] of Object.entries(ENTREES_EXEMPTES)) {
      const source = readFileSync(resolve(RACINE, chemin), 'utf8');
      assert.match(source, MOTS_DU_METIER,
        `${chemin} ne nomme plus personne : retirer son exemption (« ${raison} »)`);
    }
  });
});

/**
 * La prose légale, servie aux DEUX métiers.
 *
 * <p>`front/contenu/*.html` est du HTML brut importé par `?raw` : ni JSX, ni
 * Java, ni page d'entrée — une troisième porte qu'aucune garde ne gardait.
 * Et c'est la page que lit un client qui veut savoir ce qu'on fait de son
 * numéro.
 *
 * <p>Les phrases admises sont nommées une par une, pas exemptées par fichier :
 * le paragraphe du carnet de santé décrit un traitement qui n'existe que chez
 * un vétérinaire, et la politique DOIT le décrire pour les cliniques qui
 * l'utilisent. Il est explicitement conditionnel — « si l'établissement active
 * le carnet » — donc il ne ment à personne. Tout le reste de la prose doit
 * valoir pour les deux.
 */
const PROSE_ADMISE = [
  "l'établissement active le carnet de santé animal, le nom de l'animal, son",
  'espèce, ses vaccinations et le mobile de son propriétaire sont conservés',
  // « intervention » au sens ordinaire du français, et non la prise en charge
  // d'un garage : le motif tombe ici sur un mot qui ne nomme aucun métier.
  // Nommé plutôt que retiré de la liste des mots — le retirer aveuglerait la
  // garde sur le badge et la consigne, où il nomme bel et bien un métier.
  'une intervention technique est nécessaire',
];

describe('la prose légale vaut pour tous les métiers', () => {
  it('aucune phrase non admise ne nomme un métier', () => {
    const fautes = [];
    for (const nom of readdirSync(resolve(RACINE, 'front/contenu'))
      .filter((f) => f.endsWith('.html'))) {
      const chemin = `front/contenu/${nom}`;
      readFileSync(resolve(RACINE, chemin), 'utf8').split('\n')
        .forEach((ligne, i) => {
          const trouve = ligne.match(MOTS_DU_METIER);
          if (!trouve) return;
          if (PROSE_ADMISE.some((admise) => ligne.includes(admise))) return;
          fautes.push(`${chemin}:${i + 1} « ${trouve[0]} » — ${ligne.trim()}`);
        });
    }
    assert.deepEqual(fautes, [],
      `${fautes.length} phrase(s) de la prose légale nomment un métier`);
  });

  it('chaque phrase admise existe encore telle quelle', () => {
    const prose = readdirSync(resolve(RACINE, 'front/contenu'))
      .filter((f) => f.endsWith('.html'))
      .map((f) => readFileSync(resolve(RACINE, `front/contenu/${f}`), 'utf8'))
      .join('\n');
    for (const admise of PROSE_ADMISE) {
      assert.ok(prose.includes(admise),
        `la phrase admise « ${admise} » n'existe plus : retirer son entrée, `
        + 'sinon elle exemptera une phrase qu\'elle ne devait pas couvrir');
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
