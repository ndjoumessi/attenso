import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

const RACINE = resolve(import.meta.dirname, '../../..');
const lire = (chemin) => readFileSync(resolve(RACINE, chemin), 'utf8');

const COMPOSES = ['compose.yaml', 'compose.deploiement.yaml'];

/**
 * Le volume de PostgreSQL est monté là où l'image l'attend.
 *
 * <p><strong>Pourquoi cette garde existe, et ce que l'oubli a coûté.</strong>
 * Depuis l'image `postgres:18`, `PGDATA` vaut `/var/lib/postgresql/18/docker`
 * et l'image déclare son volume sur `/var/lib/postgresql` — un sous-dossier par
 * version majeure, ce qui rend `pg_upgrade --link` possible sans franchir une
 * frontière de montage. Montée sur `/var/lib/postgresql/data`, l'ancien
 * emplacement, elle **refuse de démarrer**, même sur un volume VIDE :
 * « Counter to that, there appears to be PostgreSQL data in:
 * /var/lib/postgresql/data (unused mount/volume) ».
 *
 * <p>Les deux fichiers ont été passés à `postgres:18` pour s'aligner sur la CI
 * et Railway sans que le montage suive : `compose.deploiement.yaml` le
 * 2026-11-25, `compose.yaml` le 2026-11-28. L'auto-hébergement était donc cassé
 * depuis sept jours et le `docker compose up` du README depuis quatre, sans que
 * rien ne le signale — la CI monte ses bases par Testcontainers, qui pose son
 * propre `PGDATA`, et la production tourne sur le Postgres géré de Railway.
 * Aucun des deux n'exerce ces fichiers.
 *
 * <p>La règle est DÉRIVÉE de la version épinglée, pas recopiée : une image
 * antérieure à 18 veut l'ancien chemin, une 18 ou plus veut le nouveau. Le
 * prochain changement de disposition ne sera pas couvert pour autant — aucune
 * garde ne lit la documentation de l'amont — mais celui-ci ne reviendra pas.
 */
describe('le volume de PostgreSQL', () => {
  it("est monté là où l'image épinglée l'attend", () => {
    for (const fichier of COMPOSES) {
      const source = lire(fichier);

      const image = source.match(/image:\s*postgres:(\d+)/);
      assert.ok(image, `${fichier} n'épingle pas d'image postgres lisible`);
      const majeure = Number(image[1]);

      const montages = [...source.matchAll(/^\s*-\s*[a-z-]+:(\/var\/lib\/postgresql[^\s]*)/gm)]
        .map((m) => m[1]);
      assert.equal(montages.length, 1,
        `${fichier} : ${montages.length} montage(s) de données lu(s), extracteur cassé`);

      const attendu = majeure >= 18 ? '/var/lib/postgresql' : '/var/lib/postgresql/data';
      assert.equal(montages[0], attendu,
        `${fichier} épingle postgres:${majeure} et monte « ${montages[0]} » : `
        + `l'image attend « ${attendu} », et montée ailleurs elle REFUSE de `
        + 'démarrer, même sur un volume vide');
    }
  });
});
