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
import io.github.mfvanek.pg.model.table.TableSizeAware;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;

/**
 * A deserializer for {@link Table} objects, enabling JSON deserialization into immutable {@code Table} instances.
 *
 * @author Ivan Vakhrushev
 * @since 0.41.0
 */
public class TableDeserializer extends ModelDeserializer<Table> {

    /**
     * Constructs a new instance of {@code TableDeserializer}.
     */
    public TableDeserializer() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Table deserialize(final JsonParser p, final DeserializationContext ctxt) {
        final JsonNode rootNode = ctxt.readTree(p);
        final String tableName = getTableName(ctxt, rootNode);
        final long tableSizeInBytes = getLongField(ctxt, rootNode, TableSizeAware.TABLE_SIZE_IN_BYTES_FIELD);
        return Table.of(tableName, tableSizeInBytes);
    }
}
