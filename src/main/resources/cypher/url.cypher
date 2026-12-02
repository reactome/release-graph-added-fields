// graph-importer: the url of a ReferenceEntity, DatabaseIdentifier or ExternalOntology -- its ReferenceDatabase's
// accessUrl with ###ID### replaced by its identifier (accession for GO terms, variantIdentifier for isoforms) -- and,
// with it, databaseName, the ReferenceDatabase's display name.
//
// Unlike the other fields, url is only filled in where it is missing: other steps make nodes of these classes with
// their own url (graph-add-links' DatabaseIdentifiers, the interactors' ReferenceGeneProducts), which this must not
// overwrite. In the release 98 graph every node imported from MySQL had the url this works out.
MATCH (n:DatabaseObject)
WHERE n.dbId >= $from AND n.dbId < $to AND n.url IS NULL
  AND (n:ReferenceEntity OR n:DatabaseIdentifier OR n:ExternalOntology)
MATCH (n)-[:referenceDatabase]->(rd:ReferenceDatabase)
WITH n, rd, CASE
              WHEN n:GO_BiologicalProcess OR n:GO_MolecularFunction OR n:GO_CellularComponent
                THEN coalesce(n.accession, n.identifier)
              WHEN n:ReferenceIsoform THEN n.variantIdentifier
              ELSE n.identifier
            END AS identifier
WHERE rd.accessUrl IS NOT NULL AND identifier IS NOT NULL
SET n.url = replace(rd.accessUrl, '###ID###', toString(identifier)),
    n.databaseName = coalesce(n.databaseName, rd.displayName)
