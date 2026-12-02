import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

/**
 * Chaque page construite par Vite est ignorée par git.
 *
 * <p><strong>Pourquoi cette garde existe.</strong> `.gitignore` liste les
 * sorties de Vite UNE PAR UNE, et le commentaire qui les précède dit le prix
 * d'un oubli : « les committer ferait deux vérités pour une seule page ». La
 * troisième vitrine a été ajoutée sans sa ligne, et son HTML construit est
 * resté non suivi dans un dépôt PUBLIC — un `git add -A` l'y faisait entrer.
 * Rien ne le voyait.
 *
 * <p>Les deux listes sont dérivées, pas recopiées : les entrées viennent de
 * `vite.config.js`, les lignes ignorées de `.gitignore`. La garde n'a donc
 * aucune vérité à elle qui puisse se périmer.
 */
describe('les sorties de construction', () => {
  it('sont toutes ignorées par git', () => {
    const config = lire('front/vite.config.js');
    const entrees = [...config.matchAll(/'app\/([a-z-]+)\.html'/g)].map((m) => m[1]);
    assert.ok(entrees.length >= 10,
      `${entrees.length} entrée(s) lue(s) dans vite.config.js, extracteur cassé`);

    const ignore = lire('.gitignore');
    const oubliees = entrees.filter(
      (nom) => !ignore.includes(`/src/main/resources/static/app/${nom}.html`));

    assert.deepEqual(oubliees, [],
      'page(s) construite(s) non ignorée(s) : un `git add -A` les ferait entrer '
      + 'dans un dépôt public, et il y aurait deux vérités pour une seule page');
  });
});
