import assert from 'node:assert/strict';
import { execSync } from 'node:child_process';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

const RACINE = resolve(import.meta.dirname, '../../..');

/**
 * Les sorties de la construction ne sont pas versionnées.
 *
 * <p>La règle est écrite dans `.gitignore`, au-dessus des seize pages qu'il
 * liste une par une : « ces fichiers sont régénérés par
 * `mvn generate-resources`, et les committer ferait deux vérités pour une
 * seule page. » Elle n'était gardée par rien, et `veterinaire.html` est
 * entrée suivie — seul `.html` suivi de tout `static/app/`, retouchée deux
 * fois en deux commits. Le fichier versionné embarquait le nom haché de la
 * feuille de style : il redevenait sale au premier changement de CSS, et la
 * deuxième vérité commençait là.
 *
 * <p>La liste nominative de `.gitignore` est le vrai défaut de fond — une
 * dix-septième page s'y oubliera aussi. Cette garde la rattrape : elle lit
 * ce que git SUIT, pas ce que `.gitignore` déclare.
 */
describe('les sorties de la construction', () => {
  it("ne sont pas versionnées dans static/app", () => {
    const suivis = execSync(
      'git ls-files src/main/resources/static/app src/main/resources/static/sw.js',
      { cwd: RACINE },
    ).toString().trim().split('\n').filter(Boolean);

    // Bornée à ce que Vite PRODUIT. `static/app/` porte aussi des sources
    // écrites à la main — `attenso.js`, `formats.js`, `journal.js`,
    // `jetons.css` et les cinq `vue-*.js`, qui sont sans dépendances par
    // construction et versionnées à juste titre. Une première version
    // demandait de supprimer ces neuf-là.
    const sorties = suivis.filter((f) => /\.html$/.test(f)
      || /\/(manifeste\.json|sw\.js)$/.test(f)
      || f.includes('/assets/'));
    assert.deepEqual(sorties, [],
      `git suit ${sorties.length} sortie(s) de construction : `
      + `${sorties.join(', ')} — deux vérités pour une seule page, et un `
      + 'conflit à chaque reconstruction');
  });
});
