import { useEffect, useState } from 'react';
import { BandeLegale, Retour } from './chrome.jsx';
import { ANNEAU_LIENS } from './formulaire.jsx';
import { vitrineDuMetier } from './lexique.js';

/** Ce qui manque est dit, pas masqué : un blanc dans des mentions légales
 *  ressemble à une page en règle, et ne l'est pas. */
export const MANQUE = 'à compléter';

/**
 * L'identité de l'éditeur, chargée depuis le serveur.
 *
 * Elle ne vit PAS dans le HTML : ce dépôt est public, et une raison sociale,
 * un siège et un nom de directeur de publication n'ont rien à faire dans un
 * historique Git que personne ne peut effacer.
 */
export function useEditeur() {
  const [editeur, setEditeur] = useState({});
  useEffect(() => {
    fetch('/api/editeur')
      .then((r) => (r.ok ? r.json() : {}))
      .then(setEditeur)
      // Hors réseau, la page reste lisible : seuls les champs d'identité
      // manquent, et le reste du texte est ce qui engage.
      .catch(() => {});
  }, []);
  return editeur;
}

export function Valeur({ children }) {
  const vide = !children || !String(children).trim();
  return (
    <span className={vide ? 'text-sur-fond-doux italic' : undefined}>
      {vide ? MANQUE : children}
    </span>
  );
}

/**
 * La mise en page commune aux trois pages légales.
 *
 * <p>Le retour ramène à la vitrine DU MÉTIER d'où l'on vient. Il déposait sur
 * le hub, et ces trois pages sont les mêmes pour les deux métiers : rien dans
 * la page ne peut dire d'où l'on venait, donc la bande légale du chrome écrit
 * le métier dans le lien et cette page le relit.
 *
 * <p>Dans un EFFET, donc après l'hydratation : ces pages sont pré-rendues, et
 * lire `location` pendant le rendu ferait diverger le premier rendu du HTML
 * servi. Le hub reste donc la destination jusqu'à l'hydratation — même patron
 * que `retourVitrine` sur la page d'inscription.
 */
export function PageLegale({ titre, children }) {
  const [retour, setRetour] = useState('/');
  useEffect(() => {
    setRetour(vitrineDuMetier(
      new URLSearchParams(location.search).get('metier')));
  }, []);
  return (
    <main className="mx-auto w-full max-w-3xl px-5 py-10">
      <Retour href={retour} />
      <h1 className="mt-4 text-3xl font-bold tracking-tight sm:text-4xl">{titre}</h1>
      {/* La mesure est bornée à 70 caractères : au-delà, l'œil perd la ligne
          suivante, et un texte juridique est déjà assez difficile à suivre. */}
      {/* L'anneau est posé ICI, sur le conteneur, et non par les liens
          eux-mêmes : cinq des sept liens de ces pages vivent dans le HTML
          juridique injecté, qui n'est pas du JSX et ne peut porter aucune
          classe. Mesuré au clavier en production avant correction : le lien
          « CNIL » du corps rendait l'anneau bleu du navigateur pendant que
          « Mentions légales », deux centimètres plus bas, rendait le vert du
          produit. Les trois classes sont écrites en toutes lettres plutôt que
          composées depuis `ANNEAU` : Tailwind lit le TEXTE des sources, une
          classe fabriquée à l'exécution ne serait jamais générée. */}
      <div className={`mt-8 max-w-[70ch] space-y-4 leading-relaxed
                      [&_a]:text-accent-texte [&_a]:underline ${ANNEAU_LIENS}
                      [&_dd]:mb-2 [&_dt]:mt-3 [&_dt]:font-semibold
                      [&_h2]:mt-10 [&_h2]:text-xl [&_h2]:font-bold
                      [&_h3]:mt-6 [&_h3]:font-semibold
                      [&_li]:mt-1 [&_ul]:list-disc [&_ul]:pl-6`}>
        {children}
      </div>
      <BandeLegale />
    </main>
  );
}
