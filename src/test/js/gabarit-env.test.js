import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const GABARIT = '.env.example';
const PROPRIETES = 'src/main/resources/application.properties';
const COMPOSES = ['compose.yaml', 'compose.deploiement.yaml'];

/** Les clés que le gabarit déclare. */
function duGabarit() {
  const cles = [...lire(GABARIT).matchAll(/^([A-Z][A-Z0-9_]*)=/gm)].map((m) => m[1]);
  assert.ok(cles.length >= 10,
    `${cles.length} clé(s) lue(s) dans ${GABARIT}, extracteur cassé`);
  return [...new Set(cles)];
}

/**
 * Les variables SANS valeur par défaut : `${VAR:}`.
 *
 * <p>Ce sont celles que l'application ne peut pas inventer — une clé d'API, un
 * secret, une mention légale. Les autres, `${VAR:quelque-chose}`, ont un repli
 * qui tient : le gabarit a le droit de les taire plutôt que de lister les six
 * crons et les trois délais SMTP.
 */
function obligatoires() {
  const vars = [...lire(PROPRIETES).matchAll(/\$\{([A-Z][A-Z0-9_]*):\}/g)].map((m) => m[1]);
  assert.ok(vars.length >= 10,
    `${vars.length} variable(s) obligatoire(s) lue(s), extracteur cassé`);
  return [...new Set(vars)];
}

/** Tout ce que quelque chose lit : l'application OU un fichier compose. */
function toutesLues() {
  const sources = [lire(PROPRIETES), ...COMPOSES.map(lire)].join('\n');
  return new Set([...sources.matchAll(/\$\{([A-Z][A-Z0-9_]*)[:}]/g)].map((m) => m[1]));
}

/**
 * Les noms que le compose de déploiement TRANSMET au conteneur applicatif.
 *
 * <p>Borné au service `application` : le service `base` transmet
 * `POSTGRES_DB`, `POSTGRES_USER` et `POSTGRES_PASSWORD` à PostgreSQL, que
 * l'application ne lit évidemment pas. Sans ce bornage la garde les aurait
 * déclarés périmés à tort.
 */
function transmisesAuConteneur() {
  const source = lire('compose.deploiement.yaml');
  const debut = source.indexOf('\n  application:');
  assert.notEqual(debut, -1, 'le service `application` est introuvable');
  const suivant = source.slice(debut + 1).search(/\n {2}[a-z][a-z-]*:/);
  const bloc = suivant === -1 ? source.slice(debut) : source.slice(debut, debut + 1 + suivant);

  const noms = [...bloc.matchAll(/^ {6}([A-Z][A-Z0-9_]*):/gm)].map((m) => m[1]);
  assert.ok(noms.length >= 10,
    `${noms.length} variable(s) transmise(s) lue(s), extracteur cassé`);
  return [...new Set(noms)];
}

/**
 * Le gabarit d'environnement dit la vérité, dans les TROIS sens.
 *
 * <p><strong>Pourquoi cette garde existe.</strong> Relevé le 2026-12-02 :
 * `.env.example` ignorait trois variables obligatoires, dont deux par
 * RENOMMAGE — il déclarait encore `ATTENSO_EDITEUR_DIRECTEUR` et
 * `ATTENSO_EDITEUR_FORME`, que le code avait remplacés par
 * `…_DIRECTEUR_PUBLICATION` et `…_FORME_JURIDIQUE`. Un exploitant qui copie le
 * gabarit pose donc une variable que personne ne lit, et sa page de mentions
 * légales n'a pas de directeur de publication — une obligation légale. Le
 * défaut est silencieux : rien ne refuse de démarrer, la variable est
 * simplement ignorée.
 *
 * <p>La troisième, `BREVO_CLE`, avait été ajoutée la veille sans passer par le
 * gabarit : un déploiement neuf n'enverrait aucun courriel et le gabarit ne
 * dirait pas pourquoi.
 *
 * <p>Les trois sens comptent. Une variable obligatoire absente du gabarit
 * manque à l'exploitant ; une clé du gabarit que plus personne ne lit l'envoie
 * poser quelque chose d'inerte — et c'est la plus traître, parce qu'elle a
 * l'air d'être la bonne.
 *
 * <p>Les fichiers compose sont lus eux aussi : `POSTGRES_PASSWORD` n'apparaît
 * pas dans `application.properties` mais sert bien, en développement local.
 * Sans eux la garde l'aurait déclaré périmé à tort.
 */
describe("le gabarit d'environnement", () => {
  it('déclare toutes les variables sans valeur par défaut', () => {
    const declarees = new Set(duGabarit());
    const manquantes = obligatoires().filter((v) => !declarees.has(v));

    assert.deepEqual(manquantes, [],
      "variable(s) obligatoire(s) absente(s) du gabarit : l'exploitant ne peut "
      + 'pas deviner ce que le produit attend, et rien ne refusera de démarrer');
  });

  it('ne déclare rien que personne ne lit', () => {
    const lues = toutesLues();
    const perimees = duGabarit().filter((v) => !lues.has(v));

    assert.deepEqual(perimees, [],
      "clé(s) du gabarit que ni l'application ni les fichiers compose ne "
      + "lisent : l'exploitant les posera pour rien, en croyant que c'est le "
      + 'bon nom — le plus souvent le signe d\'un renommage non répercuté');
  });

  /**
   * Le troisième sens, et c'est lui qui portait le vrai défaut.
   *
   * <p>`compose.deploiement.yaml` transmettait `ATTENSO_EDITEUR_FORME` et
   * `ATTENSO_EDITEUR_DIRECTEUR` au conteneur — les noms d'AVANT le renommage.
   * L'application lisait `…_FORME_JURIDIQUE` et `…_DIRECTEUR_PUBLICATION`.
   * Quiconque déployait avec ce compose posait donc les deux variables, le
   * compose les transmettait, et l'application n'en voyait aucune : sa page de
   * mentions légales n'avait ni forme juridique ni directeur de publication,
   * ce qui est une obligation légale. Rien ne refusait de démarrer.
   *
   * <p>La production sur Railway n'était pas touchée — elle injecte les
   * variables directement, sous les bons noms. C'est la voie d'auto-hébergement
   * que le dépôt documente qui était cassée, et personne ne l'aurait vu sans
   * comparer les deux fichiers.
   */
  it('transmet au conteneur exactement ce que l\'application lit', () => {
    const lues = new Set(
      [...lire(PROPRIETES).matchAll(/\$\{([A-Z][A-Z0-9_]*)[:}]/g)].map((m) => m[1]));
    const transmises = transmisesAuConteneur();

    const inertes = transmises.filter((v) => !lues.has(v));
    assert.deepEqual(inertes, [],
      "variable(s) transmise(s) au conteneur que l'application ne lit pas : "
      + "l'exploitant les pose, le compose les passe, et elles tombent dans le "
      + 'vide — le plus souvent un renommage non répercuté');

    const oubliees = obligatoires().filter((v) => !transmises.includes(v));
    assert.deepEqual(oubliees, [],
      "variable(s) obligatoire(s) que le compose ne transmet pas : l'exploitant "
      + "a beau la poser dans son .env, elle n'atteint jamais l'application");
  });
});
