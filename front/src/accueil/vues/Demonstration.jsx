import { useState } from 'react';
import { appel } from '../../../../src/main/resources/static/app/attenso.js';
import {
  AIDE, Erreur, Principal,
} from '../../composants/formulaire.jsx';
import { Titre } from '../Sections.jsx';
import { entete } from '../session.js';

/**
 * Le geste qui remet la file de la démonstration à l'heure qu'il est.
 *
 * <p><strong>Le défaut qu'il corrige.</strong> La file semée est datée de
 * l'instant du semis. La tâche de nuit tombe à 3 h 45, hors horaires, où cet
 * instant retombe sur l'ouverture plus la durée de la file — 10 h 35. La file
 * ne bouge plus ensuite : à 16 h, le tableau montre une salle où tout le monde
 * attend depuis six heures. Cliquer juste avant de montrer le tableau la
 * redate.
 *
 * <p><strong>Deux clics, et pas un.</strong> Le geste REMPLACE la file. Le
 * moment où on s'en sert est aussi celui où un prospect regarde l'écran : un
 * clic de travers viderait la salle sous ses yeux, ce qui est exactement ce que
 * ce bouton existe pour éviter. Même motif que « Se déconnecter », qui demande
 * aussi confirmation quand il y a quelque chose à perdre.
 *
 * <p><strong>Pourquoi la page recharge.</strong> Le rejeu écrit en base sans
 * passer par les transitions du produit, donc aucun événement ne part vers le
 * flux : la tablette garderait son ancien tableau. Le cache hors réseau, lui
 * aussi, porte encore l'ancienne file.
 *
 * <p>`titre` : `false` quand le tableau l'enveloppe, dont l'en-tête dit déjà
 * où l'on est.
 */
export function Demonstration({ jeton, titre = true }) {
  const [erreur, setErreur] = useState(null);
  const [arme, setArme] = useState(false);
  const [envoi, setEnvoi] = useState(false);

  async function rejouer() {
    if (!arme) {
      setArme(true);
      setErreur(null);
      return;
    }
    setEnvoi(true);
    setErreur(null);
    try {
      await appel('/api/demonstration/rejouer', {
        method: 'POST', headers: entete(jeton),
      });
      location.reload();
    } catch (echec) {
      setErreur(echec.reseau ? 'Serveur injoignable.' : echec.message);
      setEnvoi(false);
      setArme(false);
    }
  }

  return (
    <>
      {titre && <Titre>La démonstration</Titre>}
      <p className={AIDE}>
        Vide la file et la reconstitue à l'heure qu'il est : une matinée déjà
        entamée, des passages terminés, un en cours. À faire juste avant de
        montrer le tableau — sans quoi la file garde l'heure de la nuit, et les
        attentes affichées se comptent en heures.
      </p>
      {arme && (
        <div className="mt-3">
          <Erreur>
            La file actuelle sera remplacée. Cliquez à nouveau pour la remettre
            à l'heure.
          </Erreur>
        </div>
      )}
      <div className="mt-4">
        <Principal type="button" onClick={rejouer} disabled={envoi}>
          {envoi ? 'Remise à l’heure…' : 'Remettre la file à l’heure'}
        </Principal>
      </div>
      {erreur && <div className="mt-3"><Erreur>{erreur}</Erreur></div>}
    </>
  );
}
