import { FIGURE_VETERINAIRE } from './composants/apercu-file.jsx';
import { PageDeMetier } from './composants/page-de-metier.jsx';
import { BULLE, COURBE, ONDE } from './vitrine.jsx';

/**
 * La vitrine vétérinaire : les mots d'une clinique, posés sur `PageDeMetier`.
 *
 * <p>Elle vivait à la racine du site. Elle a déménagé le jour où `/` est
 * devenue la page du produit et de sa modularité : une page d'accueil qui
 * dit « ce logiciel parle le métier de son client » ne peut pas être, en
 * même temps, la page d'un seul métier.
 *
 * <p>Son texte n'a pas bougé d'un mot, ni en déménageant, ni en devenant des
 * données. Ce qui l'a amenée ici n'est pas un défaut de plume.
 *
 * <p><strong>Ce fichier est la référence de la forme attendue par
 * `PageDeMetier`</strong> — `garage.jsx` porte les mêmes clés sans les
 * recommenter. Chaque champ ci-dessous nomme un monde ; tout le reste, mise
 * en page et raisons, vit dans le composant partagé.
 */
export const MOTS = {
  /**
   * Le métier, tel que le serveur et la base l'écrivent.
   *
   * <p>Il voyage dans les liens du chrome — « Se connecter » et les
   * trois pages légales — pour que le retour de ces pages ramène ICI et
   * non sur le hub. Elles sont les mêmes pour les deux métiers : rien
   * dans la page ne peut dire d'où l'on vient, donc le lien le porte.
   */
  metier: 'veterinaire',

  /** Le surtitre, au-dessus du titre : à qui la page s'adresse, en six mots. */
  kicker: "File d'attente virtuelle pour cliniques vétérinaires",

  /**
   * La seconde ligne du titre : où les clients n'attendent PLUS. La première
   * est commune aux métiers et vit dans `PageDeMetier`.
   */
  titreSecond: 'Pas entassés dans votre salle.',

  /** Le mécanisme en trois phrases, avec les lieux de CE métier. */
  accroche: 'Ils scannent un QR code en arrivant, vont attendre dans leur '
    + "voiture, et reçoivent un SMS quand c'est bientôt à eux. Votre accueil "
    + "garde la main sur l'ordre de passage.",

  /**
   * Où mène l'inscription, AVEC le métier.
   *
   * <p>Elle était nue : le vétérinaire est le métier par défaut côté serveur,
   * et `?metier=veterinaire` avait l'air d'être du bruit dans une URL que des
   * prospects voient. C'était faux, et une garde l'a montré — le paramètre ne
   * sert pas qu'au serveur, il sert au RETOUR. Sans lui, un vétérinaire qui
   * s'inscrit puis clique « ← Attenso » atterrit sur le hub, exactement le
   * défaut qu'on corrigeait chez le garagiste. De la propreté d'URL échangée
   * contre un défaut visible.
   */
  inscription: '/inscription?metier=veterinaire',

  /** L'appel à l'action, répété dans le héros et dans la souscription. */
  appel: 'Inscrire ma clinique',

  /** La capture de la file, telle que l'accueil de CE métier la verra. */
  /**
   * Ce que la figure annonce, avec le mot que CETTE page emploie pour le
   * poste qui fait avancer la file. `ApercuFile` a une légende par défaut,
   * et le composant partagé l'appelait sans en passer : les deux métiers
   * héritaient donc d'« accueil », sur une page garage qui dit « comptoir »
   * partout ailleurs.
   */
  legende: "L'écran que votre accueil aura sous les doigts.",

  figure: FIGURE_VETERINAIRE,

  /**
   * Le panneau vers l'autre vitrine. Il nomme l'autre métier, et c'est son
   * objet : sans lui, un garagiste arrivé ici n'aurait aucun retour. Il mène
   * toujours à un MÉTIER, jamais au hub, qui déposerait sur du générique.
   */
  pont: { href: '/garage', qui: 'garagiste', quoi: 'les garages' },

  /** Le chiffre du problème, et ce qu'il compte. */
  cout: {
    montant: '400\u00a0€',
    phrase: 'perdus chaque mois pour deux clients par semaine qui repartent '
      + 'sans être vus.',
  },

  /** Les trois bénéfices. Les tracés d'icônes sont partagés, les mots non. */
  benefices: [
    {
      titre: 'Une salle calme', chemin: [ONDE],
      texte: 'Moins de monde assis, moins de chiens qui se croisent, moins de '
        + 'tension au comptoir. Ceux qui préfèrent rester le peuvent toujours.',
    },
    {
      titre: 'Un SMS, au bon moment', chemin: [BULLE],
      texte: "« C'est presque à vous, merci de revenir. » Envoyé au nom de votre "
        + 'clinique, pas au nôtre. Deux messages par visite, pas davantage.',
    },
    {
      titre: 'Les départs, comptés', chemin: [COURBE, 'M7 15l4-5 3 3 5-7'],
      texte: 'Un bouton « parti sans être vu » distinct de « absent ». À la fin du '
        + "mois, vous savez ce que l'attente vous a réellement coûté.",
    },
  ],

  /** La journée, en quatre étapes : [titre, texte]. */
  etapes: [
    ['Le client arrive et scanne',
      'Un QR code imprimé sur votre comptoir. Il laisse son mobile, reçoit son '
      + 'numéro. Pas de compte, pas de mot de passe.'],
    ['Il attend où il veut',
      "Dans sa voiture, dehors, ou dans la salle s'il préfère. Une page lui "
      + 'montre son rang, qui se met à jour toute seule.'],
    ['Votre accueil fait avancer la file',
      'Une tablette, de gros boutons. Une urgence passe devant en un geste, et '
      + 'les personnes déjà prévenues en sont informées.'],
    ["L'écran et la voix appellent",
      'Un numéro en grand sur un écran de la salle. Et si le réseau tombe, la '
      + 'tablette continue de fonctionner.'],
  ],

  /**
   * Les trois paliers. Prix et volumes sont les mêmes partout ; seul le nom
   * du palier du milieu change de métier. `PrixAfficheTest` tient les pages
   * alignées sur la constante Java, qui elle garde son nom persisté.
   */
  tarifs: [
    { nom: 'Comptoir', prix: '69 €', volume: "Jusqu'à 300 visites par mois", avant: true },
    { nom: 'Clinique', prix: '149 €', volume: "Jusqu'à 800 visites par mois" },
    { nom: 'Centre', prix: '239 €', volume: "Jusqu'à 1\u00a0500 visites par mois" },
  ],

  /** Ce que le volume ne mesure PAS, dit avec les métiers de la clinique. */
  volume: 'Au volume, pas au nombre de vétérinaires : une clinique à trois '
    + 'praticiens qui voit peu de monde ne paie pas pour ses confrères. '
    + 'SMS compris dans tous les paliers.',

  /**
   * La phrase du pied qui dit à qui s'adresse le produit : c'est le seul
   * endroit du pied qui nomme un monde.
   */
  promesse: 'Attenso — file d\'attente virtuelle pour cabinets à flux libre.',
};

export function Veterinaire() {
  return <PageDeMetier mots={MOTS} />;
}
