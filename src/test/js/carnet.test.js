import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { resumeDuCarnet } from '../../../front/src/accueil/carnet.js';

const LE_2_DECEMBRE = '2026-12-02';

/**
 * Ce que la liste de la clinique dit du carnet de chaque animal.
 *
 * <p><strong>Pourquoi une fonction, et pas du JSX inspecté.</strong> La règle
 * du dépôt vaut ici comme pour `vitrineDuMetier` : une garde qui lit le source
 * constate une façon d'écrire, pas une destination. Le résumé est donc calculé
 * à part, et le test l'appelle.
 *
 * <p><strong>Pourquoi ce résumé existe.</strong> La liste ne montrait que le
 * nom, l'espèce et le QR, pendant que le carnet public — celui que le
 * propriétaire ouvre en scannant — rendait chaque vaccin avec sa date et son
 * rappel. Le professionnel en voyait moins que son client.
 */
describe('le résumé du carnet', () => {
  it('compte les vaccins et nomme la prochaine échéance', () => {
    const r = resumeDuCarnet({ vaccins: 3, prochainRappel: '2027-02-01' }, LE_2_DECEMBRE);
    assert.equal(r.compte, '3 vaccins');
    assert.equal(r.echeance, 'rappel le 1 février 2027');
    assert.equal(r.enRetard, false);
  });

  it('accorde le singulier', () => {
    assert.equal(resumeDuCarnet({ vaccins: 1, prochainRappel: null }, LE_2_DECEMBRE).compte,
      '1 vaccin');
  });

  /**
   * Le cas qui demande un geste, et le seul que la liste doit faire ressortir.
   * Le masquer reviendrait à cacher la seule ligne sur laquelle agir.
   */
  it('signale un rappel dépassé, sans le cacher', () => {
    const r = resumeDuCarnet({ vaccins: 2, prochainRappel: '2026-11-20' }, LE_2_DECEMBRE);
    assert.equal(r.enRetard, true);
    assert.equal(r.echeance, 'rappel dépassé depuis le 20 novembre 2026');
  });

  /** Le jour même n'est pas en retard : le rappel est à faire, pas manqué. */
  it("ne déclare pas en retard un rappel dû aujourd'hui", () => {
    const r = resumeDuCarnet({ vaccins: 1, prochainRappel: LE_2_DECEMBRE }, LE_2_DECEMBRE);
    assert.equal(r.enRetard, false);
    assert.equal(r.echeance, "rappel aujourd'hui");
  });

  it('se tait quand il n’y a rien à dire', () => {
    const r = resumeDuCarnet({ vaccins: 0, prochainRappel: null }, LE_2_DECEMBRE);
    assert.equal(r.compte, 'aucun vaccin noté');
    assert.equal(r.echeance, null);
    assert.equal(r.enRetard, false);
  });

  /**
   * Des vaccins sans aucune date de rappel : le carnet existe, l'échéance non.
   * Annoncer « aucun rappel » serait faux — on ne sait pas s'il n'y en a pas
   * ou s'il n'a pas été saisi.
   */
  it("ne invente pas d'échéance quand aucun vaccin n'en porte", () => {
    const r = resumeDuCarnet({ vaccins: 2, prochainRappel: null }, LE_2_DECEMBRE);
    assert.equal(r.compte, '2 vaccins');
    assert.equal(r.echeance, null);
  });
});
