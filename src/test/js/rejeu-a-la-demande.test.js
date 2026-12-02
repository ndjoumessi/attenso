import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { sansCommentaires } from './aide/source.js';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

/**
 * Le source SANS ses lignes d'import.
 *
 * <p>Sans ce retrait, `/Demonstration/` serait satisfait par
 * `import { Demonstration } from …` et resterait vert alors que la carte a
 * disparu du rendu. Ce piège a déjà été payé quatre fois sur ce dépôt le
 * 2026-11-26 ; la parade est de juger le code une fois les imports retirés, et
 * de chercher la BALISE et non le nom nu.
 */
const sansImports = (source) => sansCommentaires(source)
  .replace(/^import[\s\S]*?;$/gm, '');

const ACCUEIL = 'front/src/accueil.jsx';

const CARTE = 'front/src/accueil/vues/Demonstration.jsx';

/** Ce que le serveur rend et dont le bouton dépend, en un seul endroit. */
const DRAPEAU = 'demonstration';

describe('le bouton de rejeu ne s\'affiche que sur une démonstration', () => {
  it('la carte est rendue SOUS la condition, pas à côté', () => {
    const source = sansImports(lire(ACCUEIL));
    const garde = source.indexOf(`{${DRAPEAU} && (`);
    assert.notEqual(garde, -1,
      'aucune garde « {demonstration && ( » : la carte serait offerte à toute clinique');
    // Fenêtre bornée : « les deux chaînes sont présentes » ne prouverait pas
    // qu'elles sont liées. 300 caractères couvrent la condition et son JSX,
    // et rien d'assez loin pour qu'une autre occurrence y tombe.
    const dansLaGarde = source.slice(garde, garde + 300);
    assert.match(dansLaGarde, /<Demonstration[\s/>]/,
      'la balise <Demonstration /> n\'est pas dans la fenêtre de sa garde');
  });

  it('la carte n\'est rendue NULLE PART ailleurs', () => {
    const source = sansImports(lire(ACCUEIL));
    const balises = source.match(/<Demonstration[\s/>]/g) ?? [];
    // Une seconde balise, hors condition, suffirait à montrer le bouton à une
    // vraie clinique — et la première garde resterait verte.
    assert.equal(balises.length, 1, `${balises.length} balise(s) <Demonstration>`);
  });

  it('le drapeau vient du serveur, et vaut faux par défaut', () => {
    const source = sansImports(lire(ACCUEIL));
    // Faux par défaut : une réponse de `/api/compte` en échec doit CACHER le
    // bouton, pas l'offrir. La garde lit la valeur initiale de CET état, et
    // non « il existe un useState(false) quelque part », qui serait satisfait
    // par n'importe lequel des autres états du tableau.
    const declaration = source.match(
      new RegExp(`const \\[${DRAPEAU}, set\\w+\\] = useState\\((\\w+)\\)`));
    assert.notEqual(declaration, null, `aucune déclaration d'état « ${DRAPEAU} »`);
    assert.equal(declaration[1], 'false', 'le drapeau ne part pas de faux');
    // Et il est POSÉ depuis la réponse du serveur, pas déduit du slug rangé
    // dans le navigateur : la liste des slugs réservés vit côté serveur.
    assert.match(source, new RegExp(`setDemonstration\\(c\\.${DRAPEAU}`),
      'le drapeau n\'est pas lu dans la réponse de /api/compte');
  });
});

describe('la carte de rejeu', () => {
  it('demande confirmation AVANT d\'appeler le serveur', () => {
    const source = sansImports(lire(CARTE));
    const armement = source.indexOf('if (!arme)');
    const appelServeur = source.indexOf('appel(');
    assert.notEqual(armement, -1, 'aucun armement : un clic de travers viderait la file');
    assert.notEqual(appelServeur, -1, 'la carte n\'appelle pas le serveur');
    // L'ordre est la propriété : un armement placé après l'appel ne
    // protégerait rien.
    assert.ok(armement < appelServeur,
      'la confirmation est demandée APRÈS l\'appel : le premier clic vide déjà');
    const avantLAppel = source.slice(armement, appelServeur);
    assert.match(avantLAppel, /setArme\(true\)/, 'le premier clic n\'arme rien');
    assert.match(avantLAppel, /\breturn\b/,
      'rien n\'arrête le premier clic : il enchaîne sur l\'appel');
  });

  it('poste sur la route du rejeu, avec le jeton', () => {
    const source = sansImports(lire(CARTE));
    const route = source.indexOf("'/api/demonstration/rejouer'");
    assert.notEqual(route, -1, 'la route du rejeu n\'est pas celle du serveur');
    // Bornée à l'appel lui-même : `method` et `entete` existent ailleurs dans
    // le dépôt, et une garde non bornée les trouverait n'importe où.
    const dansLAppel = source.slice(route, route + 160);
    assert.match(dansLAppel, /method: 'POST'/, 'le rejeu n\'est pas un POST');
    assert.match(dansLAppel, /entete\(jeton\)/, 'l\'appel ne porte pas le jeton');
  });

  it('recharge la page une fois le rejeu passé', () => {
    const source = sansImports(lire(CARTE));
    // Le rejeu écrit en base sans passer par les transitions du produit :
    // aucun événement ne part vers le flux, et le cache hors réseau porte
    // encore l'ancienne file. Sans rechargement, la tablette montrerait le
    // tableau d'avant — le bouton paraîtrait sans effet.
    const appelServeur = source.indexOf('appel(');
    const suite = source.slice(appelServeur, appelServeur + 220);
    assert.match(suite, /location\.reload\(\)/,
      'rien ne recharge : le tableau garderait l\'ancienne file');
  });
});
