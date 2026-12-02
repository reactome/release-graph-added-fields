package org.reactome.release.addedfields;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/**
 * A field graph-importer added to the graph database while importing it from MySQL, and the Cypher statement that now
 * sets it.
 * <p>
 * Each statement covers the nodes whose dbId is in [$from, $to), so that a whole database is updated in batches. It
 * works the field out from what the node links to, and sets it only where that differs from what is stored -- removing
 * it where there is now nothing to work it out from -- so a second run sets nothing. The exception is url, which is
 * only filled in where missing, as other steps set their own (see url.cypher).
 */
public enum AddedField {
	STID_VERSION("stIdVersion"),
	OLD_STID("oldStId"),
	SPECIES_NAME("speciesName"),
	IS_IN_DISEASE("isInDisease"),
	IS_INFERRED("isInferred"),
	REFERENCE_TYPE("referenceType"),
	URL("url"),
	TAX_ID("taxId"),
	ORCID_ID("orcidId"),
	TRIVIAL("trivial"),
	DELETED_STID("deletedStId");

	private final String fieldName;
	private final String cypher;

	AddedField(String fieldName) {
		this.fieldName = fieldName;
		this.cypher = readResource("/cypher/" + fieldName + ".cypher");
	}

	public String getFieldName() {
		return fieldName;
	}

	public String getCypher() {
		return cypher;
	}

	public static List<AddedField> all() {
		return Arrays.asList(values());
	}

	static String readResource(String path) {
		try (InputStream in = AddedField.class.getResourceAsStream(path)) {
			if (in == null) {
				throw new IllegalStateException("Missing resource " + path);
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
