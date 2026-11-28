// Ce que la page du client affiche, selon l'état de son ticket.
//
// Extrait de la page pour être testable : c'est ici qu'un défaut s'est
// logé — la carte annonçait « 2 personnes avant vous » à quelqu'un qu'on
// venait d'appeler.

import { minutes } from './formats.js';

/**
 * « la clinique », « le garage » — l'accord sans importer le lexique.
 *
 * <p>Deux lignes recopiées plutôt qu'un import : ce module n'a aucune
 * dépendance, et c'est une propriété qu'une garde surveille. Le genre vient
 * du mot lui-même, donc rien ne peut diverger.
 */
const lArticle = (m) => (/^[aàâäeéèêëiîïoôöuùûü]/i.test(m.nom)
  ? `l'${m.nom}` : `${m.genre === 'f' ? 'la' : 'le'} ${m.nom}`);

/** « à la clinique », « au garage ». */
const aLEtablissement = (mots) => {
  const m = mots.etablissement;
  if (/^[aàâäeéèêëiîïoôöuùûü]/i.test(m.nom)) return `à l'${m.nom}`;
  return m.genre === 'f' ? `à la ${m.nom}` : `au ${m.nom}`;
};

const majuscule = (texte) => texte.charAt(0).toUpperCase() + texte.slice(1);

/**
 * Les consignes, en FONCTION des mots du métier.
 *
 * <p>Une table constante ne pouvait plus suffire : ce qu'on dit au client
 * nomme l'établissement et la prise en charge. Les mots arrivent en
 * paramètre et non par un import — ce module est sans dépendances, et c'est
 * ce qui le rend lisible par `node --test` sans construire le front.
 *
 * @param mots les mots du métier, de `lexique(metier).mots`
 * @param phrases les phrases du métier, de `lexique(metier).phrases`
 */
export const consignes = (mots, phrases) => ({
  PREVENU: `C'est presque à vous — revenez ${aLEtablissement(mots)} maintenant.`,
  APPELE: "On vous appelle. Présentez-vous à l'accueil.",
  // Deux formulations, parce que les deux cas existent vraiment.
  // `ServiceFile.reinsererApresLeSuivant` filtre sur la BANDE DE PRIORITÉ :
  // seul dans la sienne, le ticket n'est pas déplacé et reste en tête. La
  // file a raison — une urgence ne cède pas son tour — mais promettre alors
  // « juste après le suivant » annonce un suivant qui n'existe pas.
  ABSENT: 'Vous avez été appelé. Signalez-vous à l\'accueil : vous repassez '
    + 'juste après le suivant.',
  ABSENT_EN_TETE: 'Vous avez été appelé. Signalez-vous à l\'accueil : '
    + 'personne ne passe avant vous.',
  EN_CONSULTATION: phrases.suiviEnCours,
  TERMINE: `${majuscule(mots.priseEnCharge.nom)} terminée. Bonne journée.`,
  PARTI: `Ce passage a été clos par ${lArticle(mots.etablissement)}.`,
  ANNULE: 'Ce ticket a été annulé.',
});

/**
 * La grande carte : son étiquette, son chiffre, sa ligne du dessous.
 *
 * <p>Une file d'attente et un appel ne se racontent pas avec les mêmes mots.
 * Un ticket appelé garde sa position dans l'ordre d'arrivée — la position se
 * calcule sur l'ordre, pas sur qui est appelé — mais l'afficher alors serait
 * faux et coûteux : sur un téléphone, c'est le grand chiffre qu'on lit en
 * premier, et le client resterait assis dans sa voiture.
 *
 * <p>Dès qu'il est appelé, la carte montre SON numéro, celui que l'écran de la
 * salle affiche et que l'ASV annonce, et plus aucune estimation.
 */
export function carte(etat) {
  switch (etat.statut) {
    case 'APPELE':
      return { etiquette: "C'est à vous", valeur: etat.numero, dessous: '', appel: true };
    case 'EN_CONSULTATION':
      return { etiquette: 'Votre numéro', valeur: etat.numero, dessous: '', appel: true };
    case 'TERMINE':
    case 'PARTI':
    case 'ANNULE':
      return { etiquette: 'Votre numéro', valeur: etat.numero, dessous: '', appel: false };
    case 'ABSENT':
      // La position garde son sens — elle dit où il reprend sa place — mais
      // JAMAIS la mise en forme de l'appel : un absent doit d'abord se
      // signaler à l'accueil, et lui montrer le vert de « c'est à vous »
      // l'invite à rester assis, ce qui est exactement ce qu'il ne faut pas.
      return {
        etiquette: 'Personnes avant vous',
        valeur: Math.max(0, etat.position - 1),
        dessous: minutes(etat.attenteMinMinutes, etat.attenteMaxMinutes),
        appel: false,
      };
    default:
      // EN_ATTENTE, PREVENU, ABSENT : la position a un sens, et pour un absent
      // elle en a même beaucoup — elle dit où il reprend sa place.
      return {
        etiquette: 'Personnes avant vous',
        valeur: Math.max(0, etat.position - 1),
        dessous: minutes(etat.attenteMinMinutes, etat.attenteMaxMinutes),
        appel: etat.position <= 1,
      };
  }
}

/** Le rappel du numéro n'a de sens que si la carte ne le montre pas déjà. */
export function rappelDuNumero(etat) {
  return carte(etat).etiquette === 'Personnes avant vous'
    ? `Votre numéro : ${etat.numero}` : '';
}

/**
 * La consigne prend l'ÉTAT et non le seul statut : pour un absent, ce qu'il
 * faut dire dépend de sa place. Les autres statuts l'ignorent.
 */
export function consigne(etat, mots, phrases) {
  const table = consignes(mots, phrases);
  if (etat?.statut === 'ABSENT' && etat.position <= 1) {
    return table.ABSENT_EN_TETE;
  }
  return table[etat?.statut] ?? '';
}

// Les deux gestes que la page client propose n'ont pas le même horizon, et
// aucun des deux ne vaut pour tous les statuts. Ils s'affichaient pourtant
// sous « Consultation terminée. Bonne journée. » — et l'appui n'était pas
// sans effet : `Ticket.signalerProche` n'exige aucun statut, donc un ticket
// clos recevait un « j'arrive » que l'accueil voyait sur son tableau.
//
// Deux prédicats et non un seul, parce qu'ils divergent réellement sur
// APPELE : y signaler son arrivée est précisément ce qui évite d'être marqué
// absent, tandis qu'y proposer une notification contredirait le titre de la
// page, qui dit déjà « C'est à vous ».
const ENCORE_UN_APPEL_A_VENIR = ['EN_ATTENTE', 'PREVENU', 'ABSENT'];

/** Tant que l'accueil peut encore tenir compte de « j'arrive ». */
export function peutSignalerSonArrivee(statut) {
  return ENCORE_UN_APPEL_A_VENIR.includes(statut) || statut === 'APPELE';
}

/** Une notification annonce l'appel à venir ; après l'appel, elle n'annonce rien. */
export function peutDemanderUneNotification(statut) {
  return ENCORE_UN_APPEL_A_VENIR.includes(statut);
}

/**
 * Ce lien mène-t-il encore quelque part ?
 *
 * Non quand il n'a jamais rien rendu : la carte restait alors sur « Personnes
 * avant vous — / chargement… », un chargement qui ne finissait jamais,
 * pendant que l'erreur disait juste en dessous que le lien était mort.
 *
 * Oui dès qu'un état est connu, erreur ou pas : le message d'erreur réseau
 * promet « dernier état affiché », et cacher la carte en ferait un mensonge.
 *
 * Le nom porte la PROPRIÉTÉ et non le rendu, parce que deux rendus en
 * dépendent : la grande carte, et la promesse de queue — « le lien reste
 * valable aujourd'hui » — qui contredisait l'erreur affichée au-dessus.
 */
export function lienVivant(etat, erreur) {
  return Boolean(etat) || !erreur;
}
