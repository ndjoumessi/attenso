import assert from 'node:assert/strict';
import { readFileSync, readdirSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { sansCommentaires } from './aide/source.js';

const RACINE = resolve(import.meta.dirname, '../../..');

/** Résolu depuis ce fichier, pas depuis le répertoire courant. */
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const FORMULAIRE = 'front/src/composants/formulaire.jsx';

/** Les sources écrits à la main. `ui/` est du shadcn vendorisé : pas à nous. */
function sources(dossier = 'front/src', prefixe = '') {
  const out = [];
  for (const e of readdirSync(resolve(RACINE, dossier), { withFileTypes: true })) {
    if (e.isDirectory()) {
      if (e.name === 'ui') continue;
      out.push(...sources(`${dossier}/${e.name}`, `${prefixe}${e.name}/`));
    }
    else if (/\.jsx?$/.test(e.name)) {
      out.push([`${dossier}/${e.name}`, sansCommentaires(lire(`${dossier}/${e.name}`))]);
    }
  }
  return out;
}

/** Le corps d'un composant, de sa déclaration à la fonction suivante. */
function corps(source, nom) {
  const debut = source.indexOf(`function ${nom}(`);
  assert.ok(debut > 0, `composant ${nom} introuvable`);
  const suite = source.indexOf('\nfunction ', debut + 1);
  return source.slice(debut, suite === -1 ? undefined : suite);
}

describe('les gestionnaires de mots de passe', () => {
  /**
   * Un navigateur n'enregistre un mot de passe que s'il sait À QUEL COMPTE le
   * rattacher. Un formulaire qui ne porte qu'un `new-password`, sans champ
   * `username`, ne déclenche pas l'invite d'enregistrement — ou l'enregistre
   * sous une identité vide.
   *
   * Le champ peut être caché : c'est le motif que le W3C et les éditeurs de
   * navigateurs recommandent pour les formulaires de changement.
   */
  it('le changement de mot de passe porte l\'identifiant du compte', () => {
    const source = sansCommentaires(lire('front/src/accueil.jsx'));
    const mdp = corps(source, 'MotDePasse');
    assert.match(mdp, /autoComplete="username"/,
      'sans champ `username`, le navigateur ne sait pas quel compte mettre à jour');
    assert.match(mdp, /autoComplete="current-password"/);
    assert.match(mdp, /autoComplete="new-password"/);
  });

  /**
   * L'inscription déclarait `email` là où la connexion déclare `username`.
   * Ce sont deux clés différentes pour le même compte : le gestionnaire
   * enregistre sous l'une et ne remplit pas sous l'autre.
   */
  it('inscription et connexion nomment l\'identifiant de la même façon', () => {
    const inscription = sansCommentaires(lire('front/src/inscription.jsx'));
    const connexion = sansCommentaires(lire('front/src/accueil/Connexion.jsx'));
    assert.match(connexion, /autoComplete="username"/);
    assert.match(inscription, /autoComplete="username"/,
      'l\'inscription nomme l\'identifiant autrement que la connexion');
  });
});

/**
 * L'œil qui dévoile le mot de passe, sur TOUS les champs qui en portent un.
 *
 * <p><strong>Ce qui était faux.</strong> Le geste existait — écrit à la main sur
 * l'écran de connexion, avec sa garde, dans `connexion.test.js`. Les QUATRE
 * autres champs de mot de passe du produit n'avaient rien : l'inscription, la
 * réinitialisation, et les deux de « Mon mot de passe ». Ce sont pourtant eux
 * qui en ont le plus besoin : on y tape un mot de passe NEUF de douze
 * caractères minimum, à l'aveugle, et à l'inscription la faute de frappe ne se
 * découvre qu'à la première connexion — quand il est trop tard pour la voir.
 *
 * <p>Signalé par Nelson sur la page des comptes, le 2026-12-02. La garde
 * précédente ne pouvait pas le voir : elle ne lisait qu'un fichier.
 */
describe("l'œil du mot de passe", () => {
  /**
   * La propriété qui compte, et la seule qui couvre l'avenir : il n'y a
   * qu'UNE façon d'écrire un champ de mot de passe dans ce produit. Un
   * cinquième champ ajouté plus tard sans l'œil fait rougir ceci, là où une
   * garde écrite page par page l'aurait laissé passer.
   */
  it("aucun champ de mot de passe n'échappe au composant partagé", () => {
    const bruts = sources()
      .filter(([chemin, source]) => chemin !== FORMULAIRE
        && /type="password"/.test(source))
      .map(([chemin]) => chemin);
    assert.deepEqual(bruts, [],
      'des champs de mot de passe sont écrits à la main, donc sans œil');
    // La morsure : sans elle, la garde serait verte le jour où le composant
    // perdrait son `type="password"` et ne masquerait plus rien.
    assert.match(lire(FORMULAIRE), /type=\{visible \? 'text' : 'password'\}/,
      'le composant partagé ne porte plus de champ de mot de passe');
  });

  /**
   * Masqué PAR DÉFAUT : c'est l'état qu'a la page quand quelqu'un passe
   * derrière le comptoir. Une seule valeur compte, celle de départ.
   */
  it('masque par défaut, et ne se révèle que par un état', () => {
    const source = sansCommentaires(lire(FORMULAIRE));
    assert.match(source, /\[visible, setVisible\] = useState\(false\)/,
      "le mot de passe est visible dès l'ouverture de la page");
  });

  /**
   * `type="button"` n'est pas un détail : dans un `<form>`, un bouton sans type
   * vaut `submit`. L'œil enverrait le formulaire à chaque clic, avec un mot de
   * passe à moitié tapé — et le compteur ne laisse que dix tentatives.
   */
  it('ne soumet pas le formulaire', () => {
    const source = sansCommentaires(lire(FORMULAIRE));
    const oeil = source.slice(source.indexOf('export function ChampMotDePasse'));
    assert.match(oeil, /<button type="button"/,
      'le bouton de révélation soumet le formulaire à chaque clic');
  });

  /**
   * Une icône seule n'a pas de nom, et le nom doit SUIVRE l'état :
   * « Afficher » sur un mot de passe déjà affiché annonce l'inverse de ce qui
   * va se passer.
   */
  it("dit ce qu'il fait, dans les deux états, et nomme son champ", () => {
    const source = sansCommentaires(lire(FORMULAIRE));
    const nom = source.match(/aria-label=\{`([^`]*)`\}/);
    assert.ok(nom, "le bouton n'a aucun nom accessible en gabarit");
    assert.match(nom[1], /Masquer/, "le nom ne couvre pas l'état révélé");
    assert.match(nom[1], /Afficher/, "le nom ne couvre pas l'état masqué");
    assert.match(nom[1], /\$\{nomAccessible\}/,
      'le nom ne désigne pas DE QUEL champ il s\'agit : deux œils d\'une même '
      + 'page seraient indiscernables');
  });

  /**
   * `nomAccessible` n'a pas de valeur par défaut : l'oublier ne casse rien, il
   * rend « Afficher undefined ». Silencieux, donc à garder.
   *
   * <p>« Mon mot de passe » en porte DEUX dans le même formulaire ; leur
   * distinction est garantie ailleurs, par `nom-accessible.test.js`.
   */
  it('chaque champ du produit nomme le sien', () => {
    const sans = [];
    let vus = 0;
    for (const [chemin, source] of sources()) {
      if (chemin === FORMULAIRE) continue;
      for (const m of source.matchAll(/<ChampMotDePasse[\s\S]*?\/>/g)) {
        vus += 1;
        if (!/nomAccessible=/.test(m[0])) {
          sans.push(`${chemin} : ${m[0].replace(/\s+/g, ' ').slice(0, 60)}`);
        }
      }
    }
    assert.deepEqual(sans, [], 'un champ de mot de passe rend « Afficher undefined »');
    // Les cinq du produit : connexion, inscription, réinitialisation, et les
    // deux de « Mon mot de passe ». Sans ce plancher, un composant renommé
    // viderait la garde en la laissant verte.
    assert.ok(vus >= 5, `seulement ${vus} champ(s) de mot de passe examiné(s)`);
  });
});
