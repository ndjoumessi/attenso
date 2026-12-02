import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

const RACINE = resolve(import.meta.dirname, '../../..');

/** Résolu depuis ce fichier, pas depuis le répertoire courant : `node --test`
 *  et `mvnw verify` ne partent pas du même endroit. */
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const sansCommentaires = (source) => source
  .replace(/\/\*[\s\S]*?\*\//g, '')
  .replace(/^\s*\/\/.*$/gm, '');

const CONNEXION = 'front/src/accueil/Connexion.jsx';

describe("la connexion au tableau", () => {
  /**
   * GARDE DE NON-RÉGRESSION, déclarée comme telle : la propriété est déjà
   * vraie, ce test n'a donc pas de phase rouge. Ce qu'il tient, c'est le jour
   * où quelqu'un réordonnera ces lignes en les croyant interchangeables.
   *
   * `doitOublierLeJournal` compare l'ANCIEN slug au nouveau. Inversé — l'écriture
   * d'abord —, le comparant serait le slug neuf, les deux seraient toujours
   * égaux, et le journal ne serait JAMAIS vidé en changeant de clinique : la
   * file et les gestes en attente de l'une s'afficheraient chez l'autre, sur
   * la même tablette. C'est le comportement n°1 des quatorze ; `vue-file.test.js`
   * en teste le prédicat, personne n'en testait l'appel.
   */
  it("oublie le journal AVANT de réécrire le slug, pas après", () => {
    const source = sansCommentaires(lire(CONNEXION));
    const lecture = source.indexOf('doitOublierLeJournal(');
    const ecriture = source.indexOf('setItem(CLE_SLUG');
    assert.ok(lecture > 0, 'doitOublierLeJournal n\'est plus appelé');
    assert.ok(ecriture > 0, 'le slug n\'est plus écrit');

    // Des INDICES, pas une distance. Une expression « lecture, puis écriture
    // dans les 200 caractères » prouve qu'UNE écriture suit la lecture ;
    // elle ne prouve pas qu'AUCUNE ne la précède. En ajouter une avant le
    // `if` tuait le comportement — `getItem` rendait le slug neuf, la
    // comparaison était toujours vraie — sans rien faire rougir.
    assert.ok(lecture < ecriture,
      'le slug est écrit avant d\'être lu : le journal ne sera jamais vidé '
      + 'en changeant de clinique, et la file de l\'une s\'affichera chez l\'autre');

    // Et la CONSÉQUENCE, pas seulement l'ordre : sans cet appel, la comparaison
    // est juste et ne sert à rien.
    assert.match(source, /viderJournal\(\)/, 'le journal n\'est jamais vidé');
  });

  /**
   * GARDE DE NON-RÉGRESSION. Comportement n°2 des quatorze : le mot de passe
   * quitte la mémoire de la page dès qu'il est parti, pour qu'un vidage mémoire
   * ou une extension ne le retrouve pas dans le champ.
   */
  it('vide le mot de passe de la page au succès', () => {
    const source = sansCommentaires(lire(CONNEXION));
    // Borné au CHEMIN DE SUCCÈS, entre l'appel et la remise du jeton.
    // Déplacé dans le `catch`, le vidage n'aurait plus lieu quand la connexion
    // RÉUSSIT — c'est-à-dire dans le seul cas qui compte —, et un balayage du
    // fichier n'y verrait que du feu.
    assert.match(source, /\.mdp\.value\s*=\s*['"]['"][\s\S]{0,120}?surConnexion\(/,
      'le mot de passe n\'est pas vidé sur le chemin de succès');
  });

  /**
   * C'est le premier écran qu'une clinique voit après s'être inscrite, et il
   * était un formulaire nu aligné en haut à gauche. La carte centrée le met au
   * même niveau que le tableau qu'il ouvre.
   *
   * `min-h-dvh` et non `min-h-screen` : sur mobile, `100vh` inclut la barre
   * d'adresse qui se rétracte, ce qui fait sauter la mise en page au défilement.
   */
  it('est une carte centrée, pas un formulaire nu', () => {
    const source = sansCommentaires(lire(CONNEXION));
    assert.match(source, /min-h-dvh/, 'la page ne prend pas la hauteur de la vue');
    assert.doesNotMatch(source, /min-h-screen/, '100vh saute sur mobile, utiliser dvh');

    // `place-items-center` SEUL, sans variante de point de rupture. La première
    // version acceptait `sm:items-center` par une alternative trop large — donc
    // elle autorisait le retour exact de l'erreur qu'un commit a retirée :
    // conditionner le centrage à la LARGEUR pour un risque de HAUTEUR.
    assert.match(source, /place-items-center/, 'le contenu n\'est pas centré');
    assert.doesNotMatch(source, /\b(?:sm|md|lg|xl):items-(?:center|start)/,
      'le centrage est de nouveau conditionné à la largeur');

    // Et la CARTE, pas seulement le centrage : sans ces trois classes sur un
    // même élément, le formulaire nu revient, simplement centré.
    assert.match(
      source,
      /<div className="[^"]*\bbg-surface\b[^"]*"|<div className="[\s\S]{0,200}?\bbg-surface\b[\s\S]{0,200}?"/,
      'la carte n\'a plus de surface',
    );
    for (const classe of ['border-bordure-douce', 'rounded-[var(--rayon-lg)]', 'shadow-2']) {
      assert.ok(source.includes(classe), `la carte a perdu « ${classe} »`);
    }
  });
});

describe('la connexion ne doit pas être un cul-de-sac', () => {
  /**
   * On arrive ici depuis la vitrine — son en-tête et son pied y mènent tous
   * deux — et rien n'en ressortait. Quelqu'un qui atterrit sur cette page sans
   * compte, ou qui veut seulement relire les tarifs, n'avait que le bouton
   * « précédent » du navigateur.
   *
   * Trois destinations, et trois seulement. Chaque contrôle ajouté à un écran
   * de connexion concurrence la seule action qui compte : entrer.
   */
  it('offre un retour au site, un chemin vers l\'inscription, et la bande légale', () => {
    const source = sansCommentaires(lire(CONNEXION));
    // Les trois destinations légales et le retour viennent désormais de la
    // coquille partagée : elles étaient recopiées sur trois pages, et une
    // seule copie portait les classes qui donnent 44 px. Cette garde demande
    // donc que la page EMPLOIE la coquille ; que la coquille mène bien aux
    // trois pages, et avec de vraies cibles, est tenu une fois pour toutes
    // par `chrome.test.js`.
    // `<Retour` et non `<Retour />` : la balise porte désormais une
    // destination. Épinglée sans attribut, la garde demandait une FAÇON
    // D'ÉCRIRE et rougissait sur le jour où le retour a cessé de déposer tout
    // le monde sur le hub. La propriété est qu'il y ait une sortie, et que sa
    // destination vienne du métier d'où l'on vient.
    assert.match(source, /<Retour\b/, 'le retour au site manque');
    assert.match(source, /<Retour\s+href=\{vitrineDuMetier\(/,
      'le retour ne dépend plus du métier : il déposerait tout le monde sur le '
      + "hub, et un garagiste y perdrait son monde en deux clics");
    assert.match(source, /<BandeLegale\s*\/>/, 'la bande légale manque');
    // Le chemin vers l'inscription, lui, appartient à cette page seule.
    assert.ok(source.includes('"/inscription"') || source.includes("'/inscription'"),
      "le chemin vers l'inscription manque");
  });

  /**
   * Les destinations qui exigent un slug ou un jeton — l'affiche, le comptoir,
   * le suivi d'un ticket — seraient INERTES pour un visiteur non connecté :
   * elles le mèneraient à une erreur. Et le tableau est ce que cette page sert
   * à atteindre ; y renvoyer serait circulaire.
   */
  it("ne propose aucune destination qu'un visiteur non connecté ne peut pas atteindre", () => {
    const source = sansCommentaires(lire(CONNEXION));
    for (const inerte of ['href="/affiche"', 'href="/accueil"', 'href="/t/', 'href="/s/']) {
      assert.ok(!source.includes(inerte),
        `« ${inerte} » mène à une erreur sans jeton : ce n'est pas une navigation, c'est une impasse`);
    }
  });

  /**
   * Trouvé en MESURANT, pas en regardant : « Inscrire ma clinique » faisait
   * 17 px de haut et les liens légaux 14, alors que la classe `cible-min`
   * était bien posée. Elle règle une hauteur MINIMALE, qui n'a aucun effet sur
   * un élément en ligne — il faut `inline-flex` ou `inline-block` pour qu'elle
   * s'applique.
   *
   * C'est la deuxième fois dans la même journée que ce projet rate une cible
   * tactile en posant la bonne classe au mauvais endroit.
   */
  it('donne une vraie cible tactile à chaque lien de navigation', () => {
    const source = sansCommentaires(lire(CONNEXION));
    // La page n'écrit plus qu'UN lien en propre, celui de l'inscription ;
    // les autres viennent de la coquille, gardée chez elle. Exiger trois
    // liens ici reviendrait à exiger qu'ils soient recopiés.
    const liens = source.match(/<a href=[^>]*>/g) ?? [];
    assert.equal(liens.length, 1,
      'la page écrit un lien de plus ou de moins que celui de l\'inscription');
    for (const lien of liens) {
      assert.match(lien, /cible-min/, `lien sans cible minimale : ${lien.slice(0, 60)}`);
      assert.match(lien, /inline-flex|inline-block/,
        `« cible-min » est sans effet sur un élément en ligne : ${lien.slice(0, 60)}`);
    }
  });

  /**
   * Le champ s'appelait « Clinique », sans un mot de plus — il dit
   * « Établissement » depuis que le produit sert plusieurs métiers. Le nom de
   * l'établissement ? Son slug ? Une clinique qui vient de s'inscrire n'a
   * jamais lu la réponse, et le slug n'est pas devinable — il est dérivé du
   * nom, mais tronqué et parfois suffixé d'un chiffre en cas de collision.
   *
   * L'indice renvoie à l'adresse du QR code, parce que c'est la seule trace
   * du slug que la clinique a sous les yeux : elle est imprimée et posée sur
   * son comptoir. Et ce n'est pas un secret — ce QR est public.
   */
  it('dit ce que le champ « Établissement » attend', () => {
    const source = sansCommentaires(lire(CONNEXION));
    assert.match(source, /aria-describedby="aide-slug"/,
      "le champ n'est pas relié à son aide");
    assert.match(source, /id="aide-slug"/, "l'aide du champ n'existe pas");
    // L'indice doit renvoyer à ce que la clinique a SOUS LES YEUX.
    assert.match(source, /\/t\//, "l'aide ne renvoie pas à l'adresse du comptoir");
  });
});

describe("l'oeil du mot de passe", () => {
  /**
   * Le bloc du champ de mot de passe, et lui seul.
   *
   * Borné de son étiquette au repère suivant : sans cette borne, « type=
   * "button" » serait trouvé sur le bouton « Mot de passe oublié ? », qui est
   * dix lignes plus bas et le porte déjà. La garde passerait sur une page où
   * l'œil n'existe pas.
   */
  const champMotDePasse = (source) => {
    const debut = source.indexOf('htmlFor="mdp"');
    // Jusqu'à l'étiquette SUIVANTE, et non jusqu'à `<Erreur>` : la case à
    // cocher s'intercale entre les deux, et une fenêtre qui l'engloberait
    // ferait passer les gardes de l'oeil sur les attributs de la case.
    const suivante = source.indexOf('htmlFor=', debut + 1);
    const fin = suivante > 0 ? suivante : source.indexOf('<Erreur>', debut);
    assert.ok(debut > 0 && fin > debut, 'le champ du mot de passe a changé de forme');
    return source.slice(debut, fin);
  };

  /**
   * On tape un mot de passe à l'aveugle sur une tablette, debout, au comptoir,
   * souvent avec un clavier tactile qui n'affiche pas la dernière lettre. L'œil
   * est ce qui évite le troisième essai — et le compteur à dix tentatives.
   *
   * Masqué PAR DÉFAUT : la valeur par défaut est la seule qui compte, puisque
   * c'est celle que la page a quand quelqu'un passe derrière le comptoir.
   */
  it('masque le mot de passe par défaut et le révèle par un état', () => {
    const source = sansCommentaires(lire(CONNEXION));
    const bloc = champMotDePasse(source);

    assert.match(bloc, /type=\{[^}]*mdpVisible[^}]*\}/,
      "le type du champ ne dépend d'aucun état : rien ne peut le révéler");
    assert.match(bloc, /'password'/,
      'le champ ne retombe jamais sur « password »');
    assert.match(source, /\[mdpVisible, setMdpVisible\] = useState\(false\)/,
      'le mot de passe est visible dès l\'ouverture de la page');
  });

  /**
   * `type="button"` n'est pas un détail de style : dans un `<form>`, un bouton
   * sans type vaut `submit`. L'œil enverrait donc le formulaire — à chaque clic,
   * avec un mot de passe à moitié tapé, et le compteur de tentatives tombe à
   * dix par dix minutes.
   */
  it("l'œil ne soumet pas le formulaire", () => {
    const bloc = champMotDePasse(sansCommentaires(lire(CONNEXION)));

    assert.match(bloc, /<button[^>]*type="button"/,
      'le bouton de révélation soumet le formulaire à chaque clic');
  });

  /**
   * Une icône seule n'a pas de nom. Et le nom doit SUIVRE l'état : « Afficher »
   * sur un mot de passe déjà affiché envoie à l'inverse de ce qui va se passer.
   */
  it("l'œil dit ce qu'il fait, dans les deux états", () => {
    const bloc = champMotDePasse(sansCommentaires(lire(CONNEXION)));

    assert.match(bloc, /aria-label=/, "le bouton n'a aucun nom accessible");
    assert.match(bloc, /Afficher le mot de passe/,
      'le nom ne couvre pas l\'état masqué');
    assert.match(bloc, /Masquer le mot de passe/,
      'le nom ne couvre pas l\'état révélé');
  });
});

describe('ce que la page de connexion repropose', () => {
  const SESSION = 'front/src/accueil/session.js';

  /**
   * Le comptoir retape chaque matin trois champs dont deux ne changent jamais :
   * la session dure douze heures (`attenso.jeton.duree-personnel=PT12H`).
   */
  it("reprend l'établissement et l'adresse du dernier succès", () => {
    const source = sansCommentaires(lire(CONNEXION));

    const slug = source.slice(source.indexOf('id="slug"'),
      source.indexOf('aide-slug'));
    const email = source.slice(source.indexOf('id="email"'),
      source.indexOf('htmlFor="mdp"'));

    assert.match(slug, /defaultValue=/,
      "l'établissement n'est jamais repris : le comptoir le retape chaque matin");
    assert.match(email, /defaultValue=/, "l'adresse n'est jamais reprise");
  });

  /**
   * Écrite au SUCCÈS seulement. Retenir un établissement refusé reproposerait
   * chaque matin la valeur qui ne marche pas.
   */
  it('ne retient qu\'après un succès, et oublie quand la case est décochée', () => {
    const source = sansCommentaires(lire(CONNEXION));
    const appel = source.indexOf("appel('/api/connexion'");
    const retenir = source.indexOf('retenirLaConnexion(');
    const oublier = source.indexOf('oublierLaConnexion(');

    assert.ok(retenir > appel && appel > 0,
      'la mémoire est écrite avant de savoir si la connexion a réussi');
    assert.ok(oublier > appel,
      'décocher la case ne supprime rien : la mémoire survit au refus');
  });

  /**
   * GARDE D'ABSENCE, accompagnée de la garde de présence ci-dessus — seule,
   * elle passerait d'autant mieux que plus rien ne serait retenu.
   *
   * Le mot de passe est effacé du champ dès qu'il est parti, délibérément. Le
   * ranger dans le stockage reviendrait sur ce choix, en clair, sur une
   * tablette posée sur un comptoir public — et l'oeil l'afficherait en un clic.
   */
  it('ne range jamais le mot de passe', () => {
    const source = sansCommentaires(lire(CONNEXION));
    const debut = source.indexOf('retenirLaConnexion(');
    const appelRetenir = source.slice(debut, source.indexOf(')', debut) + 1);

    assert.ok(debut > 0, 'rien ne retient plus rien');
    assert.doesNotMatch(appelRetenir, /mdp|motDePasse|password/,
      'le mot de passe entre dans le stockage : ' + appelRetenir);
  });

  /**
   * Se déconnecter n'est pas oublier sur quel comptoir on travaille. Si
   * `oublierSession` emportait cette clé, la case serait vidée à chaque 401 et
   * ne servirait à rien.
   */
  it('garde la mémoire quand la session est oubliée', () => {
    const source = sansCommentaires(lire(SESSION));
    const corps = source.slice(source.indexOf('export function oublierSession'),
      source.indexOf('export function oublierSession') + 400);

    assert.match(source, /CLE_MEMOIRE/, 'la clé de mémoire n\'existe pas');
    assert.doesNotMatch(corps, /CLE_MEMOIRE/,
      'la déconnexion efface aussi ce que la page repropose');
  });
});
