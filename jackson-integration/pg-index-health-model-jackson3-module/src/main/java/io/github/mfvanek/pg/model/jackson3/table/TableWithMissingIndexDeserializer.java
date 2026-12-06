/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.jackson3.table;

import io.github.mfvanek.pg.model.jackson3.common.ModelDeserializer;
import io.github.mfvanek.pg.model.table.Table;
import io.github.mfvanek.pg.model.table.TableWithMissingIndex;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;

/**
 * A deserializer for {@link TableWithMissingIndex} objects, enabling JSON deserialization into immutable {@code TableWithMissingIndex} instances.
 *
 * @author Ivan Vakhrushev
 * @since 0.41.0
 */
public class TableWithMissingIndexDeserializer extends ModelDeserializer<TableWithMissingIndex> {

    /**
     * Constructs a new instance of {@code TableWithMissingIndexDeserializer}.
     */
    public TableWithMissingIndexDeserializer() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TableWithMissingIndex deserialize(final JsonParser p, final DeserializationContext ctxt) {
        final JsonNode rootNode = ctxt.readTree(p);
        final Table table = getTable(rootNode, ctxt);
        final long seqScans = getLongField(ctxt, rootNode, TableWithMissingIndex.SEQ_SCANS_FIELD);
        final long indexScans = getLongField(ctxt, rootNode, TableWithMissingIndex.INDEX_SCANS_FIELD);
        return TableWithMissingIndex.of(table, seqScans, indexScans);
    }
}
