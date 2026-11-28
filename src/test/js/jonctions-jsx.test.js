import assert from 'node:assert/strict';
import { execSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { sansBruit } from './aide/mots-en-dur.js';

const RACINE = resolve(import.meta.dirname, '../../..');

/**
 * Les mots collés aux jonctions JSX.
 *
 * <p>JSX SUPPRIME l'espace blanc qui contient un saut de ligne. Une expression
 * suivie de son texte à la ligne suivante rend donc deux mots collés :
 *
 * <pre>
 *   Combien de personnes sont entrées dans {le(mots.etablissement)}
 *   aujourd'hui, ticket
 * </pre>
 *
 * rend « dans la cliniqueaujourd'hui ». Mesuré en rendu, pas raisonné.
 *
 * <p>Cette classe de défaut n'avait AUCUNE garde, et c'est la plus coûteuse à
 * ne pas garder : les gardes de ce dépôt lisent le source, et le source est
 * juste — c'est le rendu qui ne l'est pas. Sur cinq insertions de lexique dans
 * du texte, quatre portaient `{' '}` et une l'avait oublié.
 */
const SOURCES = () => execSync(
  "grep -rl 'return (' front/src --include='*.jsx'",
  { cwd: RACINE },
).toString().trim().split('\n');

/**
 * Une ligne de TEXTE JSX qui se termine par une expression.
 *
 * <p>Bornée à cette forme, et c'est ce qui fait la garde : de la prose, puis
 * une seule expression, puis la fin de ligne. Écrite d'abord comme « la ligne
 * finit par `}` », elle rendait seize constats sur des accolades de bloc et
 * des attributs de balise — un motif trop large qui tombe ailleurs, deux fois
 * de suite. Le préfixe ne peut porter ni `;`, ni `=`, ni accolade : ce sont
 * les marques du code, pas celles d'une phrase.
 */
const TEXTE_PUIS_EXPRESSION = /^\s*(?<prose>[^{};=<>]*[\p{L}.,:]\s*)\{[^{}]*\}$/u;

describe('les jonctions JSX ne collent pas deux mots', () => {
  it("aucune expression n'est suivie d'un texte à la ligne sans espace", () => {
    const fautes = [];
    for (const chemin of SOURCES()) {
      const net = sansBruit(readFileSync(resolve(RACINE, chemin), 'utf8'));
      net.split('\n').forEach((ligne, i) => {
        const suivante = net.split('\n')[i + 1];
        if (suivante === undefined) return;
        // La ligne finit par une expression fermée, et la suivante commence
        // par du texte. `{' '}`, une balise, une accolade ouvrante ou une
        // fermeture de balise ne collent rien.
        const texte = ligne.trimEnd().match(TEXTE_PUIS_EXPRESSION);
        if (!texte) return;
        // Au moins deux mots de prose avant l'expression : « dans », seul, est
        // aussi bien un nom de variable.
        if (!/\p{Ll}\s+\p{L}/u.test(texte.groups.prose)) return;
        const debut = suivante.trim();
        if (!/^[\p{L}«(]/u.test(debut)) return;
        // Une ligne de code (déclaration, instruction) n'est pas du texte JSX.
        if (/^(const|let|var|return|if|for|while|import|export|\})/.test(debut)) return;
        // Un ATTRIBUT de balise n'est pas du texte rendu : `data-slot="x"`,
        // `className={…}`, `{...props}`. Sans ce filtre la garde rendait huit
        // constats sur les composants d'interface vendorisés, où les attributs
        // s'empilent une par ligne — un motif trop large qui tombe ailleurs.
        if (/^[A-Za-z][\w-]*=/.test(debut) || debut.startsWith('{...')) return;
        fautes.push(`${chemin}:${i + 1} « …${ligne.trim().slice(-40)} ⏎ ${debut.slice(0, 40)}… »`);
      });
    }
    assert.deepEqual(fautes, [],
      `${fautes.length} jonction(s) JSX collent deux mots au rendu`);
  });
});
