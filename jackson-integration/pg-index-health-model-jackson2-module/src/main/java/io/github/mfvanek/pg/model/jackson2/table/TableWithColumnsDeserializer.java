/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.jackson2.table;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.ObjectCodec;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonNode;
import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.jackson2.common.ModelDeserializer;
import io.github.mfvanek.pg.model.table.Table;
import io.github.mfvanek.pg.model.table.TableWithColumns;

import java.io.IOException;
import java.util.List;

/**
 * A deserializer for {@link TableWithColumns} objects, enabling JSON deserialization into immutable {@code TableWithColumns} instances.
 *
 * @author Ivan Vakhrushev
 * @since 0.20.3
 */
public class TableWithColumnsDeserializer extends ModelDeserializer<TableWithColumns> {

    /**
     * Constructs a new instance of {@code TableWithColumnsDeserializer}.
     */
    public TableWithColumnsDeserializer() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TableWithColumns deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
        final ObjectCodec codec = p.getCodec();
        final JsonNode rootNode = codec.readTree(p);
        final Table table = getTable(codec, rootNode, ctxt);
        final List<Column> columns = getColumns(codec, rootNode, ctxt);
        return TableWithColumns.of(table, columns);
    }
}
