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
      <p className={AIDE}>
        Le QR code par lequel les clients prennent leur tour, à imprimer et à
        afficher au comptoir.
      </p>

      {echec && (
        <div className="mt-4">
          <Erreur>
            L'affiche n'a pas pu être chargée. Réessayez.
          </Erreur>
        </div>
      )}
      {!affiche && !echec && (
        <p role="status" className={AIDE}>Chargement de l'affiche…</p>
      )}

      {/* `max-w-sm` : la vue hérite sinon de la COLONNE DE LECTURE du tableau,
          768 px — juste pour la prose d'aide au-dessus, faux pour un aperçu.
          Mesuré : la carte faisait 728 px pour un QR de 192, soit 26 % de sa
          largeur. Le sujet de la page flottait dans son cadre, et le blanc d'un
          thème sombre pesait sur toute la colonne. Désormais 512 px pour un QR
          de 256, soit la moitié.
          Pourquoi `lg` et pas plus étroit : l'adresse de repli fait 48
          caractères, soit 405 px en 14 px de chasse fixe. En `max-w-sm` il n'en
          restait que 336, et `break-all` la coupait AU MILIEU d'un mot —
          « …/t/dem » puis « o-atelier ». La page jumelle avait déjà payé ce
          défaut ; le rétrécissement l'avait réintroduit. 464 px utiles ici,
          59 px de marge. La descendre à 11 px l'aurait fait tenir, sous le
          plancher de 12 px que ce produit se donne.
          Ce commentaire reste HORS du bloc : le dépouilleur des gardes retire
          le corps d'un commentaire mais LAISSE ses accolades, et la garde
          attend le bloc suivi directement de sa balise. */}
      {affiche && (
        <div className="mx-auto mt-4 flex w-full max-w-lg flex-col items-center gap-3
                        rounded-[var(--rayon)] border border-bordure-douce
                        bg-[var(--papier)] p-6 text-center text-[var(--sur-papier)]">
          <p className="font-semibold text-[var(--sur-papier-doux)]">{affiche.nom}</p>
          <Qr qr={affiche.qr} className="aspect-square w-64" />
          <p className="break-all font-mono text-sm">{urlLisible(affiche.url)}</p>
          <p className="max-w-[30ch] text-sm font-semibold">{promesse(affiche)}</p>
        </div>
      )}

      {/* Un BOUTON, pas un lien souligné : imprimer est la seule raison d'être
          de cette page, et la page jumelle `/affiche` porte déjà le même geste
          en bouton d'accent. La même action avait deux apparences.
          `cible` et non `cible-min` : 56 px, la barre que ce produit s'est
          donnée pour le comptoir, et non les 44 px d'Apple. Mesuré avant : 44.
          Le nouvel onglet est ANNONCÉ, pas seulement suggéré par la flèche. */}
      <p className="mt-6">
        <a href="/affiche" target="_blank" rel="noopener"
           className={`cible inline-flex items-center justify-center gap-2
                      rounded-[var(--rayon)] bg-accent px-6 font-bold text-sur-accent
                      shadow-1 hover:brightness-110 ${PRESSE} ${ANNEAU}`}>
          Ouvrir l'affiche à imprimer →
          <span className="sr-only">(nouvel onglet)</span>
        </a>
      </p>
    </>
  );
}
