// graph-importer: the StableIdentifier's identifier and identifierVersion, e.g. R-HSA-69620.3.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to
OPTIONAL MATCH (n)-[:stableIdentifier]->(s:StableIdentifier)
WITH n, CASE
          WHEN s.identifier IS NULL OR s.identifierVersion IS NULL THEN null
          ELSE s.identifier + '.' + toString(s.identifierVersion)
        END AS value
WHERE coalesce(n.stIdVersion <> value, n.stIdVersion IS NOT NULL OR value IS NOT NULL)
SET n.stIdVersion = value
