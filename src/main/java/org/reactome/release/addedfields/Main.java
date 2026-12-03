package org.reactome.release.addedfields;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Logging;

import java.util.ArrayList;
import java.util.List;

/**
 * Sets the fields graph-importer used to add. The connection is read from the environment:
 * NEO4J_URI (default bolt://localhost:7687), NEO4J_USER (default neo4j), NEO4J_PASSWORD, NEO4J_DATABASE (default
 * graph.db) and BATCH_SIZE (dbIds per transaction, default 50000).
 * <p>
 * With no arguments every field is set; otherwise only the fields named, e.g. {@code speciesName isInferred}.
 * <p>
 * Output is logged to the console and to logs/GraphAddedFields-&lt;timestamp&gt;.log.
 */
public class Main {

	private static final Logger logger = LogManager.getLogger(Main.class);

	public static void main(String[] args) {
		// Everything, errors included, is logged rather than printed, so the log file holds all the console shows.
		try {
			run(args);
		} catch (Throwable e) {
			logger.error("Setting added fields failed", e);
			LogManager.shutdown();
			System.exit(1);
		}
	}

	private static void run(String[] args) {
		String uri = env("NEO4J_URI", "bolt://localhost:7687");
		String user = env("NEO4J_USER", "neo4j");
		String password = env("NEO4J_PASSWORD", "");
		String database = env("NEO4J_DATABASE", "graph.db");
		long batchSize = Long.parseLong(env("BATCH_SIZE", "50000"));
		List<AddedField> fields = fields(args);

		logger.info("Setting added fields on " + database + " at " + uri);
		// The driver's own messages, such as retried transactions, go to the same log through SLF4J.
		Config config = Config.builder().withLogging(Logging.slf4j()).build();
		try (Driver driver = GraphDatabase.driver(uri, AuthTokens.basic(user, password), config)) {
			new AddedFieldsUpdater(driver, database, batchSize).update(fields);
		}
		logger.info("Finished setting added fields");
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
