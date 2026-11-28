import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  MOTS_NEUTRES, le, lexique, un,
} from '../../../front/src/composants/lexique.js';

const METIERS = ['veterinaire', 'garage'];

describe('le lexique', () => {
  it('couvre les deux métiers pour chaque clé, sans trou', () => {
    for (const famille of ['mots', 'phrases']) {
      const cles = Object.keys(lexique('veterinaire')[famille]);
      assert.ok(cles.length > 0, `la famille ${famille} est vide`);
      assert.deepEqual(Object.keys(lexique('garage')[famille]), cles,
        `les deux métiers ne portent pas les mêmes clés dans ${famille}`);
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
