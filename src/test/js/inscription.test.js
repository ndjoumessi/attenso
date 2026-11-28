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
   * Même cul-de-sac que `/connexion` avant sa correction : on arrive ici
   * depuis la vitrine, et rien n'en ressortait.
   */
  it("offre une sortie vers le site et vers la connexion", () => {
    const source = sansCommentaires(lire(INSCRIPTION));
    // Le retour vient de la coquille partagée, qui porte la cible tactile.
    assert.match(source, /<Retour\s*\/>/, 'pas de retour au site');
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
   * en demande trois. La personne se retrouve devant un champ « Clinique »
   * sans avoir jamais lu ce qu'il attend.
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
});
