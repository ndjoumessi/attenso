import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import {
  MOTS_NEUTRES, avecMetier, le, lexique, un, vitrineDuMetier,
} from '../../../front/src/composants/lexique.js';
import { metiersDeLEnumere } from './aide/metiers.js';
import { sansCommentaires } from './aide/source.js';

const RACINE = resolve(import.meta.dirname, '../../..');


const METIERS = metiersDeLEnumere();

describe('le lexique', () => {
  /**
   * Chaque métier de l'énuméré a son PROPRE jeu de mots.
   *
   * <p>Dit ainsi et non « chaque clé est remplie », parce que le repli du
   * lexique masquerait le trou : `lexique('toilettage')` rend les mots du
   * vétérinaire, donc toutes les clés seraient remplies et la garde verte. Ce
   * qu'il faut exiger, c'est que le métier soit RECONNU — c'est-à-dire qu'il
   * ne retombe pas sur le repli.
   */
  it("chaque métier de l'énuméré a ses propres mots", () => {
    const veterinaire = lexique('veterinaire');
    for (const metier of METIERS) {
      if (metier === 'veterinaire') continue;
      assert.notDeepEqual(lexique(metier), veterinaire,
        `« ${metier} » existe dans l'énuméré Metier mais pas dans le lexique : `
        + 'il retombe sur les mots du vétérinaire, en silence');
    }
  });

  it('couvre les deux métiers pour chaque clé, sans trou', () => {
    for (const famille of ['mots', 'phrases']) {
      const cles = Object.keys(lexique('veterinaire')[famille]);
      assert.ok(cles.length > 0, `la famille ${famille} est vide`);
      for (const metier of METIERS) {
        assert.deepEqual(Object.keys(lexique(metier)[famille]), cles,
          `${metier} ne porte pas les mêmes clés que le vétérinaire `
          + `dans ${famille}`);
      }
      for (const metier of METIERS) {
        for (const cle of cles) {
          assert.ok(lexique(metier)[famille][cle], `${metier}.${famille}.${cle} est vide`);
        }
      }
    }
  });

  it('donne un genre à chaque mot, parce que le français en a besoin', () => {
    for (const metier of METIERS) {
      for (const [cle, mot] of Object.entries(lexique(metier).mots)) {
        assert.ok(mot.nom, `${metier}.${cle} n'a pas de nom`);
        assert.ok(mot.genre === 'm' || mot.genre === 'f',
          `${metier}.${cle} n'a pas de genre lisible`);
      }
    }
  });

  // Une page qui a ses données mais un métier illisible doit parler, pas
  // afficher du vide. Le repli n'est PAS neutre ici : le vétérinaire est le
  // métier installé, et c'est celui qu'un locataire sans métier lisible a.
  it('rend le vétérinaire pour un métier inconnu ou absent', () => {
    assert.deepEqual(lexique('boulangerie'), lexique('veterinaire'));
    assert.deepEqual(lexique(undefined), lexique('veterinaire'));
    assert.deepEqual(lexique(''), lexique('veterinaire'));
  });

  // MOTS_NEUTRES répond à une AUTRE question : non pas « quel métier » mais
  // « les données ne sont pas encore arrivées ». C'est ce qu'une page
  // pré-rendue écrit à son premier rendu, où elle ne peut rien lire.
  it('les mots neutres ne nomment aucun des deux métiers', () => {
    const texte = JSON.stringify(MOTS_NEUTRES);
    for (const mot of ['cliniqu', 'animal', 'animaux', 'garage', 'véhicule',
      'vétérinaire', 'garagiste']) {
      assert.ok(!new RegExp(mot, 'i').test(texte), `MOTS_NEUTRES dit « ${mot} »`);
    }
  });

  it('chaque mot neutre est une clé du lexique, et porte un genre', () => {
    for (const [cle, mot] of Object.entries(MOTS_NEUTRES)) {
      assert.ok(cle in lexique('veterinaire').mots,
        `${cle} n'est pas une clé du lexique`);
      assert.ok(mot.nom && (mot.genre === 'm' || mot.genre === 'f'),
        `le mot neutre ${cle} est incomplet`);
    }
  });
});

describe("l'accord", () => {
  it('accorde l\'article défini au genre et élide devant une voyelle', () => {
    assert.equal(le(lexique('veterinaire').mots.etablissement), 'la clinique');
    assert.equal(le(lexique('garage').mots.etablissement), 'le garage');
    assert.equal(le(lexique('veterinaire').mots.objet), "l'animal");
    assert.equal(le(MOTS_NEUTRES.etablissement), "l'établissement");
  });

  it("accorde l'article indéfini au genre, sans élider", () => {
    assert.equal(un(lexique('veterinaire').mots.etablissement), 'une clinique');
    assert.equal(un(lexique('garage').mots.etablissement), 'un garage');
    assert.equal(un(lexique('veterinaire').mots.objet), 'un animal');
  });

  // « é » n'est pas dans [aeiou] : une élision écrite à la main sur cette
  // classe de caractères laisserait « le établissement ».
  it('élide devant une voyelle accentuée', () => {
    assert.equal(le({ nom: 'épave', genre: 'f' }), "l'épave");
    assert.equal(le({ nom: 'ôtage', genre: 'm' }), "l'ôtage");
  });

  // L'élision devant « h » et « y » dépend du mot, pas de la lettre :
  // « l'heure » mais « le hangar ». Les traiter à moitié produirait
  // « l'hangar ». Aucun mot du lexique ne commence ainsi — si l'un le fait un
  // jour, c'est ce test qui dira qu'il faut une exception nommée.
  it("n'élide pas devant h ni y, où la lettre ne décide rien", () => {
    assert.equal(le({ nom: 'hangar', genre: 'm' }), 'le hangar');
    assert.equal(le({ nom: 'yaourt', genre: 'm' }), 'le yaourt');
  });
});

/**
 * L'accord du libellé de la médiane, pour CHAQUE métier.
 *
 * <p><strong>Pourquoi cette garde existe.</strong> `Exploitation.jsx` collait
 * l'adjectif à la main — `` `${prise} médiane` `` — et c'était juste par
 * accident : les deux premiers métiers ont une `priseEnCharge` féminine. Le
 * contrôle technique est le premier masculin, et le tableau de bord d'un
 * centre affichait « Contrôle médiane ». Une faute d'accord sur l'écran du
 * client, avec la suite entièrement verte.
 *
 * <p>Le lexique porte le genre précisément pour ça. La propriété est donc
 * DÉRIVÉE du genre et non recopiée : le quatrième métier sera gardé sans que
 * personne y pense.
 */
describe('le libellé de la médiane', () => {
  it("s'accorde avec le genre de la prise en charge, dans chaque métier", () => {
    for (const metier of METIERS) {
      const { mots, phrases } = lexique(metier);
      const attendu = mots.priseEnCharge.genre === 'f' ? 'médiane' : 'médian';
      assert.ok(phrases.medianePriseEnCharge.endsWith(attendu),
        `« ${phrases.medianePriseEnCharge} » : la prise en charge de `
        + `« ${metier} » est ${mots.priseEnCharge.genre}, le libellé doit `
        + `finir par « ${attendu} »`);
      assert.ok(phrases.medianePriseEnCharge.toLowerCase()
        .includes(mots.priseEnCharge.nom.toLowerCase()),
        `« ${phrases.medianePriseEnCharge} » ne nomme pas la prise en charge `
        + `de « ${metier} » (${mots.priseEnCharge.nom})`);
    }
  });

  it("n'est pas recollé à la main dans le tableau de bord", () => {
    const source = sansCommentaires(readFileSync(
      resolve(RACINE, 'front/src/accueil/Exploitation.jsx'), 'utf8'));
    assert.ok(source.includes('medianePriseEnCharge'),
      'Exploitation.jsx ne lit pas le libellé du lexique');
    assert.ok(!/m[ée]dian/.test(source.replace(/medianePriseEnCharge/g, '')),
      "Exploitation.jsx écrit « médian » en dur : l'accord redeviendra faux "
      + 'au prochain métier masculin');
  });
});

describe('la vitrine d\'un métier', () => {
  /** Chaque métier connu a sa page, et c'est la liste qui le dit. */
  it('mène à la page du métier quand il est connu', () => {
    for (const metier of METIERS) {
      assert.equal(vitrineDuMetier(metier), `/${metier}`);
    }
  });

  /**
   * Point de vigilance n° 1 du plan : une seule orthographe, et la liste
   * blanche tient face à un tiret.
   *
   * <p>Le tiret est la forme canonique depuis `Metier.valeurBase()`. Une
   * valeur qui RESSEMBLE à un métier sans en être un — un suffixe, une
   * double barre — doit retomber sur le hub, sinon la redirection est
   * ouverte.
   */
  it("refuse ce qui ressemble à un métier sans en être un", () => {
    assert.equal(vitrineDuMetier('controle-technique'), '/controle-technique');
    assert.equal(vitrineDuMetier('controle-technique-bis'), '/');
    assert.equal(vitrineDuMetier('controle_technique'), '/');
    assert.equal(vitrineDuMetier('//ailleurs.example'), '/');
  });

  /**
   * Tout le reste retombe sur le hub, et la propriété gardée est la
   * DESTINATION, pas la syntaxe.
   *
   * <p>La garde d'avant constatait la présence du jeton `METIERS.includes(`
   * dans `inscription.jsx`, sans rien relier ce jeton au `href`. Mutation
   * mesurée : une ligne AJOUTÉE au-dessus — le genre d'accident qu'une
   * fusion produit —
   *
   * <pre>
   *   if (metier) setRetourVitrine(`/${metier}`);
   *   if (METIERS.includes(metier)) setRetourVitrine(`/${metier}`);
   * </pre>
   *
   * laissait 435/435 vert avec la redirection ouverte entièrement rouverte.
   * Il suffit d'UNE barre dans `?metier=` : `new URL('//ailleurs.example',
   * 'https://attenso.fr/inscription')` rend `https://ailleurs.example/`.
   *
   * <p>D'où l'assertion sur l'origine résolue : aucune écriture du code ne
   * peut la satisfaire en menant ailleurs.
   */
  it("retombe sur le hub pour tout le reste, et n'échappe jamais du site", () => {
    const hostiles = ['//ailleurs.example', '///ailleurs.example',
      'https://ailleurs.example', 'http:/ailleurs.example', '\\\\ailleurs.example',
      '../admin', 'boulangerie', '', ' ', null, undefined, 'veterinaire/../..'];
    for (const valeur of hostiles) {
      const chemin = vitrineDuMetier(valeur);
      assert.equal(chemin, '/', `vitrineDuMetier(${JSON.stringify(valeur)})`);
      assert.equal(new URL(chemin, 'https://attenso.fr/inscription').origin,
        'https://attenso.fr',
        `${JSON.stringify(valeur)} fait sortir du site`);
    }
  });
});

describe("le métier qui voyage dans un lien", () => {
  /**
   * Il voyage pour qu'une page publique sache d'où l'on vient.
   *
   * <p>Le défaut : un garagiste sur `/garage` clique « Se connecter », puis
   * « ← Attenso », et atterrit sur le hub. Il a perdu son monde en deux clics,
   * sur le chemin le plus emprunté d'une page de vente. Les pages de
   * destination — la connexion et les trois pages légales — sont les mêmes
   * pour les deux métiers : rien dans la page ne peut dire d'où l'on venait,
   * donc le lien doit le porter.
   */
  it("ajoute le métier à un lien quand il est connu", () => {
    for (const metier of METIERS) {
      assert.equal(avecMetier('/connexion', metier), `/connexion?metier=${metier}`);
      assert.equal(avecMetier('/cgv', metier), `/cgv?metier=${metier}`);
    }
  });

  /**
   * Et il ne voyage PAS quand il n'est pas connu — même liste blanche que
   * `vitrineDuMetier`, pour la même raison : la valeur vient d'une URL et ne
   * doit pas se retrouver recopiée dans une autre.
   */
  it("laisse le lien intact pour tout le reste", () => {
    const hostiles = ['boulangerie', '', ' ', null, undefined,
      'garage&redirect=//ailleurs.example', '../admin', '//ailleurs.example'];
    for (const valeur of hostiles) {
      assert.equal(avecMetier('/connexion', valeur), '/connexion',
        `avecMetier('/connexion', ${JSON.stringify(valeur)})`);
    }
  });

  /**
   * Le lien reste DANS le site, quelle que soit l'entrée : l'assertion porte
   * sur l'origine résolue, comme pour `vitrineDuMetier`. C'est la propriété
   * qu'aucune façon d'écrire le code ne peut satisfaire en menant ailleurs.
   */
  it("n'échappe jamais du site", () => {
    for (const valeur of ['veterinaire', 'garage', '//ailleurs.example', null]) {
      const lien = avecMetier('/connexion', valeur);
      assert.equal(new URL(lien, 'https://attenso.fr/garage').origin,
        'https://attenso.fr', `${JSON.stringify(valeur)} fait sortir du site`);
    }
  });

  /**
   * L'aller et le retour se répondent : ce que `avecMetier` écrit dans le
   * lien, `vitrineDuMetier` doit savoir le relire. Deux fonctions que rien ne
   * relierait pourraient diverger sur le nom du paramètre, et le retour
   * retomberait silencieusement sur le hub — le défaut d'origine, revenu par
   * une autre porte.
   */
  it('écrit un métier que le retour sait relire', () => {
    for (const metier of METIERS) {
      const lien = avecMetier('/connexion', metier);
      const lu = new URL(lien, 'https://attenso.fr').searchParams.get('metier');
      assert.equal(vitrineDuMetier(lu), `/${metier}`,
        `le retour ne sait pas relire « ${lien} »`);
    }
  });
});


