// Ce que le tableau de l'accueil affiche.
//
// Extrait de la page pour être testable, et parce que ce module porte un
// MIROIR de règles du serveur : la liste des états ouverts et le calcul des
// rangs. Un miroir qui dérive ment à l'ASV pendant une panne, au moment précis
// où elle n'a que lui.

/**
 * Miroir de {@code Statut.OUVERTS}. Sert à recalculer les rangs quand le
 * réseau est tombé : afficher le rang figé du dernier tableau reçu mentirait
 * dès le premier geste de l'ASV. À garder aligné sur ServiceFile.
 */
export const OUVERTS = new Set(['EN_ATTENTE', 'PREVENU', 'APPELE', 'ABSENT']);

/** L'état visé par chaque action, pour l'affichage optimiste. */
export const CIBLES = {
  appeler: 'APPELE',
  present: 'EN_CONSULTATION',
  termine: 'TERMINE',
  parti: 'PARTI',
  annule: 'ANNULE',
};

export const CLASSES = {
  // Chaque état du serveur a son entrée, même quand elle est vide : la carte
  // doit se lire comme la liste complète, pour qu'un état ajouté côté serveur
  // saute aux yeux plutôt que de tomber dans un défaut implicite.
  EN_ATTENTE: '',
  EN_CONSULTATION: '',
  APPELE: 'ligne--appele',
  PREVENU: 'ligne--prevenu',
  ABSENT: 'ligne--absent',
  TERMINE: 'ligne--clos',
  PARTI: 'ligne--clos',
  ANNULE: 'ligne--clos',
};

/**
 * Le badge d'état de chaque ligne du tableau.
 *
 * <p>Une fonction et non une table : un seul libellé varie avec le métier —
 * la prise en charge — mais il varie, et le tableau d'un garagiste ne doit
 * pas annoncer « en consultation ». Les phrases arrivent en paramètre : ce
 * module n'a aucune dépendance, et c'est ce qui le rend testable seul.
 *
 * @param phrases les phrases du métier, de `lexique(metier).phrases`
 */
export const libelles = (phrases) => ({
  EN_ATTENTE: 'en attente',
  PREVENU: 'prévenu',
  APPELE: 'appelé',
  ABSENT: 'absent, revient',
  EN_CONSULTATION: phrases.fileEnCours,
  TERMINE: 'terminé',
  PARTI: 'parti sans être vu',
  ANNULE: 'annulé',
});

/**
 * Les actions proposées sont exactement les transitions permises par la
 * machine à états du serveur : un bouton qui apparaît est un bouton qui
 * marche.
 *
 * <p>« Parti » garde sa propre forme partout où il apparaît, et n'est jamais
 * le bouton principal : le confondre avec « absent » fausserait le compteur de
 * départs, qui est le seul chiffre justifiant l'abonnement.
 */
export const ACTIONS = {
  // « Annuler » n'est offert qu'en attente : après un appel, le geste juste
  // est « parti » ou « absent », pas l'effacement. Annuler un ticket déjà
  // appelé effacerait un départ du compteur, donc de l'argument de vente.
  EN_ATTENTE: [['appeler', "J'appelle", 'b-principal'], ['parti', 'Parti', 'b-parti'],
               ['annule', 'Annuler', '']],
  PREVENU: [['appeler', "J'appelle", 'b-principal'], ['parti', 'Parti', 'b-parti']],
  ABSENT: [['present', 'Présent', 'b-principal'], ['appeler', "J'appelle", ''],
           ['parti', 'Parti', 'b-parti']],
  APPELE: [['present', 'Présent', 'b-principal'], ['parti', 'Parti', 'b-parti']],
  EN_CONSULTATION: [['termine', 'Terminé', 'b-principal']],
};

export function actionsPour(statut) {
  return ACTIONS[statut] ?? [];
}

/**
 * Déplacement manuel dans l'ordre (EF-405).
 *
 * <p>Deux boutons plutôt qu'un glisser-déposer : sur une tablette posée sur un
 * comptoir, par quelqu'un qui tient un animal de l'autre main, un glissement
 * rate sa cible. Deux boutons ne ratent jamais.
 *
 * <p>Ce ne sont pas des transitions d'état : elles ne passent donc pas par
 * ACTIONS, et le miroir de la machine à états ne les concerne pas.
 */
export const DEPLACEMENTS = [
  ['monter', 'Monter', '\u2191'],
  ['descendre', 'Descendre', '\u2193'],
];

/** Un ticket clos n'a plus de place dans la file : rien à déplacer. */
export function deplacementsPour(statut) {
  return OUVERTS.has(statut) ? DEPLACEMENTS : [];
}

/**
 * Un déplacement qui ne mènerait nulle part.
 *
 * <p><strong>Pourquoi, et ce qui a été mesuré.</strong> Les deux flèches
 * n'étaient désactivées que hors réseau. « Monter » restait donc active sur le
 * ticket de rang 1 : pressée, elle ne faisait RIEN — pas de réordonnancement,
 * pas de message, pas d'erreur. Vérifié en la pressant. Une commande morte et
 * muette est pire qu'une erreur : l'ASV ne peut pas savoir si l'application est
 * cassée ou si son geste n'avait pas de sens.
 *
 * <p>Le résultat sert un {@code disabled}, pas un retrait : retirer une flèche
 * ferait une ligne à un bouton et une autre à deux, et la colonne sauterait
 * d'une ligne à l'autre sous le doigt.
 *
 * @param position le rang du ticket, {@code 0} ou moins quand il est clos.
 * @param positionMax le rang le plus haut parmi les tickets OUVERTS — seuls
 *        eux consomment un rang, c'est la règle du serveur.
 */
export function deplacementImpossible(route, position, positionMax) {
  if (position <= 0) {
    return true;
  }
  if (route === 'monter') {
    return position === 1;
  }
  if (route === 'descendre') {
    return position === positionMax;
  }
  return false;
}

/**
 * Applique les gestes pas encore acquittés au tableau reçu du serveur, puis
 * renumérote les rangs avec la règle du serveur : l'ordre est conservé, et
 * seuls les états ouverts consomment un rang.
 *
 * <p>Les compteurs sont recalculés sur le résultat, pas repris du serveur :
 * sinon « en salle » et « partis » contrediraient les lignes juste en dessous.
 *
 * @param commandes dans l'ordre où l'ASV les a faites — la dernière gagne si
 *        deux visent le même ticket.
 */
export function avecEnAttente(vue, commandes) {
  const cibles = new Map();
  for (const commande of commandes) {
    if (commande.ticketId && commande.cible) {
      cibles.set(commande.ticketId, commande.cible);
    }
  }

  const lignes = vue.lignes.map((ligne) => cibles.has(ligne.id)
    ? { ...ligne, statut: cibles.get(ligne.id), enAttenteEnvoi: true }
    : { ...ligne, enAttenteEnvoi: false });

  let rang = 0;
  for (const ligne of lignes) {
    ligne.position = OUVERTS.has(ligne.statut) ? ++rang : 0;
  }

  return {
    ...vue,
    lignes,
    enFile: lignes.filter((l) => OUVERTS.has(l.statut)).length,
    departs: lignes.filter((l) => l.statut === 'PARTI').length,
  };
}

/** Signature de l'affichage : sert à ne redessiner que si quelque chose a bougé. */
export function signature(lignes) {
  return JSON.stringify(lignes.map((l) =>
    [l.id, l.statut, l.position, l.enAttenteEnvoi, l.joignable, l.priorite]));
}

/**
 * Faut-il oublier le journal local en ouvrant une session ?
 *
 * <p>Oui dès que la clinique change. Le journal porte DEUX choses : le dernier
 * tableau connu, qui s'affiche avant le premier appel réseau, et les gestes
 * pas encore partis. Les garder d'une clinique à l'autre montrerait la file de
 * l'une à l'autre — sur la même tablette, ce qui est exactement le cas d'un
 * poste partagé ou revendu — et tenterait de rejouer les gestes de la première
 * avec le jeton de la seconde.
 *
 * <p>Ici plutôt que dans la page : c'est une règle, elle se teste.
 *
 * @param slugEnCache ce que la tablette avait retenu, ou null au premier usage
 * @param slugRecu    la clinique que le serveur vient d'authentifier
 */
export function doitOublierLeJournal(slugEnCache, slugRecu) {
  return slugEnCache !== slugRecu;
}
