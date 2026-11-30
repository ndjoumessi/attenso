// Ce que la tablette retient d'une session, et rien de plus.
import { lexique } from '../composants/lexique.js';
export const CLE_JETON = 'attenso.jeton';
export const CLE_CLINIQUE = 'attenso.clinique';
export const CLE_SLUG = 'attenso.slug';
/**
 * Le métier du locataire, d'où l'interface tire ses mots.
 *
 * <p>Rangé ici et pas seulement lu de `/api/compte` : le tableau s'affiche
 * AVANT d'avoir réussi un appel — c'est explicite dans `accueil.jsx` — et sans
 * cette clé un garagiste hors réseau lirait les mots du vétérinaire. La clé
 * garde son nom `attenso.clinique` pour le NOM de l'établissement : renommer
 * une clé de stockage déconnecterait les tablettes déjà installées.
 */
export const CLE_METIER = 'attenso.metier';
// Survit au rechargement qui suit un changement de mot de passe, et à lui
// seul : sans ça, la confirmation disparaîtrait avec la page qui l'a demandée.
export const CLE_MDP_CHANGE = 'attenso.mdp-change';

/**
 * Ce que la page de connexion REPROPOSE, et qui n'est pas une session.
 *
 * <p>L'établissement et l'adresse, JAMAIS le mot de passe : celui-ci est
 * effacé du champ dès qu'il est parti — choix délibéré de `Connexion.jsx` —
 * et le ranger ici y reviendrait, en clair, sur une tablette posée sur un
 * comptoir public.
 *
 * <p>Survit à {@link oublierSession}, et c'est voulu : se déconnecter n'est
 * pas oublier sur quel comptoir on travaille. Sans ça la case serait vidée au
 * premier 401 et ne servirait à rien.
 */
export const CLE_MEMOIRE = 'attenso.memoire-connexion';

/**
 * L'établissement et l'adresse du dernier succès, ou `null`.
 *
 * <p>Illisible — version antérieure, écriture interrompue — vaut `null` : une
 * valeur abîmée ne doit pas empêcher de se connecter.
 */
export function memoireDeConnexion() {
  try {
    const brut = localStorage.getItem(CLE_MEMOIRE);
    return brut ? JSON.parse(brut) : null;
  } catch {
    return null;
  }
}

export function retenirLaConnexion(slug, email) {
  localStorage.setItem(CLE_MEMOIRE, JSON.stringify({ slug, email }));
}

export const oublierLaConnexion = () => localStorage.removeItem(CLE_MEMOIRE);

export const jetonCourant = () => localStorage.getItem(CLE_JETON);

export const entete = (jeton) => ({ Authorization: `Bearer ${jeton}` });

/** Vide la session. Le journal local est traité à part : il peut contenir
 *  des gestes qui ne sont jamais arrivés au serveur. */
export function oublierSession() {
  localStorage.removeItem(CLE_JETON);
  localStorage.removeItem(CLE_SLUG);
  localStorage.removeItem(CLE_CLINIQUE);
  localStorage.removeItem(CLE_METIER);
}

/**
 * Le métier rangé à la connexion, ou `null`.
 *
 * <p>Lisible au PREMIER rendu, et c'est la raison d'être de cette fonction :
 * `accueil.html`, `affiche.html` et `ecran.html` ne sont pas pré-rendus — voir
 * la liste `PAGES` de `prerender.mjs` — donc eux peuvent lire le stockage
 * pendant le rendu, sans effet et sans scintillement. Les pages pré-rendues,
 * elles, ne doivent rien lire avant leur première réponse.
 */
export const metierCourant = () => (typeof localStorage === 'undefined'
  ? null : localStorage.getItem(CLE_METIER));

/**
 * Les mots du métier, pour une page du tableau.
 *
 * <p>Ici et non répété dans chaque vue : sept écrans en ont besoin, et sept
 * copies de `lexique(metierCourant())` divergeraient le jour où le repli
 * change. À n'employer que depuis une page NON pré-rendue — le tableau,
 * l'affiche, le mur — puisque le stockage n'existe pas à la construction.
 */
export const motsDuTableau = () => lexique(metierCourant()).mots;

/** Les phrases du métier, pour une page du tableau. Voir {@link motsDuTableau}. */
export const phrasesDuTableau = () => lexique(metierCourant()).phrases;
