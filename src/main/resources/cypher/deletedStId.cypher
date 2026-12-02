// graph-importer: the identifier of a DeletedInstance's deletedStableIdentifier.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND n:DeletedInstance
OPTIONAL MATCH (n)-[:deletedStableIdentifier]->(s)
WITH n, s.identifier AS value
WHERE coalesce(n.deletedStId <> value, n.deletedStId IS NOT NULL OR value IS NOT NULL)
SET n.deletedStId = value
