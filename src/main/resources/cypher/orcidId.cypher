// graph-importer: the identifier of a Person's first crossReference (their ORCID entry).
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND n:Person
OPTIONAL MATCH (n)-[r:crossReference]->(x)
WITH n, x, r ORDER BY r.order
WITH n, head(collect(x.identifier)) AS value
WHERE coalesce(n.orcidId <> value, n.orcidId IS NOT NULL OR value IS NOT NULL)
SET n.orcidId = value
