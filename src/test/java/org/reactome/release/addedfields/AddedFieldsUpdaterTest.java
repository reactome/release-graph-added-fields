package org.reactome.release.addedfields;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Session;
import org.neo4j.driver.SessionConfig;
import org.neo4j.driver.Value;
import org.neo4j.harness.Neo4j;
import org.neo4j.harness.Neo4jBuilders;

import java.util.Collections;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Runs each added field's Cypher against an in-process Neo4j holding a few nodes shaped as in the release graph.
 */
class AddedFieldsUpdaterTest {

	private static final String DATABASE = "neo4j";

	private static Neo4j neo4j;
	private static Driver driver;

	@BeforeAll
	static void startNeo4j() {
		neo4j = Neo4jBuilders.newInProcessBuilder().withDisabledServer().build();
		driver = GraphDatabase.driver(neo4j.boltURI(), AuthTokens.none());
	}

	@AfterAll
	static void stopNeo4j() {
		driver.close();
		neo4j.close();
	}

	@BeforeEach
	void emptyDatabase() {
		write("MATCH (n) DETACH DELETE n");
	}

	@Test
	void stIdVersionAndOldStIdComeFromTheStableIdentifier() {
		write("CREATE (:DatabaseObject:Event:ReactionLikeEvent:Reaction {dbId: 1})" +
			"-[:stableIdentifier]->(:DatabaseObject:StableIdentifier {dbId: 2, identifier: 'R-HSA-1', identifierVersion: '3', oldIdentifier: 'REACT_9'})");
		write("CREATE (:DatabaseObject:Event:ReactionLikeEvent:Reaction {dbId: 3})" +
			"-[:stableIdentifier]->(:DatabaseObject:StableIdentifier {dbId: 4, identifier: 'R-HSA-3', identifierVersion: '1', oldIdentifier: ''})");
		// A stale value with nothing left to work it out from is removed.
		write("CREATE (:DatabaseObject:Pathway {dbId: 5, stIdVersion: 'R-HSA-5.1', oldStId: 'REACT_5'})");

		update(AddedField.STID_VERSION, AddedField.OLD_STID);

		assertThat(property(1, "stIdVersion").asString(), is("R-HSA-1.3"));
		assertThat(property(1, "oldStId").asString(), is("REACT_9"));
		assertThat(property(3, "stIdVersion").asString(), is("R-HSA-3.1"));
		assertThat(property(3, "oldStId").isNull(), is(true));
		assertThat(property(5, "stIdVersion").isNull(), is(true));
		assertThat(property(5, "oldStId").isNull(), is(true));
		assertThat(property(2, "stIdVersion").isNull(), is(true));
	}

	@Test
	void speciesNameIsTheFirstSpecies() {
		write("CREATE (human:DatabaseObject:Taxon:Species {dbId: 10, displayName: 'Homo sapiens'})," +
			" (mouse:DatabaseObject:Taxon:Species {dbId: 11, displayName: 'Mus musculus'})," +
			" (r:DatabaseObject:Event:ReactionLikeEvent:Reaction {dbId: 1})," +
			" (r)-[:species {order: 1}]->(mouse), (r)-[:species {order: 0}]->(human)," +
			" (e:DatabaseObject:PhysicalEntity:GenomeEncodedEntity:EntityWithAccessionedSequence {dbId: 2})," +
			" (e)-[:species {order: 0}]->(mouse)," +
			" (o:DatabaseObject:PhysicalEntity:OtherEntity {dbId: 3}), (o)-[:species {order: 0}]->(human)," +
			" (:DatabaseObject:PhysicalEntity:Complex {dbId: 4, speciesName: 'Homo sapiens'})");

		update(AddedField.SPECIES_NAME);

		assertThat(property(1, "speciesName").asString(), is("Homo sapiens"));
		assertThat(property(2, "speciesName").asString(), is("Mus musculus"));
		assertThat(property(3, "speciesName").isNull(), is(true));
		assertThat(property(4, "speciesName").isNull(), is(true));
	}

	@Test
	void isInDiseaseAndIsInferredComeFromTheDiseaseAndInferredFrom() {
		write("CREATE (disease:DatabaseObject:ExternalOntology:Disease {dbId: 10})," +
			" (human:DatabaseObject:Event:ReactionLikeEvent:Reaction {dbId: 1})," +
			" (mouse:DatabaseObject:Event:ReactionLikeEvent:Reaction {dbId: 2})," +
			" (human)-[:inferredTo]->(mouse), (human)-[:disease]->(disease)," +
			" (e:DatabaseObject:PhysicalEntity:Complex {dbId: 3}), (e)-[:disease]->(disease)," +
			" (:DatabaseObject:PhysicalEntity:Complex {dbId: 4, isInDisease: true})");

		update(AddedField.IS_IN_DISEASE, AddedField.IS_INFERRED);

		assertThat(property(1, "isInDisease").asBoolean(), is(true));
		assertThat(property(1, "isInferred").asBoolean(), is(false));
		assertThat(property(2, "isInDisease").asBoolean(), is(false));
		assertThat(property(2, "isInferred").asBoolean(), is(true));
		assertThat(property(3, "isInDisease").asBoolean(), is(true));
		assertThat(property(3, "isInferred").isNull(), is(true));
		assertThat(property(4, "isInDisease").asBoolean(), is(false));
	}

	@Test
	void referenceTypeIsTheClassOfTheReferenceEntity() {
		write("CREATE (e:DatabaseObject:PhysicalEntity:GenomeEncodedEntity:EntityWithAccessionedSequence {dbId: 1})" +
			"-[:referenceEntity]->(:DatabaseObject:ReferenceEntity:ReferenceSequence:ReferenceGeneProduct {dbId: 2, schemaClass: 'ReferenceGeneProduct'})," +
			" (s:DatabaseObject:PhysicalEntity:SimpleEntity {dbId: 3})" +
			"-[:referenceEntity]->(:DatabaseObject:ReferenceEntity:ReferenceMolecule {dbId: 4, schemaClass: 'ReferenceMolecule'})");

		update(AddedField.REFERENCE_TYPE);

		assertThat(property(1, "referenceType").asString(), is("ReferenceGeneProduct"));
		assertThat(property(3, "referenceType").asString(), is("ReferenceMolecule"));
	}

	@Test
	void urlIsTheAccessUrlWithTheIdentifierAndIsOnlyFilledInWhereMissing() {
		write("CREATE (uniprot:DatabaseObject:ReferenceDatabase {dbId: 10, displayName: 'UniProt', accessUrl: 'https://www.uniprot.org/uniprotkb/###ID###/entry'})," +
			" (go:DatabaseObject:ReferenceDatabase {dbId: 11, displayName: 'GO', accessUrl: 'https://www.ebi.ac.uk/QuickGO/term/GO:###ID###'})," +
			" (noUrl:DatabaseObject:ReferenceDatabase {dbId: 12, displayName: 'No url'})," +
			" (:DatabaseObject:ReferenceEntity:ReferenceSequence:ReferenceGeneProduct {dbId: 1, identifier: 'P12345'})-[:referenceDatabase]->(uniprot)," +
			" (:DatabaseObject:ReferenceEntity:ReferenceSequence:ReferenceGeneProduct:ReferenceIsoform {dbId: 2, identifier: 'P12345', variantIdentifier: 'P12345-2'})-[:referenceDatabase]->(uniprot)," +
			" (:DatabaseObject:ExternalOntology:GO_Term:GO_BiologicalProcess {dbId: 3, accession: '0006096'})-[:referenceDatabase]->(go)," +
			" (:DatabaseObject:DatabaseIdentifier {dbId: 4, identifier: 'Q1', url: 'https://example.org/Q1', databaseName: 'Example'})-[:referenceDatabase]->(uniprot)," +
			" (:DatabaseObject:DatabaseIdentifier {dbId: 5, identifier: 'X1'})-[:referenceDatabase]->(noUrl)");

		Map<AddedField, Long> propertiesSet = update(AddedField.URL);

		assertThat(property(1, "url").asString(), is("https://www.uniprot.org/uniprotkb/P12345/entry"));
		assertThat(property(1, "databaseName").asString(), is("UniProt"));
		assertThat(property(2, "url").asString(), is("https://www.uniprot.org/uniprotkb/P12345-2/entry"));
		assertThat(property(3, "url").asString(), is("https://www.ebi.ac.uk/QuickGO/term/GO:0006096"));
		assertThat(property(3, "databaseName").asString(), is("GO"));
		// Set by another step, so left as it is.
		assertThat(property(4, "url").asString(), is("https://example.org/Q1"));
		assertThat(property(4, "databaseName").asString(), is("Example"));
		assertThat(property(5, "url").isNull(), is(true));
		assertThat(property(5, "databaseName").isNull(), is(true));
		assertThat(propertiesSet.get(AddedField.URL), is(6L));
	}

	@Test
	void taxIdAndOrcidIdAreTheFirstCrossReference() {
		write("CREATE (s:DatabaseObject:Taxon:Species {dbId: 1})," +
			" (s)-[:crossReference {order: 0}]->(:DatabaseObject:DatabaseIdentifier {dbId: 10, identifier: '9606'})," +
			" (s)-[:crossReference {order: 1}]->(:DatabaseObject:DatabaseIdentifier {dbId: 11, identifier: '0000'})," +
			" (p:DatabaseObject:Person {dbId: 2})," +
			" (p)-[:crossReference {order: 0}]->(:DatabaseObject:DatabaseIdentifier {dbId: 12, identifier: '0000-0001-2345-6789'})," +
			" (:DatabaseObject:Taxon {dbId: 3, taxId: '1'})");

		update(AddedField.TAX_ID, AddedField.ORCID_ID);

		assertThat(property(1, "taxId").asString(), is("9606"));
		assertThat(property(2, "orcidId").asString(), is("0000-0001-2345-6789"));
		assertThat(property(3, "taxId").isNull(), is(true));
	}

	@Test
	void trivialMarksTheMoleculesInTheTrivialList() {
		write("CREATE (:DatabaseObject:ReferenceEntity:ReferenceMolecule {dbId: 1, identifier: '15377'})," + // H2O
			" (:DatabaseObject:ReferenceEntity:ReferenceMolecule {dbId: 2, identifier: '17234'})," +
			" (:DatabaseObject:ReferenceEntity:ReferenceMolecule {dbId: 3})");

		update(AddedField.TRIVIAL);

		assertThat(property(1, "trivial").asBoolean(), is(true));
		assertThat(property(2, "trivial").asBoolean(), is(false));
		assertThat(property(3, "trivial").asBoolean(), is(false));
	}

	@Test
	void deletedStIdComesFromTheDeletedStableIdentifier() {
		write("CREATE (:DatabaseObject:DeletedInstance {dbId: 1})" +
			"-[:deletedStableIdentifier]->(:DatabaseObject:StableIdentifier {dbId: 2, identifier: 'R-HSA-2'})");

		update(AddedField.DELETED_STID);

		assertThat(property(1, "deletedStId").asString(), is("R-HSA-2"));
	}

	@Test
	void nodesInEveryBatchAreUpdated() {
		write("UNWIND [5, 15, 25, 35] AS dbId CREATE (:DatabaseObject:Event:Pathway {dbId: dbId})");

		new AddedFieldsUpdater(driver, DATABASE, 10).update(Collections.singletonList(AddedField.IS_INFERRED));

		for (long dbId : new long[]{5, 15, 25, 35}) {
			assertThat("isInferred of " + dbId, property(dbId, "isInferred").asBoolean(), is(false));
		}
	}

	@Test
	void aSecondRunSetsNothing() {
		write("CREATE (human:DatabaseObject:Taxon:Species {dbId: 10, displayName: 'Homo sapiens'})," +
			" (r:DatabaseObject:Event:ReactionLikeEvent:Reaction {dbId: 1}), (r)-[:species {order: 0}]->(human)," +
			" (r)-[:stableIdentifier]->(:DatabaseObject:StableIdentifier {dbId: 2, identifier: 'R-HSA-1', identifierVersion: '1'})," +
			" (:DatabaseObject:ReferenceEntity:ReferenceMolecule {dbId: 3, identifier: '15377'})");
		AddedFieldsUpdater updater = new AddedFieldsUpdater(driver, DATABASE, 100);
		updater.updateAll();

		Map<AddedField, Long> propertiesSet = updater.updateAll();

		assertThat(propertiesSet.values(), everyItem(is(0L)));
	}

	@Test
	void emptyDatabaseIsLeftAlone() {
		assertThat(new AddedFieldsUpdater(driver, DATABASE, 100).updateAll(), is(anEmptyMap()));
	}

	// ---- Helpers ------------------------------------------------------------------------------------------------

	private Map<AddedField, Long> update(AddedField... fields) {
		return new AddedFieldsUpdater(driver, DATABASE, 100).update(java.util.Arrays.asList(fields));
	}

	private void write(String cypher) {
		try (Session session = driver.session(SessionConfig.forDatabase(DATABASE))) {
			session.writeTransaction(tx -> tx.run(cypher).consume());
		}
	}

	private Value property(long dbId, String name) {
		try (Session session = driver.session(SessionConfig.forDatabase(DATABASE))) {
			return session.readTransaction(tx -> tx.run(
				"MATCH (n:DatabaseObject {dbId: $dbId}) RETURN n[$name] AS value",
				Map.of("dbId", dbId, "name", name)).single().get("value"));
		}
	}
}
