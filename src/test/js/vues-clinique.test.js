import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

/**
 * Le même source, commentaires retirés : ces gardes portent sur ce que le code
 * FAIT, et un jeton cité dans un commentaire ne doit pas les satisfaire.
 */
const sansCommentaires = (source) => source
  .replace(/\/\*[\s\S]*?\*\//g, '')
  .split('\n')
  .filter((l) => !/^\s*(\/\/|\*)/.test(l))
  .join('\n');

const AFFICHE = 'front/src/accueil/vues/Affiche.jsx';
const TABLEAU = 'front/src/accueil.jsx';

/** Le source d'`Affiche`, de son `export function` à la fin du fichier. */
const corpsAffiche = () => {
  const source = sansCommentaires(lire(AFFICHE));
  const debut = source.indexOf('export function Affiche(');
  assert.notEqual(debut, -1, 'Affiche introuvable');
  return source.slice(debut);
};

describe('la vue Affiche', () => {
  it("l'affiche s'imprime dans un nouvel onglet, sans quitter le tableau", () => {
    // Le lien « Retour au tableau » de /affiche mène à /connexion : le suivre
    // ferait perdre au personnel l'état du tableau.
    //
    // UNE expression, UNE balise : trois lookaheads bornés à l'intérieur d'un
    // même `<a …>` (`[^>]*` ne franchit pas le `>` qui le ferme). Trois jetons
    // cherchés dans tout le fichier tomberaient sur des éléments différents.
    // `rel="noopener"` : la convention d'inscription.jsx, et sans elle la page
    // ouverte obtient `window.opener` vers le tableau du personnel.
    assert.match(corpsAffiche(),
      /<a\b(?=[^>]*\bhref=(?:"\/affiche"|\{"\/affiche"\}))(?=[^>]*\btarget="_blank")(?=[^>]*\brel="[^"]*\bnoopener\b[^"]*")[^>]*>/,
      "le lien vers /affiche n'a pas, sur le MÊME élément, href, target=\"_blank\" et rel=\"noopener\"");
  });

  it("trois états, pas deux : en cours, chargée, en échec", () => {
    const corps = corpsAffiche();
    assert.match(corps, /\[affiche, setAffiche\] = useState\(null\)/,
      "l'affiche démarre autrement que `null` : faux aperçu vide au chargement");
    // `<Erreur>` DIRECTEMENT sous la condition, sans div d'écartement : la
    // gouttière vit sur le bloc qui contient tout (`gap-4`), et un `mt-4`
    // survivant s'y ajouterait au lieu de s'y substituer. Resserré, donc, et
    // non assoupli : plus aucune balise n'est tolérée entre les deux.
    assert.match(corps, /\{echec && \(\s*<Erreur>\s*L'affiche n'a pas pu être chargée/,
      "l'échec du chargement ne se dit pas");
    assert.match(corps, /\{!affiche && !echec && \(\s*<p role="status"[^>]*>\s*Chargement de l'affiche/,
      "l'attente de la réponse ne se dit pas, ou sa condition n'est plus liée à l'échec");
    assert.match(corps, /\.catch\(\(\) => \{ if \(!annule\) setEchec\(true\); \}\)/,
      "le catch ne pose pas l'échec");
    assert.match(corps, /\{affiche && \(\s*<div[^>]*>\s*<p[^>]*>\{affiche\.nom\}/,
      "l'aperçu n'est pas conditionné à la réponse");
  });

  it("la vue montre le QR, l'adresse lisible et la promesse, DANS le bloc chargé", () => {
    const corps = corpsAffiche();
    // Le bloc, de `{affiche && (` à son `)}` (huit espaces, seul à ce retrait) :
    // hors de lui, `affiche.qr` serait lu quand `affiche` vaut `null`.
    // Huit et non six : la vue vit depuis dans le bloc centré qui porte sa
    // largeur, un cran plus profond. Ce retrait BORNE la fenêtre de lecture,
    // il n'est pas décoratif — s'il cesse d'être juste, la garde ne trouve
    // plus le bloc et rougit, elle ne se met pas à lire trop large.
    const bloc = corps.match(/\{affiche && \(([\s\S]*?)\n {8}\)\}/);
    assert.ok(bloc, "le bloc `{affiche && (` est introuvable");
    // Un autre bloc `{… && (` à ce retrait dans la fenêtre : l'extraction aurait
    // avalé jusqu'à un second `)}`, et un <Qr> entre les deux passerait.
    assert.ok(!bloc[1].includes('\n        {'), "le bloc extrait déborde sur un bloc frère");
    assert.match(bloc[1], /<Qr qr=\{affiche\.qr\}/, "le QR n'est pas dans l'aperçu");
    assert.match(bloc[1], /\{urlLisible\(affiche\.url\)\}/,
      "l'adresse n'est pas écrite sous sa forme lisible");
    assert.match(bloc[1], /\{promesse\(affiche\)\}/,
      "la promesse faite au client n'est pas dans l'aperçu");
    // Une seule occurrence de chacun, et c'est celle du bloc.
    assert.equal(corps.split('<Qr ').length, 2, 'un <Qr> hors du bloc chargé');
    assert.equal(corps.split('promesse(').length, 2, 'un appel à promesse hors du bloc');
    assert.equal(corps.split('urlLisible(').length, 2, 'un appel à urlLisible hors du bloc');
    assert.match(sansCommentaires(lire(AFFICHE)), /import \{[^}]*\burlLisible\b[^}]*\} from/);
  });

  it("l'appel porte le jeton, et la réponse peuple l'aperçu en effaçant l'échec", () => {
    const corps = corpsAffiche();
    assert.match(corps, /appel\('\/api\/affiche', \{ headers: entete\(jeton\) \}\)/,
      "l'appel part sans le jeton");
    // UNE expression : le peuplement et la remise à zéro de l'échec sont sur
    // le chemin de SUCCÈS. Sans le premier, « Chargement » reste affiché pour
    // toujours ; sans la seconde, l'erreur survit à une relecture réussie.
    assert.match(corps,
      /\.then\(\(recu\) => \{ if \(!annule\) \{ setAffiche\(recu\); setEchec\(false\); \} \}\)/,
      "le succès ne peuple pas l'aperçu, ou ne remet pas l'échec à zéro");
    assert.match(corps, /\}, \[jeton\]\);/,
      "le chargement ne se refait plus quand le jeton change");
  });

  it("l'appel est annulé au démontage, et ne relit pas en boucle", () => {
    const corps = corpsAffiche();
    assert.match(corps, /let annule = false;[\s\S]{0,400}return \(\) => \{ annule = true; \};/);
    assert.ok(!/setInterval/.test(corps));
  });

  it("la composition se centre dans la hauteur — et la colonne du tableau le lui permet", () => {
    // DEUX MOITIÉS, et c'est tout le sujet. `grow` posé sur le bloc de
    // l'affiche est INERTE si la colonne du tableau n'est pas elle-même une
    // colonne flex : les classes restent écrites, le vide revient, et une
    // garde qui ne lirait qu'un seul des deux fichiers resterait verte.
    // Mesuré avant le correctif, à 1280 × 900 : 246 px sous le bouton.
    const groupe = corpsAffiche().match(/<div className="([^"]*\bgrow\b[^"]*)"/);
    assert.ok(groupe, "aucun bloc de l'affiche ne grandit dans la hauteur disponible");
    const classes = groupe[1].split(/\s+/);
    for (const classe of ['flex', 'flex-col', 'justify-center', 'mx-auto', 'max-w-lg']) {
      assert.ok(classes.includes(classe),
        `le bloc de l'affiche n'est pas \`${classe}\` : ${groupe[1]}`);
    }

    const colonne = sansCommentaires(lire(TABLEAU))
      .match(/id="tableau"[\s\S]{0,200}?className=\{`([^`]*)`\}/);
    assert.ok(colonne, "la colonne du tableau est introuvable");
    const colonneClasses = colonne[1].split(/\s+/);
    for (const classe of ['flex', 'flex-col', 'grow']) {
      assert.ok(colonneClasses.includes(classe),
        `la colonne du tableau n'est pas \`${classe}\` : le \`grow\` de l'affiche `
        + `est inerte et le vide revient sans qu'une classe ait bougé dans la vue`);
    }
  });

  it("l'action est ancrée à la carte : une seule largeur, et le bouton l'épouse", () => {
    const corps = corpsAffiche();
    // Le bouton flottait seul sous une carte de 512 px dans une colonne de
    // 768, à sa largeur de texte — 253 px mesurés. La largeur vit désormais
    // sur le bloc qui les contient tous les deux, écrite UNE fois : deux
    // `max-w-lg` pourraient diverger, et c'est ce qui était arrivé.
    assert.equal(corps.split('max-w-lg').length - 1, 1,
      "la largeur de l'affiche est écrite deux fois : la carte et son action divergeront");
    assert.match(corps,
      /<a\b(?=[^>]*\bhref="\/affiche")(?=[^>]*\bw-full\b)[^>]*>/,
      "le bouton d'impression n'épouse pas la largeur de la carte");
    assert.match(corps, /\{affiche && \(\s*<div\b(?=[^>]*\bw-full\b)[^>]*>/,
      "la carte ne remplit pas la largeur du bloc");

    // DANS le bloc centré, HORS de la carte, et le comptage dit les deux à la
    // fois : un seul `</div>` reste après le lien — celui du bloc. Sorti du
    // bloc il n'en resterait aucun ; glissé dans la carte, deux — et la carte
    // est l'aperçu du papier, qui ne porte pas de bouton.
    const apres = corps.slice(corps.indexOf('href="/affiche"'));
    assert.equal(apres.split('</div>').length - 1, 1,
      "le bouton n'est plus dans le bloc centré et hors de la carte");
  });
});

describe("le titre n'est pas écrit deux fois", () => {
  const tableau = sansCommentaires(lire(TABLEAU));

  for (const nom of ['Affiche', 'MotDePasse']) {
    it(`${nom} : la vue passe titre={false}`, () => {
      assert.match(tableau, new RegExp(`<${nom}\\b[^>]*\\btitre=\\{false\\}[^>]*/>`),
        "la vue laisse la section redoubler le h1 de l'en-tête");
    });
  }

  it("Affiche : la section déclare `titre = true` et conditionne son Titre", () => {
    const corps = corpsAffiche();
    assert.match(corps, /export function Affiche\(\{[^}]*\btitre = true\b[^}]*\}\)/);
    assert.match(corps, /\{titre && <Titre>L'affiche du comptoir<\/Titre>\}/);
  });

  it("MotDePasse : la section déclare `titre = true` et conditionne son Titre", () => {
    assert.match(tableau, /function MotDePasse\(\{[^}]*\btitre = true\b[^}]*\}\)/);
    assert.match(tableau, /\{titre && <Titre>Mon mot de passe<\/Titre>\}/);
  });

  it("le tableau monte Affiche depuis la vue, et ne la définit plus", () => {
    assert.match(tableau, /import \{ Affiche \} from '\.\/accueil\/vues\/Affiche\.jsx'/);
    assert.ok(!/\nfunction Affiche\(/.test(tableau));
  });
});

describe('Mon compte : le changement de mot de passe', () => {
  /** Le corps de `MotDePasse`, de sa déclaration à la fonction suivante. */
  const corpsMotDePasse = () => {
    const source = sansCommentaires(lire(TABLEAU));
    const debut = source.indexOf('function MotDePasse(');
    assert.notEqual(debut, -1, 'MotDePasse introuvable');
    const suite = source.indexOf('\nfunction ', debut + 1);
    return suite === -1 ? source.slice(debut) : source.slice(debut, suite);
  };

  it('garde le jeton neuf que le serveur rend, dans le chemin de succès', () => {
    // Sans lui la page recharge avec l'ancien jeton, déjà fermé côté serveur :
    // le gérant retombe sur la connexion sans voir que son mot de passe a changé.
    const corps = corpsMotDePasse();
    const essai = corps.match(/try \{([\s\S]*?)\} catch \(/);
    assert.ok(essai, 'le try est introuvable');
    assert.match(essai[1], /localStorage\.setItem\(CLE_JETON, reponse\.jeton\);/,
      'le jeton neuf n\'est pas gardé avant le rechargement');
  });

  it('rend le formulaire après un refus : le catch dit l\'erreur ET libère le bouton', () => {
    // UNE expression : sans `setEnvoi(false)` dans le catch, le bouton reste
    // figé sur « Un instant… » après une saisie erronée.
    assert.match(corpsMotDePasse(),
      /\} catch \((\w+)\) \{\s*setErreur\(\1\.reseau \? 'Serveur injoignable\.' : \1\.message\);\s*setEnvoi\(false\);\s*\}/,
      "le catch n'affiche pas l'erreur, ou ne libère pas le bouton");
  });
});
