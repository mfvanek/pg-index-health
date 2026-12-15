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
import io.github.mfvanek.pg.model.column.ColumnWithSerialType;

/**
 * A mapper from raw data to {@link ColumnWithSerialType} model.
 */
public final class ColumnWithSerialTypeExtractor implements DbRowExtractor<ColumnWithSerialType> {

    private final DbRowExtractor<Column> columnExtractor;

    private ColumnWithSerialTypeExtractor() {
        this.columnExtractor = ColumnExtractor.of();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ColumnWithSerialType extractData(final DbRow row) {
        final Column column = columnExtractor.extractData(row);
        final String sequenceName = row.getString("sequence_name");
        return ColumnWithSerialType.of(column, sequenceName);
    }

    /**
     * Creates {@code ColumnWithSerialTypeExtractor} instance.
     *
     * @return {@code ColumnWithSerialTypeExtractor} instance
     */
    public static DbRowExtractor<ColumnWithSerialType> of() {
        return new ColumnWithSerialTypeExtractor();
    }
}
