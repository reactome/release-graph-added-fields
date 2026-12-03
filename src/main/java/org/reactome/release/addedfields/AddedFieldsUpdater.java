package org.reactome.release.addedfields;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.SessionConfig;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sets each {@link AddedField} on every node of a graph database, in batches of dbIds, one transaction per batch.
 */
public class AddedFieldsUpdater {

	private static final Logger logger = LogManager.getLogger(AddedFieldsUpdater.class);

	private final Driver driver;
	private final String database;
	private final long batchSize;
	private final List<String> trivialMoleculeIdentifiers;

	/**
	 * @param database - the database to update, e.g. graph.db.
	 * @param batchSize - how many dbIds each transaction covers.
	 */
	public AddedFieldsUpdater(Driver driver, String database, long batchSize) {
		this.driver = driver;
		this.database = database;
		this.batchSize = batchSize;
		this.trivialMoleculeIdentifiers = readTrivialMoleculeIdentifiers();
	}

	/**
	 * Sets the given fields.
	 *
	 * @return the number of properties set or removed for each field.
	 */
	public Map<AddedField, Long> update(Collection<AddedField> fields) {
		Map<AddedField, Long> propertiesSet = new LinkedHashMap<>();
		try (Session session = driver.session(SessionConfig.forDatabase(database))) {
			Record range = session.readTransaction(tx ->
				tx.run("MATCH (n:DatabaseObject) RETURN min(n.dbId) AS first, max(n.dbId) AS last").single());
			if (range.get("first").isNull()) {
				logger.warn("No DatabaseObject nodes in " + database + " -- nothing to update");
				return propertiesSet;
			}
			long first = range.get("first").asLong();
			long last = range.get("last").asLong();

			for (AddedField field : fields) {
				logger.info("Setting " + field.getFieldName());
				long count = 0;
				for (long from = first; from <= last; from += batchSize) {
					Map<String, Object> parameters = parameters(from, from + batchSize);
					count += session.writeTransaction(tx ->
						tx.run(field.getCypher(), parameters).consume().counters().propertiesSet());
				}
				logger.info(field.getFieldName() + ": " + count + " properties set or removed");
				propertiesSet.put(field, count);
			}
		}
		return propertiesSet;
	}

	public Map<AddedField, Long> updateAll() {
		return update(AddedField.all());
	}

	private Map<String, Object> parameters(long from, long to) {
		Map<String, Object> parameters = new HashMap<>();
		parameters.put("from", from);
		parameters.put("to", to);
		parameters.put("trivialMoleculeIdentifiers", trivialMoleculeIdentifiers);
		return parameters;
	}

	// The ChEBI identifiers graph-importer marked as trivial: the first column of trivialMolecules.txt, copied from it.
	private static List<String> readTrivialMoleculeIdentifiers() {
		List<String> identifiers = new ArrayList<>();
		for (String line : AddedField.readResource("/trivialMolecules.txt").split("\n")) {
			if (!line.isBlank()) {
				identifiers.add(line.split("\t")[0].trim());
			}
		}
		return identifiers;
	}
}
