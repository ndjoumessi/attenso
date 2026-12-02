import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { invitationEnAttente } from '../../../front/src/accueil/comptes.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const rendu = (source) => source
  .replace(/\/\*[\s\S]*?\*\//g, '')
  .replace(/^\s*\/\/.*$/gm, '')
  .replace(/^import[\s\S]*?;$/gm, '');

const EXPLOITATION = 'front/src/accueil/Exploitation.jsx';

/**
 * TROUVÉ EN REGARDANT : j'ai cliqué « Désactiver » sur le seul compte gérant,
 * et le refus s'est affiché en haut, DANS LE FORMULAIRE D'INVITATION, entre
 * le menu « Rôle » et le bouton « Inviter ».
 *
 * <p>Le message lui-même est juste et dit quoi faire — « Il doit rester au
 * moins un gérant actif. Nommez d'abord quelqu'un d'autre gérant, puis
 * recommencez. » — et le serveur garde bien (`DerniereGerance`). C'est sa
 * PLACE qui ment : on croit que l'invitation a échoué, et le compte qu'on
 * visait n'affiche rien.
 *
 * <p>La cause : une seule variable d'erreur, alimentée par tous les gestes et
 * rendue à un seul endroit.
 */
describe("le refus d'un geste s'affiche là où le geste a été fait", () => {
  it("retient la CIBLE du refus, pas seulement son message", () => {
    const source = rendu(lire(EXPLOITATION));
    assert.match(source, /setErreurEquipe\(\s*\{[\s\S]{0,160}?cible/,
      "l'erreur ne porte pas la cible du geste : elle ne peut pas s'afficher au bon endroit");
  });

  it("n'affiche dans le formulaire que le refus d'une invitation", () => {
    const source = rendu(lire(EXPLOITATION));
    // Fenêtre bornée : la condition doit tenir à l'`Erreur` du formulaire.
    assert.match(source, /erreurEquipe\?\.cible === 'invitation'[\s\S]{0,120}?<\/Erreur>|<Erreur>\{erreurEquipe\?\.cible === 'invitation'/,
      "le formulaire d'invitation affiche encore les refus des autres gestes");
  });

  it('affiche le refus sur la ligne du compte visé', () => {
    const source = rendu(lire(EXPLOITATION));
    assert.match(source, /erreurEquipe\?\.cible === membre\.id/,
      'la ligne du compte visé ne montre pas son refus');
  });

  /**
   * Chaque geste doit DIRE sa cible. Un appel qui l'oublie retombe dans le
   * silence d'origine : l'erreur existe et ne s'affiche nulle part.
   */
  it('chaque geste nomme sa cible', () => {
    const source = rendu(lire(EXPLOITATION));
    // PAR COMPTAGE, sur un paramètre NOMMÉ. Ma première version lisait les
    // arguments avec `[^)]*`, qui s'arrête au premier `)` — or la route
    // contient `${membre.id}` et des parenthèses. La garde retrouvait donc
    // « membre.id » dans la ROUTE et restait verte sans l'argument : une
    // mutation y a survécu. Le paramètre nommé rend la correspondance
    // comptable, et un appel sans cible fait tomber le compte.
    // La DÉFINITION `function agir({ … })` se comptait comme un appel :
    // 4 gestes pour 3 cibles, et la garde tombait sur un code juste.
    const gestes = (source.match(/(?<!function )agir\(\{/g) ?? []).length;
    const cibles = (source.match(/\bcible:/g) ?? []).length;
    assert.ok(gestes >= 3, `trop peu de gestes trouvés : ${gestes}`);
    assert.equal(cibles, gestes,
      `${gestes} gestes pour ${cibles} cibles : un refus ne s'affichera nulle part`);
  });
});

/**
 * Ce qu'est une invitation en attente.
 *
 * <p><strong>Le défaut réparé, signalé par Nelson le 2026-12-02.</strong> La
 * liste affichait une pastille « invitation en attente » — donc l'information
 * existait — mais n'offrait AUCUN geste. Réinviter la même adresse par le
 * formulaire se fait refuser, le compte existant déjà, et le refus conseillait
 * même de « réactiver son compte » alors qu'il est actif. Le gérant voyait le
 * problème et n'avait rien à cliquer.
 *
 * <p>Une fonction plutôt que la condition écrite deux fois dans le JSX : elle
 * commande la pastille ET le bouton, et une garde qui lit le source ne
 * constate qu'une façon d'écrire la condition, pas la condition elle-même.
 */
describe("l'invitation en attente", () => {
  it('attend quand le compte est actif sans mot de passe choisi', () => {
    assert.equal(
      invitationEnAttente({ actif: true, aChoisiSonMotDePasse: false }), true);
  });

  it("n'attend plus une fois le mot de passe choisi", () => {
    assert.equal(
      invitationEnAttente({ actif: true, aChoisiSonMotDePasse: true }), false);
  });

  /**
   * Un compte désactivé n'attend rien : il a été fermé. Lui proposer de
   * renvoyer l'invitation inviterait quelqu'un qu'on vient d'écarter.
   */
  it("n'attend rien sur un compte désactivé", () => {
    assert.equal(
      invitationEnAttente({ actif: false, aChoisiSonMotDePasse: false }), false);
    assert.equal(
      invitationEnAttente({ actif: false, aChoisiSonMotDePasse: true }), false);
  });
});

/**
 * Le geste n'est offert QUE sur une ligne en attente.
 *
 * <p><strong>Pourquoi une fenêtre bornée, et pas « les deux chaînes sont
 * présentes ».</strong> La page porte deux fois `invitationEnAttente(membre)` :
 * la pastille et le bouton. Constater que la condition existe quelque part dans
 * le fichier ne prouverait pas qu'elle garde le bouton — c'est la garde verte
 * par accident consignée le 2026-12-02. On exige donc la condition à moins de
 * {@link FENETRE} caractères de la route, une distance que la pastille ne peut
 * pas atteindre : mesuré, elle en est à 784 quand le bouton en est à 293.
 */
const FENETRE = 450;

describe("le renvoi de l'invitation", () => {
  it('est proposé, et passe par la route de renvoi', () => {
    assert.ok(rendu(lire(EXPLOITATION)).includes('/renvoyer'),
      "la page n'appelle plus la route de renvoi d'invitation");
  });

  it("n'est proposé que sur un compte qui attend encore", () => {
    const source = rendu(lire(EXPLOITATION));
    const route = source.indexOf('/renvoyer');
    const avant = source.slice(Math.max(0, route - FENETRE), route);
    assert.ok(avant.includes('invitationEnAttente(membre)'),
      `rien ne garde la route de renvoi dans les ${FENETRE} caractères qui la `
      + 'précèdent : elle serait offerte sur des comptes déjà ouverts, où elle '
      + "déclencherait une réinitialisation de mot de passe non demandée");
  });

  /**
   * Le libellé visible reste court ; c'est le nom accessible qui porte le
   * courriel, comme pour les deux autres boutons de la ligne. Sans lui, une
   * clinique de cinq comptes en attente rend cinq boutons indiscernables.
   */
  it('nomme le compte visé dans son nom accessible', () => {
    assert.match(rendu(lire(EXPLOITATION)),
      /aria-label=\{`Renvoyer l'invitation à \$\{membre\.email\}`\}/);
  });
});
