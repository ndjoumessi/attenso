import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { metiersDeLEnumere } from './aide/metiers.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const SECURITE = 'src/main/java/ai/attenso/config/ConfigurationSecurite.java';

/**
 * La garde qui manquait : chaque vitrine de métier est ouverte au public.
 *
 * <p><strong>Pourquoi elle existe.</strong> Les routes des vitrines sont
 * listées À LA MAIN dans `ConfigurationSecurite`, et rien ne les reliait à
 * l'énuméré. Une vitrine oubliée là répond 401 ou 403 : elle est servie, le
 * hub pointe vers elle, tous les autres tests sont verts, et seul un humain
 * qui ouvre la page le découvre. Sur une page d'acquisition, c'est le défaut
 * le plus coûteux possible.
 *
 * <p>Et ce n'est pas une hypothèse : le commentaire posé à côté de cette ligne
 * dans la configuration raconte que l'oubli s'est DÉJÀ produit — « Oubliée
 * ici, elle répondait 401 ». La leçon avait été écrite, mais pas gardée.
 *
 * <p>Même patron que `hub.test.js` : on lit le source Java, donc la garde n'a
 * aucune vérité à elle qui puisse se périmer.
 */
describe('les vitrines publiques', () => {
  it('ouvre publiquement la vitrine de chaque métier, et rien de plus', () => {
    const source = readFileSync(resolve(RACINE, SECURITE), 'utf8');
    const ligne = source.match(/requestMatchers\(((?:\s*"\/[a-z-]+",?)+)\s*\)\s*\n?\s*\.permitAll\(\)/);
    assert.ok(ligne,
      'la ligne des vitrines publiques est introuvable dans '
      + `${SECURITE} : extracteur cassé, et la garde ne garde donc plus rien`);

    const ouvertes = [...ligne[1].matchAll(/"\/([a-z-]+)"/g)].map((m) => m[1]);
    assert.ok(ouvertes.length >= 2,
      `${ouvertes.length} route(s) lue(s), extracteur cassé`);

    assert.deepEqual([...ouvertes].sort(), [...metiersDeLEnumere()].sort(),
      "une vitrine non ouverte répondrait 401 sur une page d'acquisition ; "
      + 'une route ouverte en trop est une fuite');
  });
});
