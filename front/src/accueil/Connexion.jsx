import { Eye, EyeOff } from 'lucide-react';
import { useState } from 'react';
import { appel } from '../../../src/main/resources/static/app/attenso.js';
import { vider as viderJournal } from '../../../src/main/resources/static/app/journal.js';
import {
  doitOublierLeJournal,
} from '../../../src/main/resources/static/app/vue-file.js';
import { BandeLegale, Retour } from '../composants/chrome.jsx';
import {
  AIDE, ANNEAU, CHAMP, ETIQUETTE, Erreur, Info, PRESSE, Principal,
} from '../composants/formulaire.jsx';
import {
  CLE_CLINIQUE, CLE_JETON, CLE_METIER, CLE_SLUG,
  memoireDeConnexion, oublierLaConnexion, retenirLaConnexion,
} from './session.js';
import { MOTS_NEUTRES, le, vitrineDuMetier } from '../composants/lexique.js';

export function Connexion({ surConnexion }) {
  const [erreur, setErreur] = useState(null);
  const [oubliEnvoye, setOubliEnvoye] = useState(false);
  const [envoi, setEnvoi] = useState(false);
  const [mdpVisible, setMdpVisible] = useState(false);
  // Lu au PREMIER rendu, sans effet ni scintillement : `accueil.html` n'est
  // pas pré-rendu — voir la liste `PAGES` de `prerender.mjs`. Une page
  // pré-rendue ne pourrait pas, et devrait passer par un effet.
  const [memoire] = useState(memoireDeConnexion);
  const [seSouvenir, setSeSouvenir] = useState(memoire !== null);

  async function entrer(evenement) {
    evenement.preventDefault();
    const f = evenement.currentTarget;
    setEnvoi(true);
    setErreur(null);
    try {
      const reponse = await appel('/api/connexion', {
        method: 'POST',
        body: JSON.stringify({
          slug: f.slug.value.trim(),
          email: f.email.value.trim(),
          motDePasse: f.mdp.value,
        }),
      });
      // Clinique différente : on ne garde ni le tableau ni les gestes en
      // attente de la précédente. Les laisser montrerait la file de l'une à
      // l'autre sur la même tablette, et rejouerait les gestes de la première
      // avec le jeton de la seconde.
      if (doitOublierLeJournal(localStorage.getItem(CLE_SLUG), reponse.slug)) {
        await viderJournal();
      }
      localStorage.setItem(CLE_JETON, reponse.jeton);
      localStorage.setItem(CLE_SLUG, reponse.slug);
      localStorage.setItem(CLE_CLINIQUE, reponse.clinique);
      // Le métier est rangé ICI, et pas seulement lu de `/api/compte` : le
      // tableau s'affiche avant d'avoir réussi un appel.
      localStorage.setItem(CLE_METIER, reponse.metier);
      // Au SUCCÈS seulement, et le slug tel que le SERVEUR l'orthographie :
      // retenir ce qui a été tapé reproposerait chaque matin une casse ou une
      // espace que la connexion a corrigée.
      if (seSouvenir) {
        retenirLaConnexion(reponse.slug, f.email.value.trim().toLowerCase());
      } else {
        oublierLaConnexion();
      }
      // Le mot de passe quitte la mémoire de la page dès qu'il est parti.
      f.mdp.value = '';
      surConnexion(reponse.jeton);
    } catch (echec) {
      setErreur(echec.reseau ? 'Serveur injoignable.' : echec.message);
      setEnvoi(false);
    }
  }

  async function oublier(formulaire) {
    const slug = formulaire.slug.value.trim();
    const email = formulaire.email.value.trim();
    if (!slug || !email) {
      setErreur(`Indiquez ${le(MOTS_NEUTRES.etablissement)} et votre adresse, `
        + 'puis redemandez le lien.');
      return;
    }
    try {
      await appel('/api/connexion/oubli', {
        method: 'POST',
        body: JSON.stringify({ slug, email }),
      });
    } catch { /* la réponse est la même dans tous les cas, voir ci-dessous */ }
    setOubliEnvoye(true);
  }

  return (
    // `min-h-dvh` et non `min-h-screen` : sur mobile, `100vh` compte la barre
    // d'adresse qui se rétracte, et la mise en page saute au défilement.
    //
    // Centré sans condition. J'avais d'abord réservé le centrage aux écrans
    // larges, par crainte qu'un téléphone en paysage ne voie le haut de la
    // carte rogné. Mesuré à 844 × 390 : la carte commence à +40 px, la page
    // défile, le haut reste atteignable — quand le contenu dépasse, la rangée
    // de grille grandit et le centrage n'a plus d'effet. La précaution était
    // inutile, et la condition portait d'ailleurs sur la LARGEUR là où le
    // risque venait de la hauteur.
    <main className="grid min-h-dvh place-items-center px-5 py-10">
      {/* `shadow-2` et non une ombre écrite à la main : `jetons.css` n'expose
          que deux niveaux d'élévation, et une valeur en dur ne suit pas la
          compensation du thème sombre — l'alpha y est multiplié par sept,
          faute de quoi l'ombre est invisible sur le fond. */}
      <div className="w-full max-w-md">
        {/* La seule sortie. On arrive ici depuis une vitrine — son en-tête et
            son pied y mènent tous deux — et rien n'en ressortait : qui atterrit
            là sans compte n'avait que le bouton « précédent ».

            Elle ramène à la vitrine DU MÉTIER d'où l'on vient. Elle déposait
            sur le hub : un garagiste perdait son monde en deux clics, sur le
            chemin le plus emprunté d'une page de vente. Cette page-ci n'est pas
            pré-rendue — `/connexion` sert `accueil.html`, une application
            cliente —, donc elle peut lire `location` dès le premier rendu, sans
            l'effet que l'inscription doit employer. */}
        <Retour href={vitrineDuMetier(
          new URLSearchParams(location.search).get('metier'))} />

        <div className="rounded-[var(--rayon-lg)] border border-bordure-douce
                        bg-surface p-6 shadow-2 sm:p-8">
        <h1 className="text-3xl font-bold tracking-tight">Attenso</h1>
        <p className="mt-1 text-sur-fond-doux">Tableau de l'accueil.</p>

        <form onSubmit={entrer} className="mt-8 space-y-5">
        <div>
          <label className={ETIQUETTE} htmlFor="slug">Établissement</label>
          <input id="slug" name="slug" autoComplete="organization" required
                 defaultValue={memoire?.slug ?? ''}
                 aria-describedby="aide-slug" className={CHAMP} />
          {/* « Clinique » seul laissait le choix entre le nom de
              l'établissement et son identifiant — et celui-ci n'est pas
              devinable : il est dérivé du nom, mais tronqué, et parfois
              suffixé d'un chiffre en cas de collision.
              L'indice renvoie à l'adresse du QR code parce que c'est la seule
              trace du slug que la clinique a sous les yeux : elle est imprimée
              et posée sur son comptoir. Ce n'est pas un secret, ce QR est
              public. */}
          <p id="aide-slug" className={AIDE}>
            L'identifiant reçu à l'inscription, celui qui figure dans l'adresse
            de votre QR code&nbsp;: <code>/t/votre-identifiant</code>.
          </p>
        </div>
        <div>
          <label className={ETIQUETTE} htmlFor="email">Adresse</label>
          <input id="email" name="email" type="email" autoComplete="username"
                 required defaultValue={memoire?.email ?? ''} className={CHAMP} />
        </div>
        <div>
          <label className={ETIQUETTE} htmlFor="mdp">Mot de passe</label>
          {/* On tape ce mot de passe debout, sur une tablette, avec un clavier
              tactile qui n'affiche pas toujours la dernière lettre. Sans l'oeil,
              la faute de frappe ne se voit qu'au refus — et le compteur n'en
              laisse que dix par quart d'heure.

              `top-2 bottom-0` plutôt que `inset-y-0` : `CHAMP` porte `mt-2`,
              donc la boîte du champ commence 8 px plus bas que l'enveloppe.
              Avec `inset-y-0` le bouton déborde vers le haut, sur l'étiquette. */}
          <div className="relative">
            <input id="mdp" name="mdp" type={mdpVisible ? 'text' : 'password'}
                   autoComplete="current-password" required
                   className={`${CHAMP} pr-14`} />
            <button type="button"
                    onClick={() => setMdpVisible((visible) => !visible)}
                    aria-label={mdpVisible ? 'Masquer le mot de passe'
                      : 'Afficher le mot de passe'}
                    className={`absolute bottom-0 right-0 top-2 flex items-center
                                px-4 text-sur-fond-doux ${PRESSE} ${ANNEAU}`}>
              {mdpVisible
                ? <EyeOff aria-hidden="true" className="size-5" />
                : <Eye aria-hidden="true" className="size-5" />}
            </button>
          </div>
        </div>

        {/* L'établissement et l'adresse, jamais le mot de passe : la session
            dure douze heures, donc le comptoir retape chaque matin trois
            champs dont deux ne changent jamais. Le troisième reste à taper —
            le gestionnaire du navigateur sait le remplir, les attributs
            `autoComplete` sont là pour ça. */}
        <div className="flex items-center gap-3">
          <input id="memoire" name="memoire" type="checkbox"
                 checked={seSouvenir}
                 onChange={(e) => setSeSouvenir(e.currentTarget.checked)}
                 className={`size-5 shrink-0 accent-accent ${ANNEAU}`} />
          <label htmlFor="memoire" className="cible-min flex items-center">
            Se souvenir de cet établissement
          </label>
        </div>

        <Erreur>{erreur}</Erreur>

        <Principal type="submit" disabled={envoi}>
          {envoi ? 'Un instant…' : 'Entrer'}
        </Principal>

        <p>
          <button type="button"
                  onClick={(e) => oublier(e.currentTarget.form)}
                  className={`cible-min text-accent-texte underline ${PRESSE} ${ANNEAU}`}>
            Mot de passe oublié ?
          </button>
        </p>

        {/* Même message qu'il y ait un compte ou non : sinon ce formulaire
            devient un annuaire des cliniques clientes. */}
        {oubliEnvoye && (
          <Info>
            Si un compte correspond à cet établissement et à cette adresse, un lien
            de réinitialisation vient d'être envoyé. Il est valable une heure.
          </Info>
        )}
        </form>
        </div>

        {/* Pour qui atterrit ici sans compte. La vitrine mène à la connexion
            par son en-tête ET son pied ; l'inverse n'existait pas. */}
        <p className="mt-5 text-center text-sm text-sur-fond-doux">
          Pas encore de compte ?{' '}
          {/* `inline-flex` et non un lien en ligne : `cible-min` règle une
              hauteur MINIMALE, qui n'a aucun effet sur un élément en ligne.
              Mesuré avant correction : 17 px de haut. */}
          <a href="/inscription" className={`cible-min inline-flex items-center
                                            font-semibold text-accent-texte
                                            underline underline-offset-2 ${ANNEAU}`}>
            Inscrire mon établissement
          </a>
        </p>

        <BandeLegale />
      </div>
    </main>
  );
}
