import { FIGURE_CONTROLE_TECHNIQUE } from './composants/apercu-file.jsx';
import { PageDeMetier } from './composants/page-de-metier.jsx';
import { BULLE, COURBE, ONDE } from './vitrine.jsx';

/**
 * La vitrine du contrôle technique : les mots d'un centre, posés sur
 * `PageDeMetier`.
 *
 * <p>Troisième métier, et la décision reste celle des deux premiers : un
 * produit générique ne convainc personne. La forme attendue est commentée une
 * fois pour toutes dans `veterinaire.jsx`, qui en est la référence.
 *
 * <p>Les mots sont écrits POUR un centre et non transposés du garage. Un
 * garagiste répare ; un contrôleur constate et laisse repartir. L'attente n'y
 * est pas la même : elle est courte, obligatoire, et suivie une fois sur cinq
 * d'un second passage.
 */
export const MOTS = {
  /**
   * Le métier, tel que le serveur et la base l'écrivent — avec un TIRET.
   *
   * <p>Il voyage dans les liens du chrome — « Se connecter » et les trois
   * pages légales — pour que le retour de ces pages ramène ICI et non sur le
   * hub. Le tiret vient de `Metier.valeurBase()`, dont le javadoc dit
   * pourquoi le souligné était exclu.
   */
  metier: 'controle-technique',

  kicker: "File d'attente virtuelle pour centres de contrôle technique",

  titreSecond: 'Pas assis dans votre hall.',

  accroche: "Ils scannent un QR code en arrivant, vont prendre un café à côté, "
    + "et reçoivent un SMS quand c'est bientôt à eux. Votre comptoir garde la "
    + "main sur l'ordre de passage, et les contre-visites passent devant.",

  inscription: '/inscription?metier=controle-technique',

  appel: 'Inscrire mon centre',

  legende: "L'écran que votre comptoir aura sous les doigts.",

  /**
   * Sa propre figure, et c'est un renversement.
   *
   * <p>`FIGURE_GARAGE` avait d'abord été réutilisée au motif qu'« un véhicule
   * dans une file est la scène d'un centre ». Faux : une figure est une
   * maquette ÉTIQUETÉE, et celle du garage livrait ici « Intervention
   * médiane », « Diagnostic à rendre » et « Restitution » — trois mots
   * d'atelier — sur la page même qui promet les contre-visites.
   */
  figure: FIGURE_CONTROLE_TECHNIQUE,

  pont: { href: '/garage', qui: 'garagiste', quoi: 'les garages' },

  /**
   * Le chiffre du problème, et ce qu'il compte.
   *
   * <p>Même calcul que les deux autres vitrines — prix moyen × deux clients
   * par semaine × 4,33 semaines — avec le prix moyen RÉEL d'un contrôle :
   * 80,23 € d'après le bilan annuel VL 2025 de l'UTAC-OTC. Cela donne 694 €,
   * arrondi vers le BAS à 600 € comme l'ont été les 433 € du vétérinaire
   * devenus 400 et les 2 166 € du garage devenus 2 000. La page sous-estime
   * donc la perte au lieu de la gonfler, et le lecteur peut refaire le calcul
   * depuis l'hypothèse écrite juste à côté.
   *
   * <p>« Ailleurs » et non « sans avoir fait faire le travail » : un contrôle
   * est obligatoire, donc le client ne renonce pas — il va chez le voisin.
   */
  cout: {
    montant: '600 €',
    phrase: 'perdus chaque mois pour deux clients par semaine qui repartent '
      + 'faire leur contrôle ailleurs.',
  },

  benefices: [
    {
      titre: 'Un hall dégagé', chemin: [ONDE],
      texte: "Moins de monde assis à attendre son tour, moins de « c'est encore "
        + "long ? » pendant un contrôle. Ceux qui préfèrent rester le peuvent "
        + 'toujours.',
    },
    {
      titre: 'Un SMS, au bon moment', chemin: [BULLE],
      texte: "« C'est presque à vous, merci de revenir. » Envoyé au nom de votre "
        + 'centre, pas au nôtre. Deux messages par visite, pas davantage.',
    },
    {
      titre: 'Les contre-visites, devant', chemin: [COURBE, 'M7 15l4-5 3 3 5-7'],
      texte: 'Un véhicule qui revient après un refus passe en un geste, et les '
        + "personnes déjà prévenues en sont informées. Près d'un véhicule sur "
        + 'cinq est concerné.',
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
      'Une tablette, de gros boutons. Une contre-visite passe devant en un '
      + 'geste, et les personnes déjà prévenues en sont informées.'],
    ["L'écran appelle",
      "Un numéro en grand sur un écran de l'accueil. Et si le réseau tombe, la "
      + 'tablette continue de fonctionner.'],
  ],

  /**
   * Les noms DOIVENT suivre `Palier.nomAffiche(CONTROLE_TECHNIQUE)` :
   * `PrixAfficheTest` les relit dans ce fichier une fois construit, et
   * « Clinique » montré à un contrôleur serait exactement le défaut que ce
   * test existe pour attraper. « Multisite » et non « Réseau » : les centres
   * visés sont ceux qui n'appartiennent justement à aucun réseau.
   */
  tarifs: [
    { nom: 'Comptoir', prix: '69 €', volume: "Jusqu'à 300 visites par mois", avant: true },
    { nom: 'Centre', prix: '149 €', volume: "Jusqu'à 800 visites par mois" },
    { nom: 'Multisite', prix: '239 €', volume: "Jusqu'à 1 500 visites par mois" },
  ],

  volume: 'Au volume, pas au nombre de lignes de contrôle : un centre à deux '
    + 'lignes qui voit peu de monde ne paie pas pour ses installations. SMS '
    + 'compris dans tous les paliers.',

  promesse: "Attenso — file d'attente virtuelle pour centres de contrôle technique.",
};

export function ControleTechnique() {
  return <PageDeMetier mots={MOTS} />;
}
