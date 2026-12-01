import { sessionExpiree } from '../accueil/refus.js';
// Les primitives de formulaire, partagées par les écrans qui en portent un.
// Elles existent parce que les mêmes classes revenaient à l'identique sur
// cinq pages : un champ y change de bordure, et il doit changer partout.

/**
 * L'anneau de focus du projet, et sa SEULE source.
 *
 * <p>Il était réécrit à la main sur dix boutons — et absent des DIX-SEPT
 * liens, qui retombaient donc sur l'anneau par défaut du navigateur. Deux
 * anneaux différents dans la même page selon qu'on tabule vers un bouton ou
 * vers un lien : personne ne le remarque élément par élément, tout le monde
 * le ressent sur un parcours au clavier.
 *
 * <p>`outline` et non `ring` : il se pose PAR-DESSUS les bords arrondis sans
 * participer à la mise en page, donc sans décaler quoi que ce soit — un lien
 * en pleine phrase ne doit pas bouger quand il prend le focus.
 */
export const ANNEAU = 'focus-visible:outline-2 focus-visible:outline-offset-2 '
  + 'focus-visible:outline-[var(--anneau)]';

/**
 * Le même anneau, pour les liens qu'on ne peut pas habiller un par un.
 *
 * <p>Les pages légales injectent du HTML juridique qui n'est pas du JSX :
 * cinq de leurs sept liens ne peuvent porter aucune classe, et c'est donc
 * leur conteneur qui doit les habiller. Mesuré au clavier en production le
 * 2026-11-28 avant correction : un lien du corps rendait l'anneau bleu du
 * navigateur pendant que celui de la bande, deux centimètres plus bas,
 * rendait le vert du produit.
 *
 * <p>Écrit en toutes lettres et non composé depuis {@link ANNEAU} : Tailwind
 * lit le TEXTE des sources, une classe fabriquée à l'exécution ne serait
 * jamais générée. C'est la seule raison pour laquelle le triplet apparaît
 * deux fois dans ce fichier — et il n'apparaît nulle part ailleurs.
 */
export const ANNEAU_LIENS = '[&_a]:focus-visible:outline-2 '
  + '[&_a]:focus-visible:outline-offset-2 '
  + '[&_a]:focus-visible:outline-[var(--anneau)]';

// Au survol la bordure se renforce, au focus elle passe à l'accent : le champ
// actif se repère d'un coup d'œil, même sans l'anneau, sur une tablette vue de
// biais. Les deux restent au-dessus du 3:1 (bordure-controle l'est, accent aussi).
export const CHAMP = 'mt-2 w-full rounded-[var(--rayon)] border '
  + 'border-bordure-controle bg-surface px-4 py-3 cible '
  + 'transition-[border-color,box-shadow] duration-[var(--duree-courte)] '
  + `hover:border-sur-fond-doux focus-visible:border-accent ${ANNEAU}`;

export const ETIQUETTE = 'block font-semibold';

export const AIDE = 'mt-2 text-sm leading-relaxed text-sur-fond-doux';

/**
 * Le retour au pressé, et la SEULE source de ce geste.
 *
 * <p>Vingt-trois des vingt-six boutons écrits à la main n'avaient aucun état
 * pressé : leur seule réaction était `hover:`. Or Tailwind 4 enveloppe
 * lui-même tout `hover:` dans `@media (hover:hover)` — vérifié, 13 règles sur
 * 13 — donc sur la TABLETTE DU COMPTOIR, l'appareil où l'ASV passe sa journée,
 * ces boutons ne répondaient strictement rien à l'appui. On touche, et l'écran
 * ne confirme pas qu'il a entendu.
 *
 * <p>`scale` et non `translate-y-px` : le décalage d'un pixel que portaient les
 * trois boutons déjà pourvus est sous le seuil de perception. Un enfoncement de
 * 3 % se voit, et `scale` emporte le contenu du bouton avec lui.
 *
 * <p>La transition est incluse ici parce que les boutons visés n'en ont aucune.
 * Celui qui en déclare déjà une ne doit PAS poser `PRESSE` — deux utilitaires
 * `transition` sur la même balise se départagent par l'ordre de la feuille,
 * pas par celui des classes : il ajoute `transform` à sa propre liste et
 * `active:scale-[0.97]` à la main.
 *
 * <p>`prefers-reduced-motion` ramène la transition à 0,01 ms par la règle
 * globale : l'enfoncement devient instantané au lieu de disparaître. Le retour
 * reste, le mouvement part — ce qui est exactement la bonne dégradation.
 */
export const PRESSE = 'transition-transform duration-[var(--duree-courte)] '
  + 'ease-[var(--courbe-entree)] active:scale-[0.97]';

/**
 * Le bouton de second plan, et sa SEULE source.
 *
 * <p>Il était recopié à l'octet près dans `Mesure`, `Sections` et
 * `Exploitation`. Trois copies divergent ; celle-ci n'est qu'à un endroit.
 */
/**
 * Le lien d'évitement : invisible tant qu'il n'a pas le focus, premier dans
 * l'ordre du DOM, et la toute première chose qu'un clavier rencontre.
 *
 * <p>UN SEUL endroit, parce qu'il y en avait TROIS, écrits différemment — deux
 * en aplat d'accent, un en surface bordée. Un même élément à trois apparences.
 *
 * <p>Et sa hauteur ne venait d'aucun jeton : elle sortait de `focus:py-2` plus
 * la hauteur de ligne. Mesuré en production le 2026-12-01 : **42 px** sur le
 * tableau, deux sous le plancher de 44. Les deux autres, en `focus:py-3`,
 * tombaient juste par accident. Le plancher vient désormais de `cible-min`, et
 * `inline-flex` centre le libellé dedans — une hauteur minimale ne le fait pas
 * toute seule.
 */
export const EVITEMENT = 'sr-only focus:not-sr-only focus:absolute focus:z-30 '
  + 'focus:m-3 focus:inline-flex focus:items-center focus:cible-min '
  + 'focus:rounded-[var(--rayon)] focus:bg-accent focus:px-4 '
  + `focus:font-semibold focus:text-sur-accent focus:shadow-1 ${ANNEAU}`;

export const SECONDAIRE = `cible rounded-[var(--rayon)] border `
  + `border-bordure-controle bg-surface px-4 font-semibold `
  + `hover:bg-surface-douce disabled:opacity-50 ${PRESSE} ${ANNEAU}`;

/**
 * `aria-busy` est posé ICI et non chez l'appelant : ce bouton est désactivé
 * pendant l'envoi, et c'est le seul endroit qui le sait pour tous ses usages.
 */
export function Principal({ children, disabled, ...reste }) {
  return (
    <button {...reste} disabled={disabled} aria-busy={disabled || undefined}
            className={`w-full cible rounded-[var(--rayon)] bg-accent px-6 text-lg
                       font-bold text-sur-accent shadow-1
                       [touch-action:manipulation] ${attenue(disabled)}
                       disabled:cursor-not-allowed
                       transition-[filter,box-shadow,scale]
                       duration-[var(--duree-courte)] ease-[var(--courbe-entree)]
                       hover:shadow-2 hover:brightness-110
                       active:scale-[0.97] active:shadow-1 active:brightness-95
                       ${ANNEAU}`}>
      {children}
    </button>
  );
}

/**
 * Une relecture a échoué : dire QUOI, selon qu'il reste quelque chose à lire.
 *
 * <p>Le mot change avec l'état de l'écran, et c'est tout l'intérêt : dire
 * « périmé » devant des tirets serait faux, et dire « indisponible » au-dessus
 * de chiffres visibles ferait douter de ce qu'on lit. Le tableau de bord
 * portait déjà cette nuance en propre ; elle vit ici désormais, pour que les
 * listes qui l'ignoraient en héritent.
 *
 * <p>`role="status"` et non `alert` : c'est une dégradation, pas une erreur
 * qui demande un geste. On n'interrompt pas une personne au comptoir pour
 * lui dire qu'une liste a deux minutes de retard.
 *
 * @param aDesDonnees l'écran montre-t-il déjà quelque chose à périmer
 * @param quoi le sujet, au pluriel et sans article : « ces rendez-vous »
 */
export function EchecRelecture({ aDesDonnees, quoi }) {
  return (
    <p role="status" className="mt-2 rounded-[var(--rayon)] border
                                border-attention bg-attention-voile px-4 py-3
                                text-sm text-attention">
      {aDesDonnees
        ? `${quoi} peuvent être périmés : la dernière relecture a échoué.`
        : `${quoi} n'ont pas pu être lus.`}
    </p>
  );
}

/**
 * Un chargement a échoué : dire quoi faire, et ne pas mentir.
 *
 * <p>« Réessayez dans un instant » était recopié dans cinq vues, et c'est ce
 * qui avait permis à `affiche.jsx` d'être juste — il renvoyait à la connexion
 * sur un 401 — pendant que les cinq autres conseillaient de réessayer un
 * refus qui sera refusé de nouveau.
 *
 * @param statut le code HTTP de l'échec, `'reseau'` si rien n'a répondu
 * @param quoi le sujet, tel qu'il ouvre la phrase : « La mesure »
 */
export function EchecDeChargement({ statut, quoi }) {
  if (sessionExpiree(statut)) {
    return (
      <Erreur>
        Votre session a expiré. La page va revenir à l'écran de connexion.
      </Erreur>
    );
  }
  return <Erreur>{quoi} n'a pas pu être chargé. Réessayez dans un instant.</Erreur>;
}

export function Erreur({ children }) {
  if (!children) return null;
  return (
    <div role="alert"
         className="rounded-[var(--rayon)] border border-alerte bg-alerte-voile
                    px-4 py-3 leading-relaxed text-alerte">{children}</div>
  );
}

/**
 * L'atténuation d'un bouton désactivé — JAMAIS pendant un envoi.
 *
 * `opacity` compose l'élément ENTIER avec la page : fond et texte reçoivent
 * le même mélange. Mesuré sur le bouton principal en thème clair, le texte
 * passe de 7,64:1 à 2,97:1. Or `disabled` servait aussi d'état de chargement,
 * donc « Un instant… » devenait presque illisible au moment précis où il
 * demande d'attendre.
 *
 * WCAG 1.4.3 exempte les contrôles inactifs — mais un bouton qui envoie n'est
 * pas inactif, il travaille. On garde donc l'opacité pleine, et `aria-busy`
 * le dit à la voix.
 */
export const attenue = (envoi) => (envoi ? '' : 'disabled:opacity-60');

export function Info({ children }) {
  if (!children) return null;
  return (
    <div role="status"
         className="rounded-[var(--rayon)] border border-info bg-info-voile
                    px-4 py-3 leading-relaxed text-info-texte">{children}</div>
  );
}
