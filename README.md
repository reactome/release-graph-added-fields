# release-graph-added-fields

When the release graph database was imported from MySQL, graph-importer added fields to its nodes that are not in
the curated data: worked out from what each node links to. Now that the release database is the graph itself, this step
sets those fields instead.

It should run after every step that changes the data (orthoinference included) and before anything that reads these
fields: diagram-converter, search-indexer, content-service and the other graph-core applications.

## Fields

Each field has one Cypher statement in `src/main/resources/cypher/`, following graph-importer's `ReactomeBatchImporter`:

| Field | On | Value |
|---|---|---|
| `stIdVersion` | any node with a stable identifier | StableIdentifier `identifier` + "." + `identifierVersion` |
| `oldStId` | any node with a stable identifier | StableIdentifier `oldIdentifier`, unless empty |
| `speciesName` | Event, PhysicalEntity (not OtherEntity, ChemicalDrug) | display name of the first `species` |
| `isInDisease` | Event, PhysicalEntity | whether it has a `disease` |
| `isInferred` | Event | whether it has an `inferredFrom` (an incoming `inferredTo`) |
| `referenceType` | EntityWithAccessionedSequence, SimpleEntity | `schemaClass` of its `referenceEntity` |
| `url`, `databaseName` | ReferenceEntity, DatabaseIdentifier, ExternalOntology | ReferenceDatabase `accessUrl` with `###ID###` replaced by the identifier (accession for GO terms, variantIdentifier for isoforms); the ReferenceDatabase's display name |
| `taxId` | Taxon | identifier of the first `crossReference` |
| `orcidId` | Person | identifier of the first `crossReference` |
| `trivial` | ReferenceMolecule | whether its identifier is in `trivialMolecules.txt` (copied from graph-importer) |
| `deletedStId` | DeletedInstance | identifier of its `deletedStableIdentifier` |

Every field is worked out again on each run, set where it differs and removed where there is nothing left to work it
out from, so a second run changes nothing. The exception is `url`, which is only filled in where it is missing:
graph-add-links and the interactors make nodes of these classes with their own url.

Checked against the release 98 graph: `speciesName`, `isInDisease`, `isInferred`, `referenceType`, `taxId` and
`orcidId` agree with graph-importer on every node, and `url` on every node imported from MySQL. That graph has no
StableIdentifier nodes, so `stIdVersion`, `oldStId` and `deletedStId` were checked against the curator graph instead.

Checked against the curator graph after a full orthoinference run (2026-12-02): no rule changes or removes any value
already there (94k `stIdVersion`, 86k `speciesName`, 47k `url`, every `taxId`, `orcidId` and `trivial`); it only fills
in the nodes made through curator-tool-ws -- the 437k inferred Events and PhysicalEntities and 2,345 human ones curated
since the graph was imported. That graph's DeletedInstances have no `deletedStableIdentifier`, so `deletedStId` sets
nothing there.

### Not set here

- `maxDepth` -- graph-core's `MaxDepthConfig` fills it in when any graph-core application starts.
- `category` (ReactionLikeEvent) and `label` (TranslationalModification) -- set by diagram-converter.
- `hasDiagram`, `diagramWidth`, `diagramHeight`, `hasEncapsulatedEvent` -- graph-importer worked these out from MySQL
  PathwayDiagram instances; left until it is decided where pathway diagrams are kept in the graph release.
- `moleculeType` -- declared in graph-core but never set by anything.
- ReferenceEntity `physicalEntity` -- read from the incoming `referenceEntity` relationships, not stored.

## Running

```
mvn package
NEO4J_URI=bolt://localhost:7687 NEO4J_USER=neo4j NEO4J_PASSWORD=... NEO4J_DATABASE=graph.db \
  java -jar target/release-graph-added-fields-jar-with-dependencies.jar [field ...]
```

With no arguments every field is set; otherwise only those named, e.g. `speciesName isInferred`. Nodes are updated in
batches of `BATCH_SIZE` dbIds (default 50000), one transaction each.

Output goes to the console and to `logs/GraphAddedFields-<timestamp>.log` in the directory it is run from; the Jenkins
job archives that log to S3.

The tests run each statement against an in-process Neo4j (neo4j-harness): `mvn test`.
