/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.jackson2.column;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonNode;
import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.column.ColumnNameAware;
import io.github.mfvanek.pg.model.jackson2.common.ModelDeserializer;

import java.io.IOException;

/**
 * A deserializer for {@link Column} objects, enabling JSON deserialization into immutable {@code Column} instances.
 *
 * @author Ivan Vakhrushev
 * @since 0.20.3
 */
public class ColumnDeserializer extends ModelDeserializer<Column> {

    /**
     * Constructs a new instance of {@code ColumnDeserializer}.
     */
    public ColumnDeserializer() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Column deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
        final JsonNode rootNode = p.getCodec().readTree(p);
        final String tableName = getTableName(ctxt, rootNode);
        final String columnName = getStringField(ctxt, rootNode, ColumnNameAware.COLUMN_NAME_FIELD);
        final boolean notNull = getBooleanField(ctxt, rootNode, ColumnNameAware.NOT_NULL_FIELD);
        final String columnType = getStringField(ctxt, rootNode, ColumnNameAware.COLUMN_TYPE_FIELD);
        return Column.of(tableName, columnName, notNull, columnType);
    }
}
