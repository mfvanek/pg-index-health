/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.checks.extractors;

import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.model.table.Table;

/**
 * A mapper from raw data to {@link Table} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.6.1
 */
public final class TableExtractor implements DbRowExtractor<Table> {

    /**
     * Represents the column name "table_name" in a query result.
     * Used to extract the "table_name" field from query results when mapping to domain models like {@code Table}.
     */
    public static final String TABLE_NAME = "table_name";
    /**
     * Represents the column name "table_size" in a query result.
     * Used to extract the "table_size" field from query results when mapping to domain models such as {@code Table}.
     */
    public static final String TABLE_SIZE = "table_size";

    private TableExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Table extractData(final DbRow row) {
        final String tableName = row.getString(TABLE_NAME);
        final long tableSize = row.getLong(TABLE_SIZE);
        return Table.of(tableName, tableSize);
    }

    /**
     * Creates {@code TableExtractor} instance.
     *
     * @return {@code TableExtractor} instance
     */
    public static DbRowExtractor<Table> of() {
        return new TableExtractor();
    }
}
