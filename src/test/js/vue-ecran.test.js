import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { RIEN, appel, attente, legende, prochains } from
  '../../main/resources/static/app/vue-ecran.js';
import { lexique } from '../../../front/src/composants/lexique.js';

const PHRASES_VET = lexique('veterinaire').phrases;
const PHRASES_GARAGE = lexique('garage').phrases;

describe("l'écran de la salle d'attente", () => {
  it('annonce le numéro appelé', () => {
    const vue = { appeles: [7], prochains: [5, 4] };
    assert.equal(appel(vue), '7');
    assert.equal(legende(vue, PHRASES_VET), 'est appelé');
    assert.equal(prochains(vue), 'ensuite : 5 · 4');
  });

  it('accorde au pluriel quand deux salles appellent en même temps', () => {
    const vue = { appeles: [7, 3], prochains: [] };
    assert.equal(appel(vue), '7 · 3');
    assert.equal(legende(vue, PHRASES_VET), 'sont appelés');
  });

  it("dit « consultation en cours » plutôt que « personne en salle » quand "
    + 'des gens attendent', () => {
    // Un écran qui annonce le vide alors que la salle est pleine dit aux gens
    // que l'outil ne les voit pas.
    const vue = { appeles: [], prochains: [5, 4] };
    assert.equal(appel(vue), RIEN);
    assert.equal(legende(vue, PHRASES_VET), 'consultation en cours');
  });

  it('assume la salle vide quand elle est vraiment vide', () => {
    const vue = { appeles: [], prochains: [] };
    assert.equal(appel(vue), RIEN);
    assert.equal(legende(vue, PHRASES_VET), 'personne en salle');
    assert.equal(prochains(vue), '');
  });
});

describe("l'attente estimée au mur", () => {
  it('est donnée par personne, pour que chacun compte depuis son numéro', () => {
    // Un total serait faux pour tout le monde sauf le dernier de la file.
    const vue = { appeles: [7], prochains: [5, 4], attenteMedianeMinutes: 15 };
    assert.equal(attente(vue), 'environ 15 min par personne');
  });

  it("n'affiche rien quand la salle est vide", () => {
    const vue = { appeles: [], prochains: [], attenteMedianeMinutes: 15 };
    assert.equal(attente(vue), '');
  });

  it("n'affiche rien tant que la journée n'a pas fourni de médiane", () => {
    // « environ 0 min » promettrait un tour immédiat à toute la salle.
    const vue = { appeles: [7], prochains: [5], attenteMedianeMinutes: 0 };
    assert.equal(attente(vue), '');
  });

  /**
   * La légende nomme la prise en charge, et chez un garagiste ce n'est pas
   * une consultation. Le mur n'a ni jeton ni session : la phrase ne peut
   * venir que de la vue, et c'est pourquoi `legende` la prend en paramètre.
   */
  it('annonce une intervention chez un garagiste', () => {
    const vue = { appeles: [], prochains: [3, 2] };
    assert.equal(legende(vue, PHRASES_VET), 'consultation en cours');
    assert.equal(legende(vue, PHRASES_GARAGE), 'intervention en cours');
  });
});
