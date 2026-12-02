// graph-importer: whether an Event or PhysicalEntity has a disease.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND (n:Event OR n:PhysicalEntity)
WITH n, exists((n)-[:disease]->()) AS value
WHERE coalesce(n.isInDisease <> value, true)
SET n.isInDisease = value
