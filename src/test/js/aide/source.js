/**
 * Lire un source en ignorant ses commentaires.
 *
 * <p>Une garde qui porte sur du CODE ne doit pas lire les commentaires : une
 * phrase de javadoc qui explique le défaut évité contient par construction les
 * mots du défaut. Mesuré le 2026-12-02 : la garde « `Exploitation.jsx`
 * n'écrit pas « médian » en dur » rougissait sur le commentaire qui expliquait
 * pourquoi on ne l'écrit plus en dur.
 *
 * <p>Deux gardes en ont besoin — `marque.test.js` et `lexique.test.js` — et
 * une copie divergerait, comme le dit déjà `aide/mots-en-dur.js`.
 */
export const sansCommentaires = (source) => source
  .replace(/\/\*[\s\S]*?\*\//g, '')
  .replace(/<!--[\s\S]*?-->/g, '')
  .replace(/^\s*\/\/.*$/gm, '');
