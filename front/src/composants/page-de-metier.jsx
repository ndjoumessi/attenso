import { ApercuFile } from './apercu-file.jsx';
import { Appel, Bande, Colonne, Fleche, Mesure, RYTHME } from './base.jsx';
import { ANNEAU } from './formulaire.jsx';
import { AutreMetier, Entete, Etat, Icone, Pied } from '../vitrine.jsx';

/**
 * La page qui VEND Attenso à un métier. Une seule, paramétrée par ses mots.
 *
 * <p>Il y en avait deux, identiques à 77 % : 225 lignes en double, dont la
 * section du coût à un mot près et `Comment` au commentaire près. Le dépôt
 * s'était pourtant écrit la règle, en tête de `vitrine.jsx` : « ce qui se
 * partage, c'est la mise en page et ses raisons ; ce qui ne se partage pas,
 * ce sont les mots. » Les deux pages faisaient l'inverse.
 *
 * <p>Ce que la duplication coûtait, mesuré et pas supposé : la dernière
 * modification de structure a dû être appliquée DEUX FOIS, et
 * `pages-de-metier.test.js` n'existait que pour surveiller une divergence
 * que ce fichier rend maintenant impossible. Cette garde était elle-même
 * contournable — elle comptait cinq noms connus au lieu de compter les
 * sections — ce qui est le sort ordinaire d'une garde qui remplace une
 * structure.
 *
 * <p>Elle coûtait aussi des RAISONS. La page garage avait perdu en chemin les
 * commentaires de la page vétérinaire : celui qui explique pourquoi le héros
 * respire au même rythme sans être une `Bande`, et celui qui interdit
 * d'intercaler la figure entre le titre et les appels à l'action. La seconde
 * leçon venait d'être repayée sur le hub, où les figures intercalées
 * repoussaient les portes à 865 px. Ici, les raisons sont écrites une fois et
 * valent pour les deux métiers.
 *
 * <p>Elle est PRÉ-RENDUE sans hydratation : rien d'interactif, aucun
 * JavaScript chargé, et un prospect sur un réseau médiocre la lit tout de
 * suite. Elle ne lit donc aucune donnée — ni `location`, ni état, ni appel.
 *
 * <p>Elle se suffit à elle-même : en-tête, souscription et bande légale.
 * Quelqu'un peut arriver par un lien ou une recherche sans jamais passer par
 * le hub, et doit pouvoir acheter sans remonter d'un cran.
 *
 * @param mots tout ce qui nomme un monde : voir `veterinaire.jsx` pour la
 *        forme attendue, qui en est la référence commentée.
 */
export function PageDeMetier({ mots }) {
  return (
    <>
      <a href="#contenu"
         className={`sr-only focus:not-sr-only focus:absolute focus:z-30 focus:m-3
                    focus:rounded-[var(--rayon)] focus:bg-accent focus:px-4 focus:py-3
                    focus:text-sur-accent ${ANNEAU}`}>
        Aller au contenu
      </a>
      <Entete metier={mots.metier} />
      <main id="contenu">
        <Heros mots={mots} />
        <CoutEtRemede mots={mots} />
        <Comment etapes={mots.etapes} />
        <Tarifs tarifs={mots.tarifs} volume={mots.volume} />
        <Etat />
        <Souscrire mots={mots} />
      </main>
      <Pied promesse={mots.promesse} metier={mots.metier} />
    </>
  );
}

function Heros({ mots }) {
  // Le héros n'est pas une `Bande` — il n'a pas de titre de section — mais il
  // respire au MÊME rythme, depuis la même source.
  //
  // Il n'avait d'abord que le haut, par crainte que les deux rembourrages
  // n'ouvrent « 208 px là où le reste de la page en tient 192 ». Les 208
  // venaient de l'ancien `py-28` de Tailwind, soit 112 px : une valeur que le
  // passage aux jetons avait déjà remplacée. Avec `--pas-24`, la somme fait
  // 96 + 96 = 192, c'est-à-dire exactement le rythme. Mesuré : le creux était
  // de 96 px, moitié moins que toutes les autres jointures.
  return (
    <section className={`relative ${RYTHME}`}>
      <Colonne className="relative">
        <p className="mb-4 text-sm text-sur-fond-doux">
          {mots.kicker}
        </p>
        {/* Resserré SUR MOBILE SEULEMENT, et typographiquement : la conception
            demandait un titre « plus court à l'œil », pas un texte réécrit.
            Les deux ne sont pas la même chose, et c'est en les confondant que
            la première version n'avait resserré que de 8 px de marge. */}
        <h1 className="text-[2rem] font-medium leading-[1.05] tracking-[-0.02em]
                       sm:text-6xl sm:leading-[1.1]">
          {PROMESSE_COMMUNE}
          <span className="block text-sur-fond-doux">{mots.titreSecond}</span>
        </h1>
        <Mesure className="mt-6">
          <p className="text-xl leading-relaxed text-sur-fond-doux">
            {mots.accroche}
          </p>
        </Mesure>
        <div className="mt-8 flex flex-wrap gap-3">
          <Appel href={mots.inscription}>{mots.appel} <Fleche /></Appel>
          <Appel href="#comment" variante="discret">Voir comment ça marche</Appel>
        </div>
        <p className="mt-4 text-sm text-sur-fond-doux">
          Sans installation, sans matériel. Résiliable à tout moment.
        </p>
        <AutreMetier href={mots.pont.href} qui={mots.pont.qui} quoi={mots.pont.quoi} />
        {/* L'écran que l'accueil aura sous les doigts. Il vient APRÈS les
            appels à l'action, et non entre le titre et eux : sur un téléphone,
            s'intercaler les repousserait sous la ligne de flottaison et
            aggraverait ce qu'on vient corriger. Le hub l'a repayé : deux
            figures intercalées y mettaient les portes à 865 px. */}
        <div className="mt-10 sm:mt-12">
          <ApercuFile figure={mots.figure} legende={mots.legende} />
        </div>
      </Colonne>
    </section>
  );
}

/**
 * La première ligne du titre, la même pour tous les métiers.
 *
 * <p>C'est la promesse du produit, pas celle d'un monde : ce qui change d'un
 * métier à l'autre est la seconde ligne, qui dit où les clients n'attendent
 * PLUS. La garder ici évite qu'une page la reformule seule et que les deux
 * titres se mettent à diverger sur ce qu'Attenso promet.
 */
const PROMESSE_COMMUNE = 'Vos clients attendent où ils veulent.';

/**
 * Le coût, puis ce qui le supprime — une seule section.
 *
 * <p>C'étaient deux écrans : « Ce que l'attente vous coûte » et « Ce que ça
 * change ». Le coût est le problème et les bénéfices sont la réponse ; les
 * séparer cassait l'argument en deux, et donnait deux sections de même
 * poids là où l'une sert l'autre.
 *
 * <p>Les titres de cartes sont des `h4` et non des `h3` : ils sont ENFANTS de
 * « Ce que ça change », qui est un `h3`. Frères, la section se lisait vide à
 * la navigation par titres, suivie de trois sections sœurs.
 */
function CoutEtRemede({ mots }) {
  return (
    <Bande aria="titre-probleme">
      <h2 id="titre-probleme" className="text-3xl font-medium tracking-tight sm:text-4xl">
        Ce que l'attente vous coûte
      </h2>
      <div className="mt-8 overflow-hidden rounded-[var(--rayon-lg)] border
                      border-bordure-douce bg-surface shadow-1">
        <div className="flex flex-col gap-6 p-8 sm:flex-row sm:items-center sm:p-10">
          <p className="text-6xl font-medium tracking-tight text-alerte sm:text-7xl">{mots.cout.montant}</p>
          <p className="max-w-sm text-lg leading-relaxed text-sur-fond-doux">
            {mots.cout.phrase}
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
        {mots.benefices.map((b) => (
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

/**
 * La journée, en quatre étapes.
 *
 * <p>Elle porte `bg-surface-douce` : c'est la seule rupture de surface du haut
 * de page, et la conception la liste parmi les remèdes au « ça ne fait pas
 * sérieux ». Sans elle, les quatre premières sections partageaient un seul
 * fond sur 3 218 px à 1280 — 6,7 écrans de téléphone sans respiration.
 */
function Comment({ etapes }) {
  return (
    <Bande id="comment" aria="titre-comment" className="bg-surface-douce">
      <h2 id="titre-comment" className="text-3xl font-medium tracking-tight sm:text-4xl">
        Une journée avec Attenso
      </h2>
      <ol className="mt-10 space-y-0">
        {etapes.map(([titre, texte], i) => (
          <li key={titre} className="relative flex gap-5 pb-10 last:pb-0">
            {/* Le filet qui relie les étapes : il dit « ceci est une suite »
                mieux qu'une liste numérotée seule, et s'arrête à la dernière. */}
            {i < etapes.length - 1 && (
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

/**
 * La grille tarifaire.
 *
 * <p>Les prix et les volumes sont les mêmes pour tous les métiers — c'est la
 * même grille du §13 — mais le palier du milieu porte le nom du métier : un
 * garagiste ne doit pas lire un tarif « Clinique ». La constante Java garde
 * son nom, qui est persisté et porte un prix chez le prestataire de paiement ;
 * c'est `PrixAfficheTest` qui tient les pages alignées sur elle.
 */
function Tarifs({ tarifs, volume }) {
  return (
    <Bande aria="titre-tarifs">
      <h2 id="titre-tarifs" className="text-3xl font-medium tracking-tight sm:text-4xl">
        Ensuite, selon votre volume
      </h2>
      <ul className="mt-10 grid gap-6 sm:grid-cols-3">
        {tarifs.map((t) => (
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
          {volume}
        </p>
      </Mesure>
    </Bande>
  );
}

function Souscrire({ mots }) {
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
          <Appel href={mots.inscription}>{mots.appel} <Fleche /></Appel>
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
