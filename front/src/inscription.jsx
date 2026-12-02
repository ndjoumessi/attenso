import { useEffect, useState } from 'react';
import { Retour } from './composants/chrome.jsx';
import { appel } from '../../src/main/resources/static/app/attenso.js';
import { euros } from '../../src/main/resources/static/app/formats.js';
import {
  AIDE, ANNEAU, CHAMP, ChampMotDePasse, ETIQUETTE, PRESSE,
} from './composants/formulaire.jsx';
import { Adresse } from './composants/adresse.jsx';
import { avecMetier, vitrineDuMetier } from './composants/lexique.js';

/**
 * Cette page est NEUTRE, et c'est une décision.
 *
 * <p>Elle est pré-rendue — voir `PAGES` dans `prerender.mjs` — donc son
 * premier rendu ne peut lire aucune donnée, et elle n'interroge aucun
 * locataire : il n'existe pas encore. Lui faire deviner un métier puis le
 * corriger ferait clignoter le titre de la page la plus importante du tunnel
 * d'achat. C'est la VITRINE d'où l'on arrive qui nomme le monde ; le
 * formulaire, lui, parle d'établissement et convient aux deux.
 */
const RETOURS = {
  ok: "Paiement enregistré. Votre établissement s'ouvre dès que notre "
    + 'prestataire nous l\'a confirmé, en général en quelques secondes.',
  abandon: 'Paiement abandonné. Votre établissement est réservé : reprenez '
    + 'quand vous voulez, rien n\'est perdu.',
};

/**
 * Le métier de la vitrine d'où l'on arrive.
 *
 * <p>Lu dans l'URL et AU MOMENT DE L'ENVOI, jamais au rendu : cette page est
 * pré-rendue, et son premier rendu ne doit dépendre d'aucune donnée — pas
 * même de `location`. C'est aussi pourquoi la page reste neutre dans ses
 * mots : le métier ne sert qu'à créer le bon locataire, pas à l'habiller.
 *
 * <p>`null` quand rien n'est dit, ce que le serveur lit comme « vétérinaire ».
 * Une valeur fantaisiste n'est pas filtrée ici : c'est le serveur qui refuse,
 * sinon le filtre ne serait qu'un décor.
 */
function metierDeLaVitrine() {
  if (typeof location === 'undefined') {
    return null;
  }
  return new URLSearchParams(location.search).get('metier');
}

// Les trois primitives viennent de `formulaire.jsx`, et non plus de copies
// locales. `etiquette` et `aide` en étaient des jumelles exactes ; `champ`, lui,
// avait DIVERGÉ : il lui manquait la transition, le renfort de bordure au survol
// et le passage à l'accent au focus. Les champs de l'inscription — la toute
// première page qu'un client remplit — étaient donc les seuls du produit à ne
// rien répondre quand on les survole ou qu'on les active.
const champ = CHAMP;
const etiquette = ETIQUETTE;
const aide = AIDE;

// La copie locale d'`Adresse` — un simple `<code>` — a été retirée le
// 2026-11-26. Ces trois adresses sont celles que la clinique doit EMPORTER, et
// l'une d'elles dit « Gardez-la : elle ne sera plus affichée » : c'est
// exactement le cas pour lequel le composant partagé existe. Elles se
// coupaient en plus au milieu d'un mot, posées en ligne dans un paragraphe.

export function Inscription() {
  const [paliers, setPaliers] = useState([]);
  // `null` tant qu'on ne sait pas : ni formulaire ni refus affichés
  // avant la réponse, sinon la page ment pendant une seconde.
  const [ouverte, setOuverte] = useState(null);
  const [choisi, setChoisi] = useState(null);
  const [retour, setRetour] = useState(null);
  const [erreur, setErreur] = useState(null);
  // La vitrine d'où l'on vient, pour que « ← Attenso » n'y perde pas le
  // métier. Part du hub : la page est PRÉ-RENDUE et ne peut rien lire au
  // premier rendu ; l'effet ci-dessous la corrige après l'hydratation.
  //
  // `retourVitrine` et non `retour` : ce dernier existe déjà deux lignes
  // plus haut et porte le bandeau de paiement. Nommer les deux pareil
  // écrivait un chemin dans le bandeau — attrapé par la construction, pas
  // par une relecture.
  const [retourVitrine, setRetourVitrine] = useState('/');
  // Et le lien « Déjà un compte ? », par le même chemin et pour la même
  // raison. Écrit d'abord en ligne — `avecMetier('/connexion',
  // metierDeLaVitrine())` dans le JSX —, il lisait `location` PENDANT le
  // rendu : la garde du bas l'a arrêté, et l'hydratation aurait divergé sur
  // la page la plus importante du tunnel d'achat.
  const [lienConnexion, setLienConnexion] = useState('/connexion');
  const [envoi, setEnvoi] = useState(false);
  const [resultat, setResultat] = useState(null);

  useEffect(() => {
    // Le retour du prestataire. On ne se fie PAS à ce paramètre pour décider
    // que l'abonnement est actif — seul le webhook signé le fait — mais il
    // faut bien dire quelque chose à qui revient de la page de paiement.
    setRetour(RETOURS[new URLSearchParams(location.search).get('paiement')] ?? null);

    // Les prix viennent du serveur : les recopier ici ferait diverger la page
    // de la facture dès le premier changement de tarif.
    // Le métier voyage avec la demande : les libellés du formulaire doivent
    // être ceux que la vitrine vient d'annoncer. Dans un effet, donc après
    // l'hydratation — lire `location` pendant le rendu la ferait diverger.
    const metier = metierDeLaVitrine();
    // La destination est décidée par le lexique, pas ici : `vitrineDuMetier`
    // ne rend que le hub ou la page d'un métier connu, et `lexique.test.js`
    // le vérifie sur l'ORIGINE résolue. Écrit en ligne, le contrôle n'était
    // gardé que par la présence d'un jeton dans ce fichier — une ligne
    // ajoutée au-dessus rouvrait la redirection ouverte, suite verte.
    setRetourVitrine(vitrineDuMetier(metier));
    setLienConnexion(avecMetier('/connexion', metier));
    appel(`/api/inscription/paliers${metier ? `?metier=${encodeURIComponent(metier)}` : ''}`)
      .then((reponse) => {
        const liste = reponse.paliers ?? [];
        setPaliers(liste);
        setOuverte(reponse.ouverte === true);
        // Le premier palier est coché par défaut, et c'est délibéré : avec la
        // grille actuelle, rester au plus petit et payer le dépassement
        // revient moins cher que le palier du milieu à tous les volumes.
        // Présélectionner le plus cher serait vendre contre l'intérêt du
        // client.
        if (liste.length > 0) setChoisi(liste[0].nom);
      })
      .catch(() => setErreur('Formules indisponibles : réessayez dans un instant.'));
  }, []);

  async function soumettre(evenement) {
    evenement.preventDefault();
    const formulaire = evenement.currentTarget;
    setEnvoi(true);
    setErreur(null);
    try {
      const reponse = await appel('/api/inscription', {
        method: 'POST',
        body: JSON.stringify({
          nom: formulaire.nom.value.trim(),
          email: formulaire.email.value.trim(),
          motDePasse: formulaire.motDePasse.value,
          palier: choisi,
          avecEcran: formulaire.avecEcran.checked,
          cgvAcceptees: formulaire.cgvAcceptees.checked,
          metier: metierDeLaVitrine(),
        }),
      });
      // Le mot de passe quitte la mémoire de la page dès qu'il est parti.
      formulaire.motDePasse.value = '';
      setResultat(reponse);
    } catch (echec) {
      setErreur(echec.reseau
        ? 'Serveur injoignable : réessayez dans un instant.'
        : echec.message);
      setEnvoi(false);
    }
  }

  if (resultat) return <Resultat reponse={resultat} />;

  return (
    <main className="mx-auto w-full max-w-lg px-5 py-10">
      {/* La sortie. On arrive ici depuis la vitrine et rien n'en ressortait —
          le même cul-de-sac que la page de connexion avait. */}
      <Retour href={retourVitrine} />
      <h1 className="text-3xl font-bold tracking-tight">Inscrire mon
        établissement</h1>

      {retour && (
        <div role="status"
             className="mt-4 rounded-[var(--rayon)] border border-accent
                        bg-accent-voile px-4 py-3 text-accent-texte">{retour}</div>
      )}

      <p className="mt-3 leading-relaxed text-sur-fond-doux">
        Trois minutes, aucun matériel, aucune installation. Vous repartez avec
        l'adresse du QR code à imprimer et poser au comptoir.
      </p>

      {/* Fermée : on le dit AVANT la saisie. Remplir nom, adresse, mot de
          passe de douze caractères, formule et conditions pour apprendre en
          503 que c'est fermé, c'est faire perdre son temps à quelqu'un qui
          voulait acheter. Les prix restent affichés plus bas : on dit ce
          qu'on vend, même quand on ne peut pas le vendre. */}
      {ouverte === false && (
        <div className="mt-8 rounded-[var(--rayon-lg)] border border-bordure-douce
                        bg-surface-douce p-5">
          <p className="font-semibold">L'inscription en ligne n'est pas encore ouverte.</p>
          <p className="mt-2 text-sur-fond-doux">
            Écrivez-nous et nous installons votre établissement à la main, le
            jour même.
          </p>
          <a href="mailto:contact@attenso.fr"
             className={`cible-min mt-4 inline-flex items-center font-semibold
                        text-accent-texte underline underline-offset-2 ${ANNEAU}`}>
            contact@attenso.fr
          </a>

          {/* Et les prix, EN LECTURE. Ils viennent de la même réponse que
              `ouverte`, donc ils sont là même fermée : les taire faisait
              repartir le prospect avec moins d'information qu'avant d'avoir
              cliqué, alors que la vitrine d'où il vient annonce « à partir de
              69 € ». Pas de boutons radio ici — il n'y a rien à choisir, et
              une case à cocher sans suite est une promesse qu'on ne tient
              pas. Les noms viennent du serveur : un garagiste lit « Atelier »
              là où une clinique lit « Clinique ». */}
          {paliers.length > 0 && (
            <ul className="mt-5 space-y-1 border-t border-bordure-douce pt-4 text-sm">
              {paliers.map((palier) => (
                <li key={palier.nom}>
                  <strong>{palier.nomAffiche}</strong>
                  {' — '}{euros(palier.prixCentimes)}/mois, jusqu'à{' '}
                  {palier.visitesIncluses.toLocaleString('fr-FR')} visites
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {ouverte === true && (
      <form onSubmit={soumettre} className="mt-8 space-y-6">
        <div>
          <label className={etiquette} htmlFor="nom">Nom de l'établissement</label>
          <input id="nom" name="nom" required minLength={2} maxLength={120}
                 autoComplete="organization" placeholder="Le nom de votre enseigne"
                 className={champ} />
        </div>

        <div>
          <label className={etiquette} htmlFor="email">Adresse de connexion</label>
          {/* `username` et non `email` : la connexion déclare `username`, et
              un gestionnaire de mots de passe qui enregistre sous une clé ne
              remplit pas sous l'autre. C'est le même compte, c'est le même nom. */}
          <input id="email" name="email" type="email" required maxLength={200}
                 autoComplete="username" placeholder="accueil@exemple.fr"
                 className={champ} />
        </div>

        <div>
          <label className={etiquette} htmlFor="mdp">Mot de passe</label>
          <ChampMotDePasse id="mdp" name="motDePasse" required minLength={12}
                           nomAccessible="le mot de passe"
                           maxLength={200} autoComplete="new-password"
                           aria-describedby="aide-mdp" />
          <p id="aide-mdp" className={aide}>
            12 caractères au minimum. C'est le seul identifiant de votre
            établissement : notez-le dans votre gestionnaire de mots de passe.
          </p>
        </div>

        <fieldset className="rounded-[var(--rayon-lg)] border border-bordure-douce p-5">
          <legend className="px-2 font-semibold">Votre formule</legend>
          <div className="space-y-2">
            {paliers.map((palier) => (
              <label key={palier.nom}
                     className={`flex cursor-pointer gap-3 rounded-[var(--rayon)]
                       border p-4 transition-colors
                       ${choisi === palier.nom
                         ? 'border-accent bg-accent-voile'
                         : 'border-bordure-douce hover:bg-surface-douce'}`}>
                <input type="radio" name="palier" value={palier.nom}
                       checked={choisi === palier.nom}
                       onChange={() => setChoisi(palier.nom)}
                       className="mt-1 size-5 shrink-0 accent-[var(--accent)]" />
                <span>
                  <strong>{palier.nomAffiche}</strong>
                  {' — '}{euros(palier.prixCentimes)}/mois, jusqu'à{' '}
                  {palier.visitesIncluses.toLocaleString('fr-FR')} visites
                  <span className="block text-sm text-sur-fond-doux">
                    puis {euros(palier.depassementCentimes)} la visite
                  </span>
                </span>
              </label>
            ))}
          </div>
          <p className={aide}>
            La facture suit le nombre de visites, pas le nombre de personnes
            qui travaillent chez vous. SMS inclus. Au-delà du volume, chaque
            visite supplémentaire est facturée au tarif affiché.
          </p>
        </fieldset>

        <label className="flex cible-min cursor-pointer items-center gap-3">
          <input type="checkbox" name="avecEcran"
                 className="size-5 accent-[var(--accent)]" />
          J'ai déjà un écran en salle d'attente
        </label>

        {/* Acceptation explicite, et « required » : une vente à distance sans
            acceptation des conditions est un contrat contestable. Le serveur
            la refuse aussi, car une case HTML se contourne en trois secondes. */}
        <label className="flex cursor-pointer items-start gap-3">
          <input type="checkbox" name="cgvAcceptees" required
                 className="mt-1 size-5 shrink-0 accent-[var(--accent)]" />
          <span>
            J'accepte les{' '}
            <a href="/cgv" target="_blank" rel="noopener"
               className={`text-accent-texte underline ${ANNEAU}`}>conditions générales</a>
            {' '}et la{' '}
            <a href="/confidentialite" target="_blank" rel="noopener"
               className={`text-accent-texte underline ${ANNEAU}`}>politique de confidentialité</a>
          </span>
        </label>

        <details className="text-sm text-sur-fond-doux">
          <summary className="cible-min flex cursor-pointer items-center
                              font-semibold text-sur-fond">
            Vos données et celles de vos clients
          </summary>
          <p className="mt-2 leading-relaxed">
            Vous serez responsable du traitement des données de vos clients.
            Attenso ne collecte d'eux qu'un numéro de mobile et un numéro de
            ticket, effacés le lendemain. Aucune donnée de santé n'est traitée.
          </p>
        </details>

        {erreur && (
          <div role="alert"
               className="rounded-[var(--rayon)] border border-alerte
                          bg-alerte-voile px-4 py-3 text-alerte">{erreur}</div>
        )}

        <button type="submit" disabled={envoi || !choisi}
                className={`w-full cible rounded-[var(--rayon)] bg-accent px-6
                           text-lg font-bold text-sur-accent shadow-1
                           [touch-action:manipulation] disabled:opacity-60
                           hover:brightness-110 active:brightness-95 ${PRESSE} ${ANNEAU}`}>
          {envoi ? 'Un instant…' : 'Créer ma file d’attente'}
        </button>
      </form>
      )}

      {/* « Déjà un compte ? » : l'autre moitié de la sortie. La connexion mène
          ici depuis sa correction ; l'inverse manquait encore. */}
      {/* Le métier voyage ici aussi. Sans lui, un garagiste venu de `/garage`
          qui passe par « Se connecter » retrouve un retour vers le hub : la
          chaîne se brise exactement là où elle vient d'être réparée. L'autre
          `/connexion` de ce fichier, dans l'écran de résultat, reste NU — c'est
          une adresse à noter et à retaper, pas un lien de parcours. */}
      <p className="mt-8 text-center text-sm text-sur-fond-doux">
        Déjà un compte ?{' '}
        <a href={lienConnexion}
           className={`cible-min inline-flex items-center
                                        font-semibold text-accent-texte
                                        underline underline-offset-2 ${ANNEAU}`}>
          Se connecter
        </a>
      </p>
    </main>
  );
}

function Resultat({ reponse }) {
  const base = typeof location === 'undefined' ? '' : location.origin;
  return (
    <main className="mx-auto w-full max-w-lg px-5 py-10">
      <h1 className="text-3xl font-bold tracking-tight">Plus qu'une étape</h1>

      <div role="status"
           className="mt-4 rounded-[var(--rayon)] border border-accent
                      bg-accent-voile px-4 py-3 text-accent-texte">
        Votre établissement est réservé, mais il <strong>n'est pas encore
        ouvert</strong> : l'abonnement se confirme au paiement. Gardez les
        adresses ci-dessous, elles sont déjà les vôtres.
      </div>

      <a href={reponse.urlPaiement}
         className={`mt-6 flex w-full cible items-center justify-center
                    rounded-[var(--rayon)] bg-accent px-6 text-lg font-bold
                    text-sur-accent no-underline shadow-1 hover:brightness-110 ${ANNEAU}`}>
        Payer et ouvrir mon établissement
      </a>
      <p className={aide}>
        Paiement par carte ou prélèvement, sur une page de notre prestataire.
        Nous ne voyons jamais votre numéro de carte. Résiliable à tout moment,
        sans préavis : vous gardez le service jusqu'à la fin de la période payée.
      </p>

      {/* EN PREMIER parmi les choses à garder, et avant les adresses. Le
          serveur rendait déjà ce slug ; la page le jetait, et comme aucun
          courriel de bienvenue n'existe, c'était la SEULE occasion pour la
          clinique de l'apprendre. Elle se retrouvait ensuite devant un champ
          « Établissement » qu'elle n'avait jamais vu nommé.

          Le libellé cité ici DOIT être celui du formulaire de connexion :
          c'est tout l'objet de ce paragraphe. `inscription.test.js` monte la
          garde, parce que deux pages qui divergent sur le nom d'un champ
          reproduisent exactement le défaut que ce bloc répare. */}
      <h2 className="mt-10 text-xl font-bold">Votre identifiant de connexion</h2>
      <p className="mt-2">
        Pour entrer sur votre tableau, le champ «&nbsp;Établissement&nbsp;»
        attend&nbsp;:
      </p>
      <Adresse url={reponse.slug}
               nomAccessible="Copier l'identifiant de connexion" />
      <p className="mt-1 text-sm text-sur-fond-doux">
        Il se retrouve aussi dans l'adresse de votre QR code, ci-dessous.
      </p>

      <h2 className="mt-8 text-xl font-bold">À imprimer et poser au comptoir</h2>
      <p className="mt-2">Le QR code de vos clients pointe vers&nbsp;:</p>
      <Adresse url={base + reponse.urlComptoir}
               nomAccessible="Copier l'adresse du QR du comptoir" />

      {reponse.urlEcran && (
        <>
          <h2 className="mt-8 text-xl font-bold">Votre écran de salle d'attente</h2>
          <p className="mt-2">
            Collez cette adresse dans le navigateur de l'écran, une seule
            fois&nbsp;:
          </p>
          <Adresse url={base + reponse.urlEcran}
                   nomAccessible="Copier l'adresse de l'écran de salle" />
          <p className="mt-1 text-sm text-sur-fond-doux">
            Gardez-la : elle ne sera plus affichée.
          </p>
        </>
      )}

      {/* Le §15 du cahier des charges avait repéré cette collision :
          l'expéditeur au nom de la clinique exige une validation opérateur de
          plusieurs jours, ce qu'aucune inscription en ligne ne peut produire.
          On l'annonce ici plutôt que de laisser découvrir le silence. */}
      <h2 className="mt-8 text-xl font-bold">Avant que les SMS partent</h2>
      <p className="mt-2 leading-relaxed">
        Vos SMS porteront le nom <strong>{reponse.expediteurSmsPropose}</strong>,
        qui doit être déclaré auprès des opérateurs&nbsp;: c'est une formalité de
        quelques jours, sur laquelle nous revenons vers vous.
      </p>
      <p className={aide}>
        En attendant, <strong className="text-sur-fond">tout fonctionne sauf les
        SMS</strong> : la file, l'écran de salle d'attente et la page de suivi
        que vos clients ouvrent depuis le QR code.
      </p>

      {/* « Trois » et non deux : le formulaire de connexion demande
          l'établissement, l'adresse ET le mot de passe. La page promettait
          autrefois les deux derniers seulement, et on arrivait devant un champ
          qu'on ne savait pas remplir. Ce pourquoi se lit ici et dans
          `inscription.test.js` — il n'a jamais eu sa place dans le paragraphe
          lui-même, qui s'adresse à qui vient de payer. */}
      <p className={aide}>
        Une fois le paiement confirmé, votre tableau d'accueil s'ouvre sur{' '}
        <a href="/connexion" className={`text-accent-texte underline ${ANNEAU}`}>/connexion</a>,
        avec <strong className="text-sur-fond">trois</strong> choses&nbsp;:
        l'identifiant ci-dessus, votre adresse et le mot de passe que vous venez
        de choisir.
      </p>
    </main>
  );
}
