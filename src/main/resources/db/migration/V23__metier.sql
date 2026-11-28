-- Le métier du locataire : ce qui décide des mots de l'interface.
--
-- La valeur par défaut n'est pas une commodité de migration. Sans elle, les
-- cliniques installées avant cette colonne se retrouveraient sans métier, et
-- l'interface ne saurait plus quoi leur dire. Le produit est né vétérinaire :
-- c'est la seule valeur par défaut qui ne mente pas sur l'existant.
--
-- La contrainte est en base et non dans le code : une valeur inconnue qui
-- arrive par une route oubliée ou par une main sur un psql ne doit pas
-- produire un locataire dont personne ne sait quoi faire.
ALTER TABLE tenant
  ADD COLUMN metier text NOT NULL DEFAULT 'veterinaire';

ALTER TABLE tenant
  ADD CONSTRAINT tenant_metier_connu CHECK (metier IN ('veterinaire', 'garage'));
