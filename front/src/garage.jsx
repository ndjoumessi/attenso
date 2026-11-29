import { ApercuFile, FIGURE_GARAGE } from './composants/apercu-file.jsx';
import { Appel, Bande, Colonne, Fleche, Mesure, RYTHME } from './composants/base.jsx';
import { ANNEAU } from './composants/formulaire.jsx';
import {
  AutreMetier, BULLE, COURBE, Entete, Etat, Icone, ONDE, Pied,
} from './vitrine.jsx';

/**
 * La vitrine du garage.
 *
 * <p>Une page à part et non une vitrine neutre, et c'est la décision centrale
 * de ce travail : un produit générique ne convainc aucun des deux métiers. La
 * vitrine vétérinaire nomme son monde, celle-ci nomme le sien.
 *
 * <p>Ce qui est PARTAGÉ avec `vitrine.jsx` : l'en-tête, le pied, la section
 * « Où en est Attenso », les tracés d'icônes, et toute la mise en page de
 * `composants/base.jsx` — avec les raisons qui y sont commentées. Ce qui ne
 * l'est pas : les mots. Ils sont écrits pour un atelier et non transposés de
 * la clinique, sinon la page ne nommerait personne.
 *
 * <p>Comme la vitrine vétérinaire, elle est PRÉ-RENDUE sans hydratation : rien
 * d'interactif, aucun JavaScript chargé, et un prospect sur un réseau
 * médiocre la lit tout de suite. Elle ne lit donc aucune donnée.
 */

const INSCRIPTION = '/inscription?metier=garage';

function Heros() {
  return (
    <section className={`relative ${RYTHME}`}>
      <Colonne className="relative">
        <p className="mb-4 text-sm text-sur-fond-doux">
          File d'attente virtuelle pour garages et centres auto
        </p>
        <h1 className="text-[2rem] font-medium leading-[1.05] tracking-[-0.02em]
                       sm:text-6xl sm:leading-[1.1]">
          Vos clients attendent où ils veulent.
          <span className="block text-sur-fond-doux">Pas debout devant votre comptoir.</span>
        </h1>
        <Mesure className="mt-6">
          <p className="text-xl leading-relaxed text-sur-fond-doux">
            Ils scannent un QR code en arrivant, vont faire leurs courses à côté, et
            reçoivent un SMS quand c'est bientôt à eux. Votre comptoir garde la main
            sur l'ordre de passage.
          </p>
        </Mesure>
        <div className="mt-8 flex flex-wrap gap-3">
          <Appel href={INSCRIPTION}>Inscrire mon garage <Fleche /></Appel>
          <Appel href="#comment" variante="discret">Voir comment ça marche</Appel>
        </div>
        <p className="mt-4 text-sm text-sur-fond-doux">
          Sans installation, sans matériel. Résiliable à tout moment.
        </p>
        <AutreMetier href="/veterinaire" qui="vétérinaire" quoi="les cliniques" />
        <div className="mt-10 sm:mt-12">
          <ApercuFile figure={FIGURE_GARAGE} />
        </div>
      </Colonne>
    </section>
  );
}

/**
 * Le coût, puis ce qui le supprime — une seule section.
 *
 * <p>C'étaient deux écrans : « Ce que l'attente vous coûte » et « Ce que ça
 * change ». Le coût est le problème et les bénéfices sont la réponse ; les
 * séparer cassait l'argument en deux, et donnait deux sections de même
 * poids là où l'une sert l'autre.
 */
function CoutEtRemede() {
  return (
    <Bande aria="titre-probleme">
      <h2 id="titre-probleme" className="text-3xl font-medium tracking-tight sm:text-4xl">
        Ce que l'attente vous coûte
      </h2>
      <div className="mt-8 overflow-hidden rounded-[var(--rayon-lg)] border
                      border-bordure-douce bg-surface shadow-1">
        <div className="flex flex-col gap-6 p-8 sm:flex-row sm:items-center sm:p-10">
          <p className="text-6xl font-medium tracking-tight text-alerte sm:text-7xl">400 €</p>
          <p className="max-w-sm text-lg leading-relaxed text-sur-fond-doux">
            perdus chaque mois pour deux clients par semaine qui repartent sans
            avoir fait faire le travail.
          </p>
        </div>
        <p className="border-t border-bordure-douce bg-surface-douce px-8 py-6
                      text-sur-fond-doux sm:px-10">
          Personne ne les compte aujourd'hui : ils partent sans rien dire. Attenso
          les compte, et c'est le premier chiffre que vous verrez sur votre tableau.
        </p>
      </div>
    

      <h3 className="mt-14 text-2xl font-medium tracking-tight sm:text-3xl">
        Ce que ça change
      </h3>
      <ul className="mt-10 grid gap-6 sm:grid-cols-3">
        {BENEFICES.map((b) => (
          <li key={b.titre}
              className="rounded-[var(--rayon-lg)] border border-bordure-douce
                         bg-surface p-6 shadow-1">
            <Icone chemin={b.chemin} />
            <h4 className="mt-4 text-lg font-medium">{b.titre}</h4>
            <p className="mt-2 leading-relaxed text-sur-fond-doux">{b.texte}</p>
          </li>
        ))}
      </ul>
    
    </Bande>
  );
}

const BENEFICES = [
  {
    titre: 'Un comptoir dégagé', chemin: [ONDE],
    texte: 'Moins de monde debout devant le comptoir, moins de « c\'est encore '
      + 'long ? » au milieu d\'une prise en charge. Ceux qui préfèrent attendre '
      + 'sur place le peuvent toujours.',
  },
  {
    titre: 'Un SMS, au bon moment', chemin: [BULLE],
    texte: "« C'est presque à vous, merci de revenir. » Envoyé au nom de votre "
      + 'garage, pas au nôtre. Deux messages par visite, pas davantage.',
  },
  {
    titre: 'Les départs, comptés', chemin: [COURBE, 'M7 15l4-5 3 3 5-7'],
    texte: 'Un bouton « parti sans être vu » distinct de « absent ». À la fin du '
      + "mois, vous savez ce que l'attente vous a réellement coûté.",
  },
];


const ETAPES = [
  ['Le client arrive et scanne',
    'Un QR code imprimé sur votre comptoir. Il laisse son mobile, reçoit son '
    + 'numéro. Pas de compte, pas de mot de passe.'],
  ['Il attend où il veut',
    "Dans les commerces d'à côté, dans sa voiture, ou sur place s'il préfère. "
    + 'Une page lui montre son rang, qui se met à jour toute seule.'],
  ['Votre comptoir fait avancer la file',
    'Une tablette, de gros boutons. Un véhicule immobilisé passe devant en un '
    + 'geste, et les personnes déjà prévenues en sont informées.'],
  ["L'écran appelle",
    "Un numéro en grand sur un écran de l'accueil. Et si le réseau tombe, la "
    + 'tablette continue de fonctionner.'],
];

function Comment() {
  return (
    <Bande id="comment" aria="titre-comment" className="bg-surface-douce">
      <h2 id="titre-comment" className="text-3xl font-medium tracking-tight sm:text-4xl">
        Une journée avec Attenso
      </h2>
      <ol className="mt-10 space-y-0">
        {ETAPES.map(([titre, texte], i) => (
          <li key={titre} className="relative flex gap-5 pb-10 last:pb-0">
            {i < ETAPES.length - 1 && (
              <span aria-hidden="true"
                    className="absolute left-5 top-11 -ml-px h-[calc(100%-2.75rem)]
                               w-0.5 bg-bordure-douce" />
            )}
            <span aria-hidden="true"
                  className="relative z-10 flex size-10 shrink-0 items-center
                             justify-center rounded-full bg-accent text-sur-accent
                             font-medium">
              {i + 1}
            </span>
            <div className="pt-1">
              <h3 className="text-lg font-medium">{titre}</h3>
              <Mesure><p className="mt-1 leading-relaxed text-sur-fond-doux">{texte}</p></Mesure>
            </div>
          </li>
        ))}
      </ol>
    </Bande>
  );
}

// Mêmes prix et mêmes volumes que la vitrine vétérinaire — c'est la même
// grille du §13 — mais le palier du milieu porte le nom du métier : un
// garagiste ne doit pas lire un tarif « Clinique ». La constante Java garde
// son nom, qui est persisté et porte un prix chez le prestataire de paiement ;
// c'est `PrixAfficheTest` qui tient les deux pages alignées sur elle.
const TARIFS = [
  { nom: 'Comptoir', prix: '69 €', volume: "Jusqu'à 300 visites par mois", avant: true },
  { nom: 'Atelier', prix: '149 €', volume: "Jusqu'à 800 visites par mois" },
  { nom: 'Centre', prix: '239 €', volume: "Jusqu'à 1 500 visites par mois" },
];

function Tarifs() {
  return (
    <Bande aria="titre-tarifs">
      <h2 id="titre-tarifs" className="text-3xl font-medium tracking-tight sm:text-4xl">
        Ensuite, selon votre volume
      </h2>
      <ul className="mt-10 grid gap-6 sm:grid-cols-3">
        {TARIFS.map((t) => (
          <li key={t.nom}
              className={`relative rounded-[var(--rayon-lg)] border bg-surface p-6
                ${t.avant
                  ? 'border-accent shadow-2 ring-1 ring-accent'
                  : 'border-bordure-douce shadow-1'}`}>
            {t.avant && (
              <span className="absolute -top-3 left-6 rounded-full bg-accent px-3 py-1
                               text-xs font-medium text-sur-accent">
                Le plus avantageux
              </span>
            )}
            <p className="text-sm font-medium text-sur-fond-doux">{t.nom}</p>
            <p className="mt-2 text-4xl font-medium tracking-tight">
              {t.prix}<small className="text-base font-normal text-sur-fond-doux"> / mois</small>
            </p>
            <p className="mt-2 text-sur-fond-doux">{t.volume}</p>
          </li>
        ))}
      </ul>
      <p className="mt-6 text-sm text-sur-fond-doux">
        Au-delà du volume inclus, chaque visite supplémentaire est facturée 0,15 €.
      </p>
      <Mesure className="mt-4">
        <p className="text-sm leading-relaxed text-sur-fond-doux">
          Au volume, pas au nombre de ponts : un garage à trois mécaniciens qui
          voit peu de monde ne paie pas pour ses baies. SMS compris dans tous
          les paliers.
        </p>
      </Mesure>
    </Bande>
  );
}

function Souscrire() {
  return (
    <Bande id="souscrire" aria="titre-souscrire" className="bg-accent-voile">
      <div className="text-center">
        <h2 id="titre-souscrire" className="text-3xl font-medium tracking-tight sm:text-4xl">
          Ouvrir ma file d'attente
        </h2>
        <p className="mx-auto mt-4 max-w-[38rem] leading-relaxed text-sur-fond-doux">
          Trois minutes, aucun matériel à acheter, aucun logiciel à installer.
          Vous repartez avec le QR code à imprimer et poser au comptoir.
        </p>
        <div className="mt-8 flex justify-center">
          <Appel href={INSCRIPTION}>Inscrire mon garage <Fleche /></Appel>
        </div>
        <p className="mt-4 text-sm text-sur-fond-doux">
          Une question d'abord&nbsp;?{' '}
          <a className={`underline ${ANNEAU}`} href="mailto:contact@attenso.fr">contact@attenso.fr</a>,
          réponse sous deux jours ouvrés.
        </p>
      </div>
    </Bande>
  );
}

export function Garage() {
  return (
    <>
      <a href="#contenu"
         className={`sr-only focus:not-sr-only focus:absolute focus:z-30 focus:m-3
                    focus:rounded-[var(--rayon)] focus:bg-accent focus:px-4 focus:py-3
                    focus:text-sur-accent ${ANNEAU}`}>
        Aller au contenu
      </a>
      <Entete />
      <main id="contenu">
        <Heros />
        <CoutEtRemede />
        <Comment />
        <Tarifs />
        <Etat />
        <Souscrire />
      </main>
      <Pied promesse="Attenso — file d'attente virtuelle pour garages et centres auto." />
    </>
  );
}
