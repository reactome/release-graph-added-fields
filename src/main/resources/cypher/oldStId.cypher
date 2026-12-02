// graph-importer: the StableIdentifier's oldIdentifier (the REACT_ identifier), left out when empty.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to
OPTIONAL MATCH (n)-[:stableIdentifier]->(s:StableIdentifier)
WITH n, CASE WHEN s.oldIdentifier = '' THEN null ELSE s.oldIdentifier END AS value
WHERE coalesce(n.oldStId <> value, n.oldStId IS NOT NULL OR value IS NOT NULL)
SET n.oldStId = value
