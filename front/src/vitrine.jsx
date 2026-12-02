import {
  ApercuFile, FIGURE_CONTROLE_TECHNIQUE, FIGURE_GARAGE, FIGURE_VETERINAIRE,
} from './composants/apercu-file.jsx';
import { BandeLegale } from './composants/chrome.jsx';
import { Marque } from './composants/marque.jsx';
import { Appel, Bande, Colonne, Fleche, Mesure, RYTHME } from './composants/base.jsx';
import {
  ANNEAU, EVITEMENT,
} from './composants/formulaire.jsx';
import { avecMetier } from './composants/lexique.js';

// Les trois tracés et le chrome de la page sont EXPORTÉS : la vitrine garage
// les reprend tels quels. Ce qui se partage, c'est la mise en page et ses
// raisons — longuement commentées ici ; ce qui ne se partage pas, ce sont les
// mots, que chaque vitrine écrit pour son monde.
export const ONDE = 'M3 12h4l3-8 4 16 3-8h4';
export const BULLE = 'M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z';
export const COURBE = 'M3 3v18h18';

export function Icone({ children, chemin }) {
  return (
    <span aria-hidden="true"
          className="inline-flex size-11 shrink-0 items-center justify-center
                     rounded-[var(--rayon)] bg-accent-voile text-accent-texte">
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
        {chemin.map((d) => <path key={d} d={d} />)}
      </svg>
      {children}
    </span>
  );
}

/**
 * Le pont vers l'autre vitrine.
 *
 * <p>Sans lui, `/garage` n'était atteignable qu'en tapant son adresse : rien,
 * nulle part dans le produit, n'y menait. Une seconde vitrine que personne ne
 * trouve ne sert à rien.
 *
 * <p>Dans le HÉROS et non au pied de page, et c'est la même leçon que le lien
 * de connexion a déjà apprise ici : « personne ne cherche dans un pied de page
 * juridique ». Quelqu'un qui lit le titre et comprend que cette page n'est pas
 * pour lui décide en trois secondes ; le pont doit être là où il regarde, pas
 * à deux écrans en dessous.
 *
 * <p>Discret, en revanche : une page de vente qui s'excuse d'exister pour
 * quelqu'un d'autre ne convainc personne. Une ligne, sous les appels à
 * l'action, après que la promesse a été faite.
 */
export function AutreMetier({ href, qui, quoi }) {
  return (
    <p className="mt-4 text-sm text-sur-fond-doux">
      Vous êtes {qui}&nbsp;?{' '}
      <a href={href} className={`cible-min inline-flex items-center
                                 font-semibold text-accent-texte underline
                                 underline-offset-2 ${ANNEAU}`}>
        Attenso existe aussi pour {quoi}
      </a>.
    </p>
  );
}

export function Entete({ metier = null }) {
  return (
    // Le lien de connexion vit ICI, et pas seulement au pied de page. Il y
    // était rangé entre les mentions légales et les CGV, sous le nom « Accès
    // clinique » : personne ne cherche à se connecter dans un pied de page
    // juridique, et un client s'est retrouvé devant une vitrine sans porte.
    <header className="sticky top-0 z-20 border-b border-bordure-douce/70
                       bg-fond/85 backdrop-blur-md">
      <Colonne className="flex h-16 items-center justify-between gap-4">
        <span className="inline-flex items-center gap-2 text-xl font-medium tracking-tight">
          <Marque className="text-accent-texte" />
          Attenso
        </span>
        <Appel href={avecMetier('/connexion', metier)} variante="discret"
               taille="petit">Se connecter</Appel>
      </Colonne>
    </header>
  );
}


export function Etat() {
  return (
    <Bande aria="titre-etat" className="bg-bande-contraste text-sur-bande-contraste">
      <h2 id="titre-etat" className="text-3xl font-medium tracking-tight sm:text-4xl">
        Où en est Attenso
      </h2>
      <Mesure className="mt-6 space-y-4 text-sur-bande-contraste-doux">
        <p className="leading-relaxed">
          Le produit est complet et se vend à l'abonnement. Il est jeune : vous
          ne verrez sur cette page ni logo de client ni témoignage, parce qu'il
          n'y en a pas encore à citer et que les inventer serait fabriquer des
          preuves.
        </p>
        <p className="leading-relaxed">
          Ce que vous pouvez vérifier vous-même, en revanche : l'inscription
          prend trois minutes, le premier mois se résilie en un clic, et le
          tableau compte dès le premier jour les clients repartis sans être vus
          — le chiffre qui dit si l'outil vous sert.
        </p>
      </Mesure>
    </Bande>
  );
}

// Noms, prix et volumes repris du §13, à la lettre. Écrits en dur — une page
// d'accueil n'a pas à attendre une API pour trois nombres qui changent une
// fois l'an — et c'est PrixAfficheTest qui les garde alignés sur l'énumération
// Palier. Il mord sur les trois à la fois.
//
// La mise en avant est sur Comptoir, et non sur la formule du milieu comme le
// veut l'usage : à aucun volume Clinique n'est la moins chère (Comptoir plus
// dépassement la bat partout). Mettre en avant la formule du milieu serait
// vendre contre l'intérêt du client.

export function Pied({ promesse, metier = null }) {
  return (
    <footer className="border-t border-bordure-douce py-12">
      {/* La rangée ne s'ouvre qu'à `lg`, et le bloc de liens ne se comprime
          pas. Mesuré avant de changer quoi que ce soit : à `sm`, les quatre
          liens tombaient dans une colonne de 328 px et s'empilaient sur TROIS
          lignes à 1280 px, QUATRE à 800 px — 200 px de haut pour une rangée
          de pied de page — pendant que la prose en prenait 608 et qu'il
          restait du vide à droite. La prose se replie, elle ; c'est ce qu'une
          prose sait faire et qu'une rangée de liens ne sait pas. */}
      <Colonne className="flex flex-col gap-6 lg:flex-row lg:items-start
                          lg:justify-between">
        <Mesure>
          <p className="text-sm leading-relaxed text-sur-fond-doux">
            {promesse} Les numéros de téléphone servent à prévenir le client le
            jour même, et sont effacés le lendemain.
          </p>
        </Mesure>
        {/* « Se connecter » n'est pas une mention légale : il garde sa
            place, et la bande partagée porte les trois autres. */}
        <div className="flex shrink-0 flex-wrap items-center gap-x-6 gap-y-2
                        text-sm">
          <a href={avecMetier('/connexion', metier)}
             className={`cible-min inline-flex items-center
                                          text-accent-texte underline
                                          underline-offset-2 ${ANNEAU}`}>Se connecter</a>
          <BandeLegale variante="rangee" metier={metier} />
        </div>
      </Colonne>
    </footer>
  );
}


/**
 * Ce fichier ne porte plus que le CHROME du site public — en-tête, pied,
 * section « Où en est Attenso », tracés d'icônes et pont entre les métiers.
 * Les trois pages l'importent.
 *
 * <p>Il n'exporte volontairement AUCUNE page. `vitrine.jsx` importerait
 * sinon `veterinaire.jsx`, qui importe ce chrome : un cycle entre deux
 * modules React, où l'un des deux reçoit `undefined` à l'évaluation et où
 * le pré-rendu échoue sur « Element type is invalid », à trois fichiers de
 * sa cause. Les vitrines de métier importent donc ce chrome, et jamais
 * l'inverse — `prerender.mjs` pointant chaque adresse vers son propre
 * composant depuis que `/` a cessé de servir le contenu vétérinaire.
 */

/**
 * La page d'accueil.
 *
 * <p>Elle ne vend pas un métier : elle montre que le logiciel parle celui de
 * son client, et ouvre deux portes. Chaque métier garde la sienne, qui lui
 * parle à lui seul — une page qui ne nomme personne ne convainc personne.
 *
 * <p><strong>La porte d'abord, la preuve juste dessous.</strong> Les deux
 * appels viennent avant les figures : intercalées entre le titre et eux,
 * celles-ci repoussaient les portes sous la ligne de flottaison sur tous
 * les écrans mesurés. Vient ensuite le même écran montré deux fois — « chez
 * un vétérinaire », « chez un garagiste » — parce que la modularité se
 * montre au lieu de se dire, et qu'aucune phrase ne remplace une capture
 * quand on veut être pris au sérieux.
 *
 * <p>Elle porte UN chiffre et pas la grille : « à partir de 69 € ». Sans
 * lui, quelqu'un qui veut un ordre de grandeur doit d'abord déclarer son
 * métier, sur la question la plus posée d'un outil à 69–239 €. Avec la
 * grille entière, il faudrait tenir une troisième copie des trois paliers —
 * dont celui du milieu change de nom selon le métier.
 *
 * <p>Elle est courte, et c'est délibéré. Un hub qui déroule cinq écrans fait
 * attendre la seule chose qu'on lui demande : la porte vers son monde.
 */
export function Vitrine() {
  return (
    <>
      <a href="#contenu" className={EVITEMENT}>
        Aller au contenu
      </a>
      <Entete />
      <main id="contenu">
        <section className={`relative ${RYTHME}`}>
          <Colonne className="relative">
            <p className="mb-4 text-sm text-sur-fond-doux">
              File d'attente virtuelle pour les métiers à flux libre
            </p>
            <h1 className="text-[2rem] font-medium leading-[1.05] tracking-[-0.02em]
                           sm:text-6xl sm:leading-[1.1]">
              Le même logiciel.
              <span className="block text-sur-fond-doux">Les mots de votre métier.</span>
            </h1>
            <Mesure className="mt-6">
              <p className="text-xl leading-relaxed text-sur-fond-doux">
                Vos clients attendent où ils veulent et reçoivent un SMS quand c'est
                bientôt à eux. Votre accueil garde la main sur l'ordre de passage —
                et chaque écran parle comme on parle chez vous.
              </p>
            </Mesure>

            {/* Trois portes de poids égal : aucune n'est le choix par défaut.
                Elles passent AVANT les figures : intercalées, celles-ci les
                repoussaient à 865 px à 1280x720 — sous le pli — et à 1232 px
                sur un téléphone. Même règle que sur les pages de métier. */}
            <div className="mt-8 flex flex-wrap gap-3">
              <Appel href="/veterinaire">Je suis vétérinaire <Fleche /></Appel>
              <Appel href="/garage">Je suis garagiste <Fleche /></Appel>
              <Appel href="/controle-technique">
                Je suis contrôleur technique <Fleche />
              </Appel>
            </div>
            <p className="mt-4 text-sm text-sur-fond-doux">
              À partir de 69 € par mois, SMS compris. Sans installation, sans
              matériel. Résiliable à tout moment.
            </p>

            {/* La preuve, juste sous les portes. UNE capture du même écran
                PAR MÉTIER : c'est la seule démonstration de modularité qui ne
                demande pas d'être crue sur parole, et il en manquerait une
                si un métier n'y figurait pas — la page qui VEND la modularité
                serait alors la dernière à la montrer.

                Trois colonnes à partir de `lg` et deux à partir de `sm` :
                à trois de front sous 1024 px, les tuiles « Consultation
                médiane / 17 min » se cassaient. */}
            <div className="mt-10 grid gap-6 sm:mt-12 sm:grid-cols-2 lg:grid-cols-3">
              <ApercuFile figure={FIGURE_VETERINAIRE} legende="Chez un vétérinaire" />
              <ApercuFile figure={FIGURE_GARAGE} legende="Chez un garagiste" />
              <ApercuFile figure={FIGURE_CONTROLE_TECHNIQUE}
                          legende="Chez un contrôleur technique" />
            </div>
          </Colonne>
        </section>
        <Etat />
      </main>
      <Pied promesse="Attenso — file d'attente virtuelle pour les métiers à flux libre." />
    </>
  );
}
