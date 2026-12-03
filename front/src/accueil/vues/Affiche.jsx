import { useEffect, useState } from 'react';
import { appel } from '../../../../src/main/resources/static/app/attenso.js';
import {
  promesse, urlLisible,
} from '../../../../src/main/resources/static/app/vue-affiche.js';
import {
  AIDE, ANNEAU, Erreur, PRESSE,
} from '../../composants/formulaire.jsx';
import { Qr } from '../../composants/qr.jsx';
import { Titre } from '../Sections.jsx';
import { entete } from '../session.js';

/**
 * La vue Affiche du comptoir : le QR par lequel les clients prennent leur tour,
 * et le bouton qui ouvre l'affiche à imprimer.
 *
 * <p>`titre` : `false` quand le tableau l'enveloppe, dont l'en-tête dit déjà
 * « Affiche du comptoir ».
 *
 * <p>Trois états : pas encore chargée (`null`, sans échec), chargée, en échec.
 * Sans cette distinction la vue afficherait un aperçu vide avant la réponse.
 *
 * <p>`/affiche` s'ouvre dans un NOUVEL onglet : son lien « Retour au tableau »
 * mène à `/connexion`, donc le suivre ferait repasser le personnel par la
 * connexion et lui ferait perdre l'état du tableau. `rel="noopener"` retire à
 * la page ouverte sa référence `window.opener` vers le tableau du personnel.
 */
export function Affiche({ jeton, titre = true }) {
  const [affiche, setAffiche] = useState(null);
  const [echec, setEchec] = useState(false);

  useEffect(() => {
    let annule = false;
    appel('/api/affiche', { headers: entete(jeton) })
      .then((recu) => { if (!annule) { setAffiche(recu); setEchec(false); } })
      .catch(() => { if (!annule) setEchec(true); });
    return () => { annule = true; };
  }, [jeton]);

  return (
    <>
      {titre && <Titre>L'affiche du comptoir</Titre>}

      {/* UN SEUL BLOC, qui grandit dans la hauteur et se centre dedans.
          Mesuré avant, à 1280 × 900 : le contenu s'arrêtait à 654 px et
          laissait 246 px de vide sous le bouton — plus du quart de l'écran,
          d'un seul côté. Et la même composition portait trois largeurs : une
          aide de 768, une carte de 512, un bouton de 253 flottant sous elle
          sans rapport avec son bord. Désormais l'aide, la carte et l'action
          partagent la largeur du bloc, et le vide se répartit au-dessus et
          au-dessous au lieu de tomber sous le dernier élément.

          `max-w-lg` vit ICI et nulle part ailleurs dans la vue. 512 px pour un
          QR de 256, soit la moitié : la carte faisait 728 px pour un QR de 192
          — le sujet de la page flottait dans son cadre, et le blanc d'un thème
          sombre pesait sur toute la colonne de lecture. Pourquoi `lg` et pas
          plus étroit : l'adresse de repli fait 48 caractères, soit 405 px en
          14 px de chasse fixe. En `max-w-sm` il n'en restait que 336, et
          `break-all` la coupait AU MILIEU d'un mot — « …/t/dem » puis
          « o-atelier ». La page jumelle avait déjà payé ce défaut.

          `grow` n'opère QUE parce que la colonne du tableau est elle-même une
          colonne flex (`accueil.jsx`, `id="tableau"`). Sans elle il est
          inerte — le vide reviendrait sans qu'une classe ait bougé ici. Une
          garde en deux moitiés le vérifie des deux côtés. */}
      <div className="mx-auto flex w-full max-w-lg grow flex-col justify-center gap-4">
        <p className={AIDE}>
          Le QR code par lequel les clients prennent leur tour, à imprimer et à
          afficher au comptoir.
        </p>

        {echec && (
          <Erreur>
            L'affiche n'a pas pu être chargée. Réessayez.
          </Erreur>
        )}
        {!affiche && !echec && (
          <p role="status" className={AIDE}>Chargement de l'affiche…</p>
        )}

        {/* Ce commentaire reste HORS du bloc qui suit : le dépouilleur des
            gardes retire le corps d'un commentaire mais LAISSE ses accolades,
            et la garde attend le bloc suivi directement de sa balise. */}
        {affiche && (
          <div className="flex w-full flex-col items-center gap-3
                          rounded-[var(--rayon)] border border-bordure-douce
                          bg-[var(--papier)] p-6 text-center text-[var(--sur-papier)]">
            <p className="font-semibold text-[var(--sur-papier-doux)]">{affiche.nom}</p>
            <Qr qr={affiche.qr} className="aspect-square w-64" />
            <p className="break-all font-mono text-sm">{urlLisible(affiche.url)}</p>
            <p className="max-w-[30ch] text-sm font-semibold">{promesse(affiche)}</p>
          </div>
        )}

        {/* Un BOUTON, pas un lien souligné : imprimer est la seule raison
            d'être de cette page, et la page jumelle `/affiche` porte déjà le
            même geste en bouton d'accent. La même action avait deux apparences.
            `w-full` et non une largeur de texte : le bouton épouse le bord de
            la carte, et c'est ce qui l'y ancre — c'est la seule action de
            l'écran, elle n'a pas à se faire chercher.
            `cible` et non `cible-min` : 56 px, la barre que ce produit s'est
            donnée pour le comptoir, et non les 44 px d'Apple. Mesuré avant : 44.
            Le nouvel onglet est ANNONCÉ, pas seulement suggéré par la flèche.
            Il reste HORS de la carte : la carte est l'aperçu du papier, et le
            papier ne porte pas de bouton. */}
        <a href="/affiche" target="_blank" rel="noopener"
           className={`cible flex w-full items-center justify-center gap-2
                      rounded-[var(--rayon)] bg-accent px-6 font-bold text-sur-accent
                      shadow-1 hover:brightness-110 ${PRESSE} ${ANNEAU}`}>
          Ouvrir l'affiche à imprimer →
          <span className="sr-only">(nouvel onglet)</span>
        </a>
      </div>
    </>
  );
}
