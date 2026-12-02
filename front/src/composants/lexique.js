/**
 * Les mots que le métier du locataire décide.
 *
 * <p>Ils vivent dans le SOURCE et non en base, et c'est une décision, pas une
 * commodité : les gardes de ce projet lisent le source pour vérifier ce qui
 * est écrit à l'écran. Des libellés en base les rendraient aveugles sur tout
 * ce qu'un client lit.
 *
 * <p>Ce qui ne varie PAS ne passe pas par ici : ticket, file, rendez-vous,
 * comptoir, salle d'attente. Un garagiste comprend ces mots-là.
 */

/**
 * Le genre, parce que le français en a besoin.
 *
 * <p>« clinique » est féminin, « garage » est masculin : sans le genre, aucun
 * écran ne peut écrire « la clinique » et « le garage » depuis la même ligne.
 * C'est la seule raison pour laquelle un mot n'est pas une simple chaîne.
 */
const mot = (nom, genre) => ({ nom, genre });

const MOTS = {
  veterinaire: {
    etablissement: mot('clinique', 'f'),
    professionnel: mot('vétérinaire', 'm'),
    objet: mot('animal', 'm'),
    objets: mot('animaux', 'm'),
    identite: mot('espèce', 'f'),
    priseEnCharge: mot('consultation', 'f'),
  },
  garage: {
    etablissement: mot('garage', 'm'),
    professionnel: mot('garagiste', 'm'),
    objet: mot('véhicule', 'm'),
    objets: mot('véhicules', 'm'),
    identite: mot('modèle', 'm'),
    priseEnCharge: mot('intervention', 'f'),
  },
  // La CLÉ porte un tiret parce que `Metier.valeurBase()` le rend : c'est elle
  // que `METIERS` expose, et donc la route de la vitrine. Voir le javadoc de
  // `valeurBase()`, qui dit pourquoi le souligné était exclu.
  'controle-technique': {
    etablissement: mot('centre', 'm'),
    professionnel: mot('contrôleur', 'm'),
    objet: mot('véhicule', 'm'),
    objets: mot('véhicules', 'm'),
    identite: mot('modèle', 'm'),
    priseEnCharge: mot('contrôle', 'm'),
  },
};

/**
 * La prise en charge, en phrases ET en mot.
 *
 * <p>Le MOT — `mots.priseEnCharge` — sert les libellés où il tient seul :
 * « Consultation médiane » devient « Intervention médiane ». Les PHRASES
 * servent les trois endroits où la grammaire diverge vraiment.
 *
 * <p>« Vous êtes en consultation » ne se transpose pas en « Vous êtes en
 * intervention » : chez un garagiste, c'est le véhicule qui est pris en
 * charge, pas le client. La grammaire diverge d'une surface à l'autre, donc
 * le lexique porte la phrase entière pour ces trois sites.
 *
 * <p>La valeur `EN_CONSULTATION` ne bouge pas : c'est un identifiant —
 * contrainte en base, clé d'objet, valeur d'API — pas un mot qu'on lit.
 *
 * <p>`medianePriseEnCharge` porte le libellé ENTIER, adjectif compris, et
 * c'est le quatrième site où la grammaire diverge. `Exploitation.jsx` le
 * recollait à la main — `` `${prise} médiane` `` — ce qui marchait par
 * accident : les deux premiers métiers ont une prise en charge féminine. Le
 * contrôle technique est le premier masculin, et le tableau de bord d'un
 * centre affichait « Contrôle médiane ». Un test dérive désormais l'accord du
 * genre, pour que le quatrième métier soit gardé sans qu'on y pense.
 */
const PHRASES = {
  veterinaire: {
    suiviEnCours: 'Vous êtes en consultation.',
    ecranEnCours: 'consultation en cours',
    fileEnCours: 'en consultation',
    compteurPresents: 'En salle',
    medianePriseEnCharge: 'Consultation médiane',
  },
  garage: {
    suiviEnCours: 'Votre véhicule est en intervention.',
    ecranEnCours: 'intervention en cours',
    fileEnCours: 'en intervention',
    // « En salle » chez un garagiste ne veut rien dire : ses clients
    // attendent au comptoir ou dehors, pas dans une salle. Trouvé en ouvrant
    // le tableau d'un garage pour de vrai — aucune garde ne lisait ce
    // libellé, et notre propre vitrine garage promettait déjà « Au comptoir »
    // dans sa figure.
    compteurPresents: 'Au comptoir',
    medianePriseEnCharge: 'Intervention médiane',
  },
  'controle-technique': {
    suiviEnCours: 'Votre véhicule est en contrôle.',
    ecranEnCours: 'contrôle en cours',
    fileEnCours: 'en contrôle',
    // « Au comptoir » comme chez le garagiste, et pour la même raison : les
    // clients d'un centre attendent au comptoir ou sur le parc, pas dans une
    // salle. « En salle » ne voudrait rien dire.
    compteurPresents: 'Au comptoir',
    medianePriseEnCharge: 'Contrôle médian',
  },
};

/**
 * Ce qu'une page pré-rendue écrit à son PREMIER rendu, avant toute donnée.
 *
 * <p>Ce n'est pas un troisième métier : c'est la réponse à une autre question.
 * Le comptoir, l'inscription, la réservation et les rendez-vous sont écrits
 * dans le HTML à la construction, et leur premier rendu ne doit lire aucune
 * donnée — sinon l'hydratation diverge. Ils partent donc d'un mot qui ne
 * nomme personne, et posent le lexique quand la réponse arrive, au même
 * endroit où ils posent déjà le nom de l'établissement.
 *
 * <p>Minimal à dessein : un seul mot, le seul qu'une page écrive avant sa
 * première réponse. Une clé sans consommateur est une invitation à diverger.
 */
export const MOTS_NEUTRES = {
  etablissement: mot('établissement', 'm'),
};

/**
 * Les métiers que le serveur peut rendre. Miroir de l'énuméré `Metier`, et
 * `lexique.test.js` le vérifie contre `Metier.java`.
 *
 * <p>Exporté parce qu'il sert aussi de LISTE BLANCHE : l'inscription bâtit
 * un lien de retour à partir du métier lu dans l'URL, et une valeur non
 * vérifiée y ferait une redirection ouverte.
 */
export const METIERS = Object.keys(MOTS);

/**
 * Un lien interne qui emporte le métier, quand il est connu.
 *
 * <p>Les pages publiques de destination — la connexion et les trois pages
 * légales — sont les MÊMES pour les deux métiers : rien dans la page ne peut
 * dire d'où l'on vient. Sans ce paramètre, un garagiste qui va sur `/garage`,
 * clique « Se connecter » puis « ← Attenso » atterrit sur le hub : il a perdu
 * son monde en deux clics, sur le chemin le plus emprunté d'une page de vente.
 *
 * <p>Même LISTE BLANCHE que `vitrineDuMetier`, et pour la même raison : la
 * valeur vient d'une URL, et la recopier sans la vérifier la ferait voyager
 * de lien en lien. Un métier inconnu laisse le lien intact plutôt que de
 * propager une valeur douteuse.
 */
export function avecMetier(href, metier) {
  return METIERS.includes(metier) ? `${href}?metier=${metier}` : href;
}

/**
 * La vitrine où renvoyer quelqu'un venu avec ce métier, le hub par défaut.
 *
 * <p>Elle existe pour que la propriété soit TESTABLE. Le contrôle vivait en
 * ligne dans `inscription.jsx` — `if (METIERS.includes(metier))` — et la
 * garde correspondante ne constatait que la présence de ce jeton dans le
 * fichier, sans rien le relier au `href`. Mutation mesurée : une ligne
 * ajoutée au-dessus (`if (metier) setRetourVitrine(...)`) rouvrait la
 * redirection ouverte en laissant la suite verte à 435/435.
 *
 * <p>Ici, le test peut l'appeler : il vérifie la DESTINATION résolue, pas
 * une façon d'écrire. Une seule barre suffisait à sortir du site —
 * `new URL('//ailleurs.example', 'https://attenso.fr/inscription')` rend
 * `https://ailleurs.example/` — et `metierDeLaVitrine()` rend la valeur
 * brute de `URLSearchParams`.
 */
export function vitrineDuMetier(metier) {
  return METIERS.includes(metier) ? `/${metier}` : '/';
}

/**
 * Les mots et les phrases d'un métier.
 *
 * <p>Le repli sur le vétérinaire pour un métier inconnu ou absent est
 * délibéré : une page qui a ses données mais un métier illisible doit parler,
 * pas afficher du vide. Le vétérinaire est le métier installé, et c'est celui
 * qu'un locataire sans métier lisible a. Pour l'autre cas — « les données ne
 * sont pas encore arrivées » — c'est {@link MOTS_NEUTRES} qu'il faut.
 *
 * @param {string|undefined} metier la valeur de base rendue par le serveur
 * @returns {{mots: object, phrases: object}}
 */
export function lexique(metier) {
  const choisi = METIERS.includes(metier) ? metier : 'veterinaire';
  return { mots: MOTS[choisi], phrases: PHRASES[choisi] };
}

/**
 * Les voyelles devant lesquelles l'article défini s'élide.
 *
 * <p>Accentuées comprises : `[aeiou]` écrit à la main laisserait
 * « le établissement », et c'est précisément le mot neutre du produit.
 *
 * <p>Ni `h` ni `y` : l'élision devant eux dépend du mot et non de la lettre
 * — « l'heure » mais « le hangar », « l'yeuse » mais « le yaourt ». Aucun mot
 * du lexique ne commence ainsi aujourd'hui ; les traiter à moitié produirait
 * « l'hangar », ce qui est pire que de ne pas les traiter.
 */
const VOYELLE = /^[aàâäeéèêëiîïoôöuùûü]/i;

/**
 * « la clinique », « le garage », « l'animal ».
 *
 * @param {{nom: string, genre: string}} mot
 */
export function le(mot) {
  if (VOYELLE.test(mot.nom)) {
    return `l'${mot.nom}`;
  }
  return `${mot.genre === 'f' ? 'la' : 'le'} ${mot.nom}`;
}

/**
 * « une clinique », « un garage », « un animal ».
 *
 * <p>Pas d'élision ici : « un animal » et « une épave » s'écrivent en entier.
 *
 * @param {{nom: string, genre: string}} mot
 */
export function un(mot) {
  return `${mot.genre === 'f' ? 'une' : 'un'} ${mot.nom}`;
}
