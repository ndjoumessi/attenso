import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

const RACINE = resolve(import.meta.dirname, '../../../..');

/**
 * Les mots que le métier décide, cherchés dans le source des écrans.
 *
 * <p>Pourquoi un fichier à part : deux gardes en ont besoin, et une copie
 * divergerait — comme `aide/balises.js`.
 */
const SOURCES_DES_MOTS = [
  // Le monde du vétérinaire…
  'cliniqu[a-zé]*', 'animal', 'animaux', 'esp[èe]ces?', 'v[ée]t[ée]rinaires?',
  'consultations?',
  // …et celui du garage, par symétrie. Un mot de garage écrit en dur dans un
  // écran partagé est exactement le même défaut, vu de l'autre côté : il
  // dirait « véhicule » à quelqu'un qui amène son chat.
  'garages?', 'garagistes?', 'v[ée]hicules?', 'interventions?', 'ateliers?',
  // …et celui du contrôle technique. « contrôleur » SEUL, et la symétrie est
  // ici volontairement PARTIELLE — mesuré le 2026-12-02, pas supposé :
  //
  //   `contr[ôo]leurs?`            → 0 faux positif
  //   + `contr[ôo]les?`, `centres?` → 24 faux positifs
  //
  // Les 24 sont presque tous le jeton CSS `border-bordure-controle` — le
  // « contrôle » d'un contrôle de formulaire, pas celui d'un centre — plus
  // `variante = 'centree'` qui contient « centre ». Le mot collisionne avec
  // le vocabulaire du système de design, et les exempter un par un rendrait
  // la garde illisible pour couvrir un mot qui veut dire autre chose.
  //
  // Ce qui reste donc NON gardé : un « contrôle » ou un « centre » écrit en
  // dur dans un écran partagé. « Contrôleur » est sans ambiguïté et couvre le
  // mot qui désigne le professionnel, lequel est la vraie fuite probable.
  'contr[ôo]leurs?',
].join('|');

/**
 * Le motif, NON global.
 *
 * <p>Un motif global partagé est un piège armé : `assert.match` et
 * `String.prototype.match` passent par `test()`, qui avance `lastIndex`, donc
 * l'appel suivant reprend au milieu du texte précédent. Ce dépôt l'a payé
 * deux fois. `motsEnDur` fabrique sa propre copie globale pour `matchAll`,
 * qui lui ne partage aucun état.
 */
export const MOTS_DU_METIER = new RegExp(SOURCES_DES_MOTS, 'i');

/** Le même, global, pour itérer. À ne jamais passer à `test()`. */
const TOUS_LES_MOTS = () => new RegExp(SOURCES_DES_MOTS, 'gi');

/**
 * Le source d'un fichier, commentaires et lignes d'`import` retirés.
 *
 * <p><strong>Les imports d'abord, et ce n'est pas une précaution.</strong> Ce
 * dépôt a déjà vu quatre gardes rester VERTES parce qu'une ligne
 * `import { BandeLegale } from …` portait le mot qu'elles cherchaient, alors
 * que la balise avait disparu du rendu. Une garde qui lit une ligne d'import
 * ne garde rien.
 *
 * <p>Les commentaires ensuite : c'est là que vivent les raisons, et une raison
 * a le droit de dire « animal ».
 */
export function sansBruit(source) {
  const sansCommentaires = source
    .replace(/\/\*[\s\S]*?\*\//g, '')
    // Le `[^:]` écarte `http://` : un `//` précédé de deux points n'ouvre pas
    // un commentaire, et sans cette garde la ligne entière disparaissait.
    .replace(/(^|[^:'"\\])\/\/[^\n]*/g, '$1');
  // Les imports, LIGNE PAR LIGNE et non par un motif multiligne.
  //
  // `/^\s*import[\s\S]*?from …/gm` marcherait sur l'état actuel du dépôt —
  // vérifié, deux caractères d'écart sur `inscription.jsx`. Mais son
  // `[\s\S]*?` traverse les sauts de ligne, donc sa fenêtre de lecture n'est
  // bornée que par le prochain `from '…'` en fin de ligne, où qu'il soit.
  // Le jour où un fichier en porte un hors d'un import, la garde cesse
  // silencieusement de voir tout ce qui précède. Une garde qui lit trop large
  // ment dans le seul sens qui ne se remarque pas : le vert.
  const lignes = sansCommentaires.split('\n');
  let dansImport = false;
  return lignes
    .map((ligne) => {
      if (!dansImport && /^\s*import\b/.test(ligne)) {
        dansImport = true;
      }
      if (!dansImport) {
        return ligne;
      }
      // L'instruction se termine à la ligne qui porte son point-virgule, ou
      // à un `from '…'` sans point-virgule.
      if (/;\s*$/.test(ligne) || /from\s+['"][^'"]*['"]\s*$/.test(ligne)) {
        dansImport = false;
      }
      return '';
    })
    .join('\n');
}

/**
 * Ce qui, autour d'une occurrence, en fait un IDENTIFIANT et non un mot lu.
 *
 * <p>Le renommage décidé pour ce travail s'arrête au texte visible : ni
 * identifiants, ni routes, ni clés de stockage, ni champs JSON. `etat.clinique`
 * est un champ d'API, `CLE_CLINIQUE` une clé de stockage, `/api/animaux` une
 * route : les renommer casserait un contrat pour un mot que personne ne lit.
 *
 * @param source le source nettoyé
 * @param debut l'index de l'occurrence dans ce source
 */
function estUnIdentifiant(source, debut, mot) {
  const avant = source[debut - 1] ?? '';
  // `etat.clinique`, `carnet.espece` : un champ d'API.
  if (avant === '.') {
    return true;
  }
  // Un jeton TOUT EN CAPITALES : `CLE_CLINIQUE`, `EN_CONSULTATION`, et la clé
  // de groupe `'CLINIQUE'` qui relie une vue à sa section.
  //
  // Le trou, nommé plutôt que caché : un libellé VISIBLE écrit tout en
  // capitales passerait. Il n'en reste aucun — les libellés de groupe
  // viennent de `libelleGroupe` — et en ajouter un serait de toute façon
  // contraire au reste du front, qui n'écrit jamais en capitales dans le
  // source (la mise en capitales est un `uppercase` de Tailwind).
  let d = debut;
  while (d > 0 && /[\w]/.test(source[d - 1])) d -= 1;
  let f = debut + mot.length;
  while (f < source.length && /[\w]/.test(source[f])) f += 1;
  const jeton = source.slice(d, f);
  if (jeton === jeton.toUpperCase() && /[A-Z]/.test(jeton)) {
    return true;
  }
  // La VALEUR d'un métier, comparée dans du code : `metier !== 'garage'`. Le
  // littéral entier est le mot, en minuscules, et c'est ce que le serveur
  // rend — pas une phrase. Les deux seules valeurs de l'énuméré sont nommées
  // ici, pas devinées par une forme : un libellé visible qui serait
  // exactement « garage » en minuscules passerait, et aucun n'existe.
  const guillemets = /['"`]/;
  if (guillemets.test(avant) && guillemets.test(source[debut + mot.length] ?? '')
      && (mot === 'garage' || mot === 'veterinaire')) {
    return true;
  }
  // Un segment de chemin : `/api/animaux`, `/t/${slug}/clinique`.
  //
  // « contient une barre » ne suffisait PAS, et une mutation l'a montré :
  // `<h2>Bienvenue dans notre clinique</h2>` passait au vert, parce que le
  // `/` de la balise fermante tombait dans le jeton. Un espace avant la
  // balise, et la même garde rougissait. Le discriminant doit ressembler à
  // un chemin, pas simplement porter une barre.
  let i = debut;
  while (i > 0 && !/[\s'"`]/.test(source[i - 1])) i -= 1;
  let j = debut + mot.length;
  while (j < source.length && !/[\s'"`]/.test(source[j])) j += 1;
  const jetonComplet = source.slice(i, j);
  return /^\.{0,2}\//.test(jetonComplet) || jetonComplet.includes('://');
}

/**
 * Les occurrences d'un mot du métier qui restent écrites en dur.
 *
 * @param chemin chemin relatif à la racine du dépôt
 * @returns {{ligne: number, mot: string, extrait: string}[]}
 */
export function motsEnDur(chemin) {
  const brut = readFileSync(resolve(RACINE, chemin), 'utf8');
  const net = sansBruit(brut);
  const trouves = [];
  // Pas de `/g` sur un `test()` : le drapeau rend `test` *stateful* et le
  // fichier suivant serait examiné à partir du milieu. Ici on itère sur
  // `matchAll`, qui ne partage pas d'état entre deux appels.
  for (const m of net.matchAll(TOUS_LES_MOTS())) {
    if (estUnIdentifiant(net, m.index, m[0])) continue;
    const ligne = net.slice(0, m.index).split('\n').length;
    const debutLigne = net.lastIndexOf('\n', m.index) + 1;
    let finLigne = net.indexOf('\n', m.index);
    if (finLigne === -1) finLigne = net.length;
    trouves.push({
      ligne,
      mot: m[0],
      extrait: net.slice(debutLigne, finLigne).trim().slice(0, 90),
    });
  }
  return trouves;
}
