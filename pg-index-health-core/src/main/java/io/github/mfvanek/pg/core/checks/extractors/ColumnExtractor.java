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
import io.github.mfvanek.pg.model.column.Column;

/**
 * A mapper from raw data to {@link Column} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.6.1
 */
public final class ColumnExtractor implements DbRowExtractor<Column> {

    /**
     * The name of the result set column that contains the column type.
     *
     * @since 0.60.0
     */
    public static final String COLUMN_TYPE = "column_type";

    private ColumnExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Column extractData(final DbRow row) {
        final String tableName = row.getString(TableExtractor.TABLE_NAME);
        final String columnName = row.getString("column_name");
        final boolean columnNotNull = row.getBoolean("column_not_null");
        final String columnType = row.getString(COLUMN_TYPE);
        return Column.of(tableName, columnName, columnNotNull, columnType);
    }

    /**
     * Creates {@code ColumnExtractor} instance.
     *
     * @return {@code ColumnExtractor} instance
     */
    public static DbRowExtractor<Column> of() {
        return new ColumnExtractor();
    }
}
