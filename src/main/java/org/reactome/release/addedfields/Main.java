package org.reactome.release.addedfields;

import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * Sets the fields graph-importer used to add. The connection is read from the environment:
 * NEO4J_URI (default bolt://localhost:7687), NEO4J_USER (default neo4j), NEO4J_PASSWORD, NEO4J_DATABASE (default
 * graph.db) and BATCH_SIZE (dbIds per transaction, default 50000).
 * <p>
 * With no arguments every field is set; otherwise only the fields named, e.g. {@code speciesName isInferred}.
 */
public class Main {

	public static void main(String[] args) {
		String uri = env("NEO4J_URI", "bolt://localhost:7687");
		String user = env("NEO4J_USER", "neo4j");
		String password = env("NEO4J_PASSWORD", "");
		String database = env("NEO4J_DATABASE", "graph.db");
		long batchSize = Long.parseLong(env("BATCH_SIZE", "50000"));

		try (Driver driver = GraphDatabase.driver(uri, AuthTokens.basic(user, password))) {
			new AddedFieldsUpdater(driver, database, batchSize).update(fields(args));
		}
	}

	private static List<AddedField> fields(String[] names) {
		if (names.length == 0) {
			return AddedField.all();
		}
		List<AddedField> fields = new ArrayList<>();
		for (String name : names) {
			fields.add(AddedField.all().stream()
				.filter(field -> field.getFieldName().equals(name))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown field " + name + "; expected one of " +
					AddedField.all().stream().map(AddedField::getFieldName).reduce((a, b) -> a + ", " + b).get())));
		}
		return fields;
	}

	private static String env(String name, String defaultValue) {
		String value = System.getenv(name);
		return value == null || value.isEmpty() ? defaultValue : value;
	}
}
