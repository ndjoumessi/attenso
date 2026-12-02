/**
 * Une figure de la file du jour, pour la page d'accueil.
 *
 * <p>DESSINÉE, pas capturée. Une capture serait juste dans un thème et fausse
 * dans l'autre — la page suit `prefers-color-scheme` —, ajouterait une requête
 * et du poids sur une page tenue à une seconde, et se périmerait à la première
 * retouche de couleur.
 *
 * <p>La contrepartie d'un dessin, c'est qu'il peut mentir là où une capture ne
 * le peut pas. Ce n'est pas théorique : la première version affichait deux
 * départs alors que la journée de la clinique de démonstration n'en compte
 * aucun. Les onze valeurs sont maintenant tenues par un test.
 *
 * <p>Les rôles sont ceux de `accueil/File.jsx` — ambre pour le prévenu et le
 * motif, `border-accent` pour la rangée appelée. Une figure qui invente ses
 * propres teintes ne montre pas le produit : elle montre un autre écran, et
 * une retouche des jetons ne la suivrait pas.
 *
 * <p>Seul le DESSIN porte `aria-hidden` : lu à voix haute, il annoncerait de
 * vrais patients en attente sur une page commerciale. La légende, elle, est
 * lue — sans elle, la figure n'existe pas pour un lecteur d'écran, et le
 * héros retombe sur le défaut qu'elle corrige.
 */

/**
 * La figure du vétérinaire. Les onze valeurs sont celles de la clinique de
 * démonstration, et un test les tient : un dessin peut mentir là où une
 * capture ne le peut pas.
 */
export const FIGURE_VETERINAIRE = {
  tuiles: [
    ['En salle', '4'],
    ['Partis sans être vus', '0'],
    ['Consultation médiane', '17 min'],
  ],
  lignes: [
    { numero: '7', etat: 'appelé', ton: 'accent', motif: 'Chat stressé en caisse', attente: '13 min' },
    { numero: '8', etat: 'prévenu', ton: 'attention', motif: 'Personne âgée', attente: '11 min' },
    { numero: '9', etat: 'en attente', ton: 'doux', attente: '6 min' },
  ],
};

/**
 * La figure du garage.
 *
 * <p>Mêmes chiffres de file — la démonstration est la même journée — mais les
 * motifs sont ceux d'un atelier : ce qui fait attendre chez un garagiste,
 * c'est un diagnostic à rendre ou un véhicule à restituer, pas un chat en
 * caisse. Transposer mot à mot aurait donné une page qui ne nomme personne.
 */
export const FIGURE_GARAGE = {
  tuiles: [
    ['Au comptoir', '4'],
    ['Partis sans être vus', '0'],
    ['Intervention médiane', '17 min'],
  ],
  lignes: [
    { numero: '7', etat: 'appelé', ton: 'accent', motif: 'Diagnostic à rendre', attente: '13 min' },
    { numero: '8', etat: 'prévenu', ton: 'attention', motif: 'Restitution', attente: '11 min' },
    { numero: '9', etat: 'en attente', ton: 'doux', attente: '6 min' },
  ],
};

/**
 * La figure du contrôle technique.
 *
 * <p>Une TROISIÈME figure et non `FIGURE_GARAGE` réutilisée, parce qu'une
 * figure n'est pas un dessin : c'est une maquette ÉTIQUETÉE, et ses étiquettes
 * sont du vocabulaire. Réutiliser celle du garage livrait « Intervention
 * médiane », « Diagnostic à rendre » et « Restitution » à un contrôleur, sur
 * la page même qui lui promet « Les contre-visites, devant ». La page de vente
 * était honnête, la maquette ne l'était pas.
 *
 * <p>Mêmes chiffres de file que les deux autres — la démonstration est la même
 * journée. Les motifs sont ceux que le produit POSE pour ce métier
 * (`MotifDao.PAR_METIER`) : la contre-visite est l'argument de la page, et
 * 19,3 % des véhicules la subissent d'après le bilan UTAC-OTC.
 */
export const FIGURE_CONTROLE_TECHNIQUE = {
  tuiles: [
    ['Au comptoir', '4'],
    ['Partis sans être vus', '0'],
    ['Contrôle médian', '17 min'],
  ],
  lignes: [
    { numero: '7', etat: 'appelé', ton: 'accent', motif: 'Contre-visite', attente: '13 min' },
    { numero: '8', etat: 'prévenu', ton: 'attention', motif: 'Professionnel', attente: '11 min' },
    { numero: '9', etat: 'en attente', ton: 'doux', attente: '6 min' },
  ],
};

/** Mêmes tons que `ETIQUETTES` de `accueil/File.jsx`. */
const TONS = {
  accent: 'border-accent bg-accent-voile text-accent-texte',
  attention: 'border-attention bg-attention-voile text-attention',
  doux: 'border-bordure-douce text-sur-fond-doux',
};

function Etiquette({ ton, children }) {
  return (
    <span className={`rounded-full border px-2 py-0.5 text-xs font-semibold ${TONS[ton]}`}>
      {children}
    </span>
  );
}

/**
 * @param figure `FIGURE_VETERINAIRE`, `FIGURE_GARAGE` ou `FIGURE_CONTROLE_TECHNIQUE` — la figure est
 *        choisie par la PAGE, parce que chaque vitrine est pré-rendue pour un
 *        métier et n'a aucune donnée à lire.
 * @param legende ce que la figure annonce. La page d'accueil en montre DEUX
 *        côte à côte et les distingue par là — « Chez un vétérinaire », « Chez
 *        un garagiste ». Elle reste une légende et non un titre au-dessus,
 *        pour qu'un lecteur d'écran l'attache à la figure : le dessin porte
 *        `aria-hidden`, et sans légende la figure n'existe pas pour lui.
 */
export function ApercuFile({
  figure = FIGURE_VETERINAIRE,
  legende = "L'écran que votre accueil aura sous les doigts.",
}) {
  const { tuiles, lignes } = figure;
  return (
    <figure className="m-0">
      <div aria-hidden="true"
           className="rounded-[var(--rayon-lg)] border border-bordure-douce bg-surface
                      p-4 shadow-2 sm:p-5">
        <div className="mb-4 grid grid-cols-3 gap-2 sm:gap-3">
          {tuiles.map(([libelle, valeur]) => (
            <div key={libelle}
                 className="rounded-[var(--rayon)] border border-bordure-douce
                            bg-surface-douce px-3 py-2">
              <span className="block text-xs font-medium text-sur-fond-doux">
                {libelle}
              </span>
              <b className="text-xl font-medium tabular-nums tracking-tight sm:text-2xl">
                {valeur}
              </b>
            </div>
          ))}
        </div>

        <ul className="space-y-2">
          {lignes.map((ligne) => (
            <li key={ligne.numero}
                className={`flex flex-wrap items-center gap-2 rounded-[var(--rayon)] border
                            px-3 py-2 ${ligne.ton === 'accent'
                              ? 'border-accent bg-accent-voile'
                              : ligne.ton === 'attention'
                                ? 'border-attention'
                                : 'border-bordure-douce'}`}>
              <b className="w-6 text-lg font-medium tabular-nums tracking-tight">{ligne.numero}</b>
              <Etiquette ton={ligne.ton}>{ligne.etat}</Etiquette>
              {ligne.motif && <Etiquette ton={ligne.ton}>{ligne.motif}</Etiquette>}
              <small className="ml-auto text-xs tabular-nums text-sur-fond-doux">
                {ligne.attente}
              </small>
            </li>
          ))}
        </ul>
      </div>
      <figcaption className="mt-3 text-sm text-sur-fond-doux">{legende}</figcaption>
    </figure>
  );
}
