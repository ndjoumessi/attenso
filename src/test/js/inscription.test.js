import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');
const sansCommentaires = (source) => source
  .replace(/\/\*[\s\S]*?\*\//g, '')
  .replace(/^\s*\/\/.*$/gm, '');

const INSCRIPTION = 'front/src/inscription.jsx';

describe("la page d'inscription", () => {
  /**
   * Le défaut : sans réglage Stripe, la personne remplissait tout — nom,
   * adresse, mot de passe de douze caractères, formule, conditions — avant
   * d'apprendre en 503 que c'était fermé. La vitrine lui affirme pourtant que
   * « l'inscription prend trois minutes », et son appel à l'action principal
   * mène là.
   *
   * La page lit désormais le drapeau que le serveur sert avec les paliers, et
   * ne montre pas un formulaire qu'elle ne peut pas honorer.
   */
  it("ne montre pas de formulaire quand la souscription est fermée", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    assert.match(source, /ouverte/,
      "la page ne lit pas si la souscription est ouverte");
    // Le formulaire est conditionné, et la condition précède sa balise.
    const form = source.indexOf('<form onSubmit={soumettre}');
    assert.ok(form > 0, 'le formulaire est introuvable');
    assert.ok(source.lastIndexOf('ouverte', form) > 0,
      'rien ne conditionne le formulaire à l\'ouverture de la souscription');
  });

  /**
   * Et quand c'est fermé, la personne doit repartir avec quelque chose
   * d'actionnable. Un courriel en texte brut qu'il faut recopier n'en est pas.
   */
  it('donne un contact cliquable quand la souscription est fermée', () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    assert.match(source, /href="mailto:contact@attenso\.fr"/,
      'le contact n\'est pas cliquable');
  });

  /**
   * Une note de rédaction rendue à l'écran.
   *
   * Trouvée le 2026-11-30 en OUVRANT la page après un vrai paiement, pas en
   * la relisant : le dernier paragraphe de l'écran de résultat se terminait
   * par « La page en promettait deux, et le formulaire en demande trois. »
   * C'est la justification d'un correctif, adressée à qui relit le code — pas
   * au vétérinaire qui vient de payer et cherche comment se connecter. Son
   * histoire est consignée dans la documentation du test voisin, qui est sa
   * place.
   *
   * Les commentaires sont retirés AVANT de juger, et ce n'est pas un détail :
   * ceux de ce fichier parlent légitimement de « ce bloc » et du « défaut »
   * qu'ils réparent. Sans ce retrait la garde rougirait sur du code juste —
   * même piège que les lignes d'`import` comptées comme preuve d'un usage.
   */
  it("ne rend aucune note de rédaction à l'écran", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    // Des mots qui parlent de la page à qui l'écrit, jamais au client qui la
    // lit. Liste courte et nommée : « la page » ou « le formulaire » seuls
    // sont trop communs et feraient de faux rouges.
    const METALANGAGE = ['en promettait', 'ce paragraphe', 'cette garde',
      'ce bloc', 'le défaut'];
    const fautes = METALANGAGE.filter((mot) => source.includes(mot));
    assert.deepEqual(fautes, [],
      `${fautes.length} note(s) de rédaction rendue(s) à l'écran`);
  });

  /**
   * Même cul-de-sac que `/connexion` avant sa correction : on arrive ici
   * depuis la vitrine, et rien n'en ressortait.
   */
  it("offre une sortie vers le site et vers la connexion", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    // Le retour vient de la coquille partagée, qui porte la cible tactile.
    // `<Retour …/>` et non la balise nue : la sortie porte désormais une
    // destination, qui suit le métier d'où l'on vient. La propriété gardée
    // est « la page a une sortie », pas la liste de ses attributs.
    assert.match(source, /<Retour\b[^>]*\/>/, 'pas de retour au site');
    assert.ok(source.includes('href="/connexion"'), 'pas de lien « déjà un compte »');
  });

  /**
   * L'information existait depuis le début — `ReponseInscription` porte le
   * slug — et la page le jetait. Or aucun courriel de bienvenue n'existe :
   * cette page est la SEULE occasion pour une clinique d'apprendre son
   * identifiant de connexion.
   *
   * Pire que l'oubli : la page promettait « l'adresse et le mot de passe que
   * vous venez de choisir », deux choses, alors que le formulaire de connexion
   * en demande trois. La personne se retrouve devant un champ qu'elle
   * n'a jamais vu nommé.
   */
  it("nomme le slug comme l'identifiant de connexion, et le garde avec les adresses", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    assert.match(source, /reponse\.slug/,
      "le slug rendu par le serveur n'est toujours pas affiché");
    // Et nommé pour ce qu'il SERT : un slug montré sans dire à quoi il sert
    // est une chaîne de plus parmi trois adresses.
    assert.match(source, /identifiant de connexion/i,
      "le slug est montré sans être nommé comme identifiant de connexion");
    // La promesse corrigée : trois choses, pas deux.
    assert.doesNotMatch(source, /l'adresse et le mot de passe que vous venez/,
      'la page promet encore deux identifiants sur les trois que la connexion demande');
  });

  /**
   * Cette page CITE le libellé d'un champ qui vit dans une autre page, et
   * c'est tout l'objet du paragraphe : dire ce qu'on tapera à la connexion.
   * Les deux ont donc divergé une fois déjà — le champ s'appelait
   * « Clinique » sans que rien ne le nomme ici.
   *
   * La garde lit le libellé RÉEL dans le formulaire de connexion et le
   * cherche ici. Épingler le mot dans les deux fichiers aurait gardé une
   * façon d'écrire ; c'est l'accord des deux pages qui est la propriété.
   */
  it('cite le libellé exact du champ de connexion', () => {
    const connexion = sansCommentaires(lire('front/src/accueil/Connexion.jsx'));
    const trouve = connexion.match(/htmlFor="slug">([^<]+)<\/label>/);
    assert.ok(trouve, "le libellé du champ de connexion n'est plus lisible");
    const libelle = trouve[1].trim();
    const source = sansCommentaires(lire(INSCRIPTION));
    assert.ok(source.includes(`«&nbsp;${libelle}&nbsp;»`),
      `l'inscription ne cite pas le libellé « ${libelle} » du champ de connexion`);
  });

  /**
   * Le métier vient de la VITRINE d'où l'on arrive, et non d'un choix de plus
   * dans le formulaire : chaque champ demandé fait abandonner une part des
   * inscrits, et un garagiste qui vient de `/garage` ne doit pas avoir à le
   * déclarer.
   *
   * <p>Lu au moment de l'ENVOI et non au rendu : la page est pré-rendue, et
   * lire `location` pendant le rendu ferait diverger l'hydratation.
   */
  it("porte le métier de la vitrine jusqu'au serveur", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    assert.match(source, /metier: metierDeLaVitrine\(\)/,
      "le corps envoyé au serveur ne porte pas le métier");
    assert.match(source, /new URLSearchParams\(location\.search\)\.get\('metier'\)/,
      "le métier n'est pas lu dans l'URL de la vitrine");
    // Et jamais pendant le RENDU — c'est la propriété, et elle a survécu à
    // deux réécritures. « Rien après le premier `return (` » passait au vert,
    // parce que le premier `return (` du fichier n'est pas celui du
    // composant. « Exactement un site d'appel dans `soumettre` » a tenu
    // jusqu'à ce qu'un second site légitime apparaisse : l'effet qui demande
    // les paliers, pour que les libellés soient ceux de la vitrine d'où l'on
    // vient. La forme juste est donc : CHAQUE appel tombe dans une fenêtre
    // qui ne s'exécute pas au rendu.
    const fenetres = [
      ['effet', source.indexOf('useEffect(() => {'), source.indexOf('\n  }, []);')],
      ['envoi', source.indexOf('async function soumettre('),
        source.indexOf('\n  }', source.indexOf('async function soumettre('))],
    ];
    for (const [quoi, ouvre, ferme] of fenetres) {
      assert.ok(ouvre !== -1 && ferme > ouvre, `la fenêtre « ${quoi} » est introuvable`);
    }
    // `(?<!function )` : sans l'exclusion, la DÉCLARATION
    // `function metierDeLaVitrine()` compte pour un appel — la définition
    // prise pour un usage, le piège que ce dépôt connaît par cœur.
    const appels = [...source.matchAll(/(?<!function )metierDeLaVitrine\(\)/g)]
      .map((m) => m.index);
    assert.ok(appels.length >= 1, 'le métier de la vitrine n\'est plus lu nulle part');
    for (const appel of appels) {
      assert.ok(fenetres.some(([, ouvre, ferme]) => appel > ouvre && appel < ferme),
        `un appel à metierDeLaVitrine() est hors de l'effet et de l'envoi : `
        + 'il serait lu pendant le rendu, et le pré-rendu divergerait');
    }
  });

  /**
   * L'autre bout du même chemin : la vitrine garage doit poser le paramètre,
   * sinon le formulaire n'a rien à lire et un garagiste s'inscrit en
   * vétérinaire sans le savoir.
   */
  it('la vitrine garage mène à une inscription qui porte son métier', () => {
    const vitrine = sansCommentaires(lire('front/src/garage.jsx'));
    assert.match(vitrine, /\/inscription\?metier=garage/,
      "la vitrine garage ne transmet pas son métier à l'inscription");
  });

  /**
   * Le retour ramène à la vitrine d'où l'on vient, pas à la page d'accueil.
   *
   * <p>Depuis que `/` est un hub, un garagiste qui fait `/garage` →
   * `/inscription?metier=garage` → « ← Attenso » atterrissait sur du
   * générique et **perdait son métier**. S'il revenait s'inscrire, il créait
   * un locataire vétérinaire sans le savoir. Ce n'est pas une gêne de
   * navigation, c'est un mauvais compte en base.
   */
  it('ramène à la vitrine du métier, pas au hub', () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    assert.match(source, /<Retour href=\{retourVitrine\}/,
      'le retour de l\'inscription est figé : il ramène au hub');
    assert.match(source, /const \[retourVitrine, setRetourVitrine\] = useState\('\/'\)/,
      'le retour ne part pas du hub avant de connaître le métier — la page '
      + 'est pré-rendue, elle ne peut rien lire au premier rendu');
  });

  /**
   * Et il ne peut mener qu'à une vitrine CONNUE — par UN seul chemin.
   *
   * <p>Le comportement est gardé dans `lexique.test.js`, qui appelle
   * `vitrineDuMetier` et vérifie l'origine résolue. Ce qui reste à garder
   * ici, c'est que cette page n'ait pas d'AUTRE façon d'écrire sa
   * destination.
   *
   * <p>La garde d'avant exigeait `METIERS.includes(` quelque part dans le
   * fichier, sans rien relier ce jeton au `href`. Mutation mesurée : une
   * ligne ajoutée AU-DESSUS — `if (metier) setRetourVitrine(`/${metier}`)`,
   * le genre d'accident qu'une fusion produit — rouvrait la redirection
   * ouverte en laissant 435/435 vert. D'où le comptage : un seul
   * `setRetourVitrine(`, et son argument vient du lexique.
   */
  it("n'a qu'une seule façon d'écrire son retour", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    const poses = [...source.matchAll(/setRetourVitrine\(([^)]*)/g)];
    assert.equal(poses.length, 1,
      `${poses.length} écritures de la destination de retour `
      + `(${poses.map((m) => m[1].trim()).join(' | ')}) : une seule doit `
      + 'exister, sinon la dernière gagne et le contrôle devient un décor');
    assert.match(poses[0][1], /^vitrineDuMetier\(/,
      `la destination de retour est écrite « ${poses[0][1].trim()} » au lieu `
      + "de venir de `vitrineDuMetier` : redirection ouverte sur notre "
      + "propre page d'inscription, offerte à qui sait écrire une URL");
  });

  /**
   * Elle reste NEUTRE dans ses mots, « praticien » compris.
   *
   * <p>La neutralité est une décision écrite en tête du fichier : la page est
   * pré-rendue, aucun locataire n'existe encore, et lui faire deviner un
   * métier puis le corriger ferait clignoter le titre de la page la plus
   * importante du tunnel d'achat. C'est la vitrine d'où l'on arrive qui nomme
   * le monde.
   *
   * <p>Elle disait pourtant « pas le nombre de praticiens » : un garagiste
   * venu de `/garage` lisait un mot de clinique au moment de choisir sa
   * formule. La garde transversale ne pouvait pas le voir — « praticien »
   * n'est pas dans `SOURCES_DES_MOTS`, qui connaît « clinique », « animal »,
   * « vétérinaire », « consultation » et leurs symétriques de garage.
   *
   * <p>La liste est VOLONTAIREMENT locale et non ajoutée à la liste partagée :
   * `front/contenu/cgv.html` porte le même mot, et c'est de la prose
   * contractuelle — la changer est une décision de contrat, pas un correctif
   * de page. Élargir la liste partagée aurait fait rougir la garde de la prose
   * légale et forcé cette décision en passant.
   */
  it('ne nomme aucun métier, « praticien » compris', () => {
    const MOTS_D_UN_SEUL_METIER =
      /praticiens?|confr[èe]res?|m[ée]caniciens?|ponts?\b|baies?\b/i;
    const source = sansCommentaires(lire(INSCRIPTION));
    const fautes = source.split('\n')
      .map((ligne, i) => [i + 1, ligne])
      .filter(([, ligne]) => MOTS_D_UN_SEUL_METIER.test(ligne))
      .map(([n, ligne]) => `${n}: ${ligne.trim().slice(0, 90)}`);
    assert.deepEqual(fautes, [],
      "la page d'inscription emploie le vocabulaire d'un seul métier, alors "
      + 'que les deux y arrivent et qu\'elle est écrite pour convenir aux deux');
  });

  /**
   * Fermée, elle dit quand même CE QU'ELLE VEND.
   *
   * <p>Le commentaire de la branche fermée l'affirmait depuis le début — « Les
   * prix restent affichés plus bas : on dit ce qu'on vend, même quand on ne
   * peut pas le vendre » — et le code ne le faisait pas : la grille des
   * paliers vivait DANS le `<form>`, lui-même sous `ouverte === true`. Un
   * commentaire qui promet un comportement absent est pire qu'un comportement
   * absent : il décourage de vérifier.
   *
   * <p>Ce que ça coûte : un prospect arrive de la vitrine, qui annonce « à
   * partir de 69 € », trouve une page qui dit « pas encore ouverte » et plus
   * aucun prix. Il repart avec moins d'information qu'avant d'avoir cliqué.
   */
  it('affiche les prix même quand l\'inscription est fermée', () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    const grilles = [...source.matchAll(/paliers\.map\(/g)];
    assert.ok(grilles.length >= 1, 'la grille des paliers a disparu');

    // La propriété : au moins une grille vit HORS du bloc `ouverte === true`.
    // Bornée sur ce bloc et non sur le formulaire : c'est la condition qui
    // décide, et un jour le formulaire pourrait ne plus être une balise
    // `<form>` sans que la propriété change.
    const ouvre = source.indexOf('{ouverte === true && (');
    assert.notEqual(ouvre, -1, 'la branche « ouverte » a changé de forme');
    const dehors = grilles.filter((m) => m.index < ouvre);
    assert.ok(dehors.length >= 1,
      `les ${grilles.length} grille(s) de prix vivent toutes sous `
      + '« ouverte === true » : fermée, la page ne dit plus ce qu\'elle vend, '
      + "alors que la vitrine d'où l'on vient annonce « à partir de 69 € »");
  });

  /**
   * « Déjà un compte ? » emporte le métier, lui aussi.
   *
   * <p>Sans lui, un garagiste venu de `/garage` qui passe par ce lien
   * retrouve une page de connexion dont le retour mène au hub : la chaîne se
   * brise exactement là où elle vient d'être réparée.
   *
   * <p>Cette garde existe parce qu'elle MANQUAIT : retirer
   * `setLienConnexion(avecMetier(...))` ne faisait rougir aucune des dix
   * autres gardes de ce fichier. Mesuré.
   *
   * <p>L'AUTRE `/connexion` du fichier reste nu, et c'est voulu : l'écran de
   * résultat l'affiche comme une adresse à noter et à retaper. Un paramètre
   * de parcours dans une adresse qu'on recopie à la main est du bruit. La
   * garde ne compte donc que les écritures de l'état, pas les occurrences du
   * chemin.
   */
  it("emporte le métier jusqu'au lien « Déjà un compte ? »", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    const poses = [...source.matchAll(/setLienConnexion\(([^;]*)\)/g)];
    assert.equal(poses.length, 1,
      `${poses.length} écriture(s) du lien de connexion `
      + `(${poses.map((m) => m[1].trim()).join(' | ')}) : il en faut une, et `
      + 'une seule, sinon la dernière gagne');
    assert.match(poses[0][1], /^avecMetier\('\/connexion', /,
      `le lien de connexion est écrit « ${poses[0][1].trim()} » au lieu de `
      + "venir d'`avecMetier` : le métier se perd, et le retour de la page de "
      + 'connexion dépose sur le hub');
  });
});
