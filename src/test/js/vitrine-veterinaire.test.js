import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { motsEnDur, sansBruit } from './aide/mots-en-dur.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const PAGE = 'front/src/veterinaire.jsx';
const MOTS_DU_GARAGE = /garages?|garagistes?|v[ée]hicules?|ateliers?/i;

describe('la vitrine vétérinaire', () => {
  /**
   * Déclarée dans les CINQ endroits. Le défaut connu de ce dépôt : `/garage`
   * oubliée dans la configuration de sécurité, et elle répondait 401 — une
   * vitrine inaccessible, le pire défaut possible sur une page d'acquisition.
   */
  it('est déclarée aux cinq endroits', () => {
    assert.ok(lire('front/app/veterinaire.html').includes('<title>'),
      "la coquille HTML de la page n'existe pas");
    assert.match(lire('front/vite.config.js'),
      /veterinaire: resolve\(import\.meta\.dirname, 'app\/veterinaire\.html'\)/,
      "la page n'est pas une entrée de construction : elle ne sera pas bâtie");
    assert.match(lire('front/prerender.mjs'),
      /nom: 'veterinaire', composant: 'Veterinaire', source: 'src\/veterinaire\.jsx'/,
      "la page n'est pas pré-rendue : elle serait servie vide");
    assert.match(lire('src/main/java/ai/attenso/web/ControleurPages.java'),
      /@GetMapping\("\/veterinaire"\)/, 'aucune route ne sert la page');
    assert.match(lire('src/main/java/ai/attenso/config/ConfigurationSecurite.java'),
      /"\/veterinaire"/,
      'la page est servie mais pas publique : elle répondrait 401');
  });

  /**
   * Le pré-rendu tourne à la construction, sans serveur ni navigateur, et la
   * page est déclarée sans hydratation : le moindre état la rendrait muette.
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
   * Point de vigilance 1 : quelqu'un arrive ici par un lien direct ou une
   * recherche, sans jamais passer par le hub. La page doit donc se suffire —
   * une porte d'entrée, de quoi souscrire, et les mentions légales.
   */
  it('se suffit à elle-même, pour qui arrive sans passer par le hub', () => {
    const source = lire(PAGE);
    for (const piece of ['Entete', 'Souscrire', 'Pied']) {
      assert.match(source, new RegExp(`<${piece}\\b`),
        `la page ne porte pas ${piece} : elle dépend du hub pour exister`);
    }
  });

  /** L'anti-but : une page de métier nomme son monde, sinon elle ne sert à rien. */
  it('nomme la clinique, et jamais le monde du garage', () => {
    const source = sansBruit(lire(PAGE));
    const ancre = source.indexOf('<p className="mb-4 text-sm text-sur-fond-doux">');
    assert.notEqual(ancre, -1, "l'accroche du héros n'existe plus");
    assert.match(source.slice(ancre, source.indexOf('</p>', ancre)), /cliniqu/i,
      "l'accroche ne nomme pas la clinique");

    // Le pont vers l'autre vitrine a le droit de nommer le garage : c'est un
    // panneau indicateur. L'exemption est bornée à sa seule ligne.
    const pont = source.split('\n').findIndex((l) => l.includes('<AutreMetier'));
    assert.notEqual(pont, -1, "le pont vers la vitrine garage a disparu");
    const fautes = motsEnDur(PAGE)
      .filter((t) => MOTS_DU_GARAGE.test(t.mot))
      .filter((t) => t.ligne !== pont + 1)
      .map((t) => `${t.ligne}: ${t.extrait}`);
    assert.deepEqual(fautes, [],
      'la vitrine vétérinaire parle du monde du garage hors de son panneau');
  });
});
