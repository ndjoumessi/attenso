import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

const RACINE = resolve(import.meta.dirname, '../../../..');

/**
 * Les métiers, lus dans `Metier.java` et non recopiés.
 *
 * <p><strong>Pourquoi un fichier à part.</strong> Trois gardes en ont besoin —
 * `lexique.test.js`, `hub.test.js`, `routes-publiques.test.js` — et le
 * commentaire d'`aide/mots-en-dur.js` dit déjà la règle : « deux gardes en ont
 * besoin, et une copie divergerait ». À trois copies, la divergence n'est plus
 * un risque mais une échéance.
 *
 * <p>Le `replace` du souligné RECOPIE {@code Metier.valeurBase()}, qui rend un
 * tiret : la route d'une vitrine est liée au nom de la constante, et les
 * extracteurs de ce dépôt lisent `[a-z-]*`. Ce n'est donc pas un
 * assouplissement de garde, c'est le miroir exact de la production.
 *
 * <p>Les commentaires Java sont retirés avant la lecture : une constante citée
 * dans une phrase de javadoc n'est pas une constante de l'énuméré.
 */
export function metiersDeLEnumere() {
  const source = readFileSync(
    resolve(RACINE, 'src/main/java/ai/attenso/tenant/Metier.java'), 'utf8')
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/(^|[^:'"`])\/\/[^\n]*/g, '$1');
  const corps = source.slice(source.indexOf('enum Metier'));
  const declaration = corps.slice(0, corps.indexOf(';'));
  const constantes = declaration.match(/\b[A-Z][A-Z_]+\b/g) ?? [];

  // Le détecteur d'extracteur cassé, et il ne doit PAS être un seuil en dur.
  //
  // `>= 2` ne se déclenchait plus dès qu'un troisième métier est arrivé : un
  // extracteur qui n'en relirait que deux sur trois passait, et les trois
  // gardes qui dépendent de ce fichier rétrécissaient EN SILENCE aux anciens
  // métiers, le nouveau lexique cessant d'être gardé. Un affaiblissement par
  // omission, ce qui est le plus difficile à voir.
  //
  // On compte donc les constantes par un SECOND chemin, indépendant du motif :
  // les virgules de la déclaration. Si le motif en manque une, les deux
  // comptes divergent et le test le dit.
  const parLesVirgules = declaration.split(',').filter((m) => /[A-Z]/.test(m)).length;
  assert.equal(constantes.length, parLesVirgules,
    `l'énuméré Metier n'a pas été relu correctement : le motif trouve `
    + `${constantes.length} constante(s) (${constantes}) là où la déclaration `
    + `en sépare ${parLesVirgules}`);
  assert.ok(constantes.length >= 2,
    `l'énuméré Metier est illisible : ${constantes}`);

  return constantes.map((c) => c.toLowerCase().replace(/_/g, '-'));
}
