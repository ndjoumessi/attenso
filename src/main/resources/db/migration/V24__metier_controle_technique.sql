-- Un troisième métier : le contrôle technique.
--
-- La contrainte de V23 énumérait les deux métiers connus à l'époque. Elle est
-- remplacée plutôt qu'ajoutée : deux contraintes CHECK sur la même colonne se
-- cumulent par un ET, donc en ajouter une seconde interdirait tout.
--
-- La valeur porte un TIRET et non un souligné, et ce n'est pas cosmétique :
-- `Metier.valeurBase()` la rend ainsi parce que la route d'une vitrine est
-- liée au nom de la constante, et que trois extracteurs de gardes lisent
-- `[a-z-]*`. Voir le javadoc de `Metier.valeurBase()`, qui porte le détail.
--
-- Rien à migrer sur les lignes existantes : tous les locataires en place sont
-- `veterinaire` ou `garage`, que la nouvelle contrainte accepte toujours.
-- Réversible : il suffit de reposer la contrainte de V23 à l'identique, ce
-- qu'une ligne portant déjà `controle-technique` empêcherait — c'est voulu,
-- un retour arrière ne doit pas effacer un locataire en silence.
ALTER TABLE tenant
  DROP CONSTRAINT tenant_metier_connu;

ALTER TABLE tenant
  ADD CONSTRAINT tenant_metier_connu
  CHECK (metier IN ('veterinaire', 'garage', 'controle-technique'));
