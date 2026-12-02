// graph-importer: the class of an EntityWithAccessionedSequence's or SimpleEntity's referenceEntity.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND (n:EntityWithAccessionedSequence OR n:SimpleEntity)
OPTIONAL MATCH (n)-[:referenceEntity]->(re)
WITH n, re.schemaClass AS value
WHERE coalesce(n.referenceType <> value, n.referenceType IS NOT NULL OR value IS NOT NULL)
SET n.referenceType = value
