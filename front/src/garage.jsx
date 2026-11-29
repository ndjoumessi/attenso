import { FIGURE_GARAGE } from './composants/apercu-file.jsx';
import { PageDeMetier } from './composants/page-de-metier.jsx';
import { BULLE, COURBE, ONDE } from './vitrine.jsx';

/**
 * La vitrine du garage : les mots d'un atelier, posés sur `PageDeMetier`.
 *
 * <p>Une page à part et non une vitrine neutre, et c'est la décision centrale
 * de ce travail : un produit générique ne convainc aucun des deux métiers. La
 * vitrine vétérinaire nomme son monde, celle-ci nomme le sien.
 *
 * <p>Les mots sont écrits POUR un atelier et non transposés de la clinique,
 * sinon la page ne nommerait personne. La forme attendue est commentée une
 * fois pour toutes dans `veterinaire.jsx`, qui en est la référence.
 */
export const MOTS = {
  kicker: "File d'attente virtuelle pour garages et centres auto",

  titreSecond: 'Pas debout devant votre comptoir.',

  accroche: 'Ils scannent un QR code en arrivant, vont faire leurs courses à '
    + "côté, et reçoivent un SMS quand c'est bientôt à eux. Votre comptoir "
    + "garde la main sur l'ordre de passage.",

  /**
   * Le métier voyage dans l'URL : sans lui, le serveur créerait un locataire
   * vétérinaire et le garagiste lirait « clinique » partout dès l'inscription.
   */
  inscription: '/inscription?metier=garage',

  appel: 'Inscrire mon garage',

  figure: FIGURE_GARAGE,

  pont: { href: '/veterinaire', qui: 'vétérinaire', quoi: 'les cliniques' },

  cout: {
    montant: '400 €',
    phrase: 'perdus chaque mois pour deux clients par semaine qui repartent '
      + 'sans avoir fait faire le travail.',
  },

  benefices: [
    {
      titre: 'Un comptoir dégagé', chemin: [ONDE],
      texte: 'Moins de monde debout devant le comptoir, moins de « c\'est encore '
        + 'long ? » au milieu d\'une prise en charge. Ceux qui préfèrent attendre '
        + 'sur place le peuvent toujours.',
    },
    {
      titre: 'Un SMS, au bon moment', chemin: [BULLE],
      texte: "« C'est presque à vous, merci de revenir. » Envoyé au nom de votre "
        + 'garage, pas au nôtre. Deux messages par visite, pas davantage.',
    },
    {
      titre: 'Les départs, comptés', chemin: [COURBE, 'M7 15l4-5 3 3 5-7'],
      texte: 'Un bouton « parti sans être vu » distinct de « absent ». À la fin du '
        + "mois, vous savez ce que l'attente vous a réellement coûté.",
    },
  ],

  etapes: [
    ['Le client arrive et scanne',
      'Un QR code imprimé sur votre comptoir. Il laisse son mobile, reçoit son '
      + 'numéro. Pas de compte, pas de mot de passe.'],
    ['Il attend où il veut',
      "Dans les commerces d'à côté, dans sa voiture, ou sur place s'il préfère. "
      + 'Une page lui montre son rang, qui se met à jour toute seule.'],
    ['Votre comptoir fait avancer la file',
      'Une tablette, de gros boutons. Un véhicule immobilisé passe devant en un '
      + 'geste, et les personnes déjà prévenues en sont informées.'],
    ["L'écran appelle",
      "Un numéro en grand sur un écran de l'accueil. Et si le réseau tombe, la "
      + 'tablette continue de fonctionner.'],
  ],

  tarifs: [
    { nom: 'Comptoir', prix: '69 €', volume: "Jusqu'à 300 visites par mois", avant: true },
    { nom: 'Atelier', prix: '149 €', volume: "Jusqu'à 800 visites par mois" },
    { nom: 'Centre', prix: '239 €', volume: "Jusqu'à 1 500 visites par mois" },
  ],

  volume: 'Au volume, pas au nombre de ponts : un garage à trois mécaniciens '
    + 'qui voit peu de monde ne paie pas pour ses baies. SMS compris dans tous '
    + 'les paliers.',

  promesse: 'Attenso — file d\'attente virtuelle pour garages et centres auto.',
};

export function Garage() {
  return <PageDeMetier mots={MOTS} />;
}
