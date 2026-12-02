// graph-importer: the identifier of a Taxon's first crossReference (its NCBI Taxonomy entry), left out when empty.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND n:Taxon
OPTIONAL MATCH (n)-[r:crossReference]->(x)
WITH n, x, r ORDER BY r.order
WITH n, head(collect(x.identifier)) AS identifier
WITH n, CASE WHEN identifier = '' THEN null ELSE identifier END AS value
WHERE coalesce(n.taxId <> value, n.taxId IS NOT NULL OR value IS NOT NULL)
SET n.taxId = value
