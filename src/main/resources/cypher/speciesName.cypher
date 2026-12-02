// graph-importer: the display name of an Event's or PhysicalEntity's first species. OtherEntity and ChemicalDrug are
// skipped, as graph-importer skipped them.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to
  AND (n:Event OR n:PhysicalEntity) AND NOT n:OtherEntity AND NOT n:ChemicalDrug
OPTIONAL MATCH (n)-[r:species]->(s)
WITH n, s, r ORDER BY r.order
WITH n, head(collect(s.displayName)) AS value
WHERE coalesce(n.speciesName <> value, n.speciesName IS NOT NULL OR value IS NOT NULL)
SET n.speciesName = value
