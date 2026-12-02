// graph-importer: whether a ReferenceMolecule's identifier is one of the ChEBI identifiers in trivialMolecules.txt.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND n:ReferenceMolecule
WITH n, coalesce(toString(n.identifier) IN $trivialMoleculeIdentifiers, false) AS value
WHERE coalesce(n.trivial <> value, true)
SET n.trivial = value
