// graph-importer: whether an Event has an inferredFrom. In the graph an Event's inferredFrom is an incoming inferredTo;
// in the release 98 graph, isInferred was true for exactly the Events with one.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND n:Event
WITH n, exists((n)<-[:inferredTo]-()) AS value
WHERE coalesce(n.isInferred <> value, true)
SET n.isInferred = value
