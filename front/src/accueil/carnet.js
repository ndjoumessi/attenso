/**
 * Ce que la liste de la clinique dit du carnet de chaque animal.
 *
 * <p><strong>Pourquoi ce calcul vit ici et non dans le JSX.</strong> Même
 * raison que `vitrineDuMetier` dans le lexique : une garde qui lit le source
 * constate une façon d'écrire, pas une destination. Sorti du rendu, le résumé
 * se teste pour ce qu'il dit.
 *
 * <p><strong>Pourquoi il existe.</strong> La liste ne montrait que le nom,
 * l'espèce et le QR, pendant que le carnet PUBLIC — celui que le propriétaire
 * ouvre en scannant — rendait chaque vaccin avec sa date et son rappel. Le
 * professionnel en voyait moins que son client, et ne pouvait pas dire d'un
 * coup d'œil quel animal est à rappeler.
 */

/**
 * Les dates arrivent en ISO depuis l'API (`2027-02-01`) et sont comparées
 * comme des CHAÎNES, jamais converties en `Date`.
 *
 * <p>Ce n'est pas une paresse : `new Date('2026-12-02')` est interprété en UTC,
 * puis relu dans le fuseau du navigateur — à Paris en hiver, minuit UTC devient
 * 1 h du matin, et la veille au soir en été côté ouest. Comparer deux dates du
 * jour par ce chemin décale l'échéance d'un jour selon l'heure et le lieu. En
 * ISO, l'ordre lexicographique EST l'ordre chronologique.
 */
const MOIS = ['janvier', 'février', 'mars', 'avril', 'mai', 'juin', 'juillet',
  'août', 'septembre', 'octobre', 'novembre', 'décembre'];

/** « 2027-02-01 » → « 1 février 2027 ». */
function enClair(iso) {
  const [annee, mois, jour] = iso.split('-');
  return `${Number(jour)} ${MOIS[Number(mois) - 1]} ${annee}`;
}

/**
 * @param {{vaccins: number, prochainRappel: string|null}} animal tel que
 *        `/api/animaux` le rend.
 * @param {string} aujourdhui la date du jour en ISO.
 * @returns {{compte: string, echeance: string|null, enRetard: boolean}}
 */
export function resumeDuCarnet(animal, aujourdhui) {
  const nombre = animal.vaccins ?? 0;
  const compte = nombre === 0
    ? 'aucun vaccin noté'
    : `${nombre} vaccin${nombre > 1 ? 's' : ''}`;

  const rappel = animal.prochainRappel;
  if (!rappel) {
    // Pas « aucun rappel » : on ne sait pas s'il n'y en a pas ou s'il n'a pas
    // été saisi, et affirmer le premier serait inventer.
    return { compte, echeance: null, enRetard: false };
  }

  if (rappel < aujourdhui) {
    return {
      compte,
      echeance: `rappel dépassé depuis le ${enClair(rappel)}`,
      enRetard: true,
    };
  }
  if (rappel === aujourdhui) {
    // À faire, pas manqué.
    return { compte, echeance: "rappel aujourd'hui", enRetard: false };
  }
  return { compte, echeance: `rappel le ${enClair(rappel)}`, enRetard: false };
}
