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
import io.github.mfvanek.pg.model.table.TableWithMissingIndex;

/**
 * A mapper from raw data to {@link TableWithMissingIndex} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.30.0
 */
public final class TableWithMissingIndexExtractor implements DbRowExtractor<TableWithMissingIndex> {

    private TableWithMissingIndexExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TableWithMissingIndex extractData(final DbRow row) {
        final String tableName = row.getString(TableExtractor.TABLE_NAME);
        final long tableSize = row.getLong(TableExtractor.TABLE_SIZE);
        final long seqScans = row.getLong("seq_scan");
        final long indexScans = row.getLong("idx_scan");
        return TableWithMissingIndex.of(tableName, tableSize, seqScans, indexScans);
    }

    /**
     * Creates {@code TableWithMissingIndexExtractor} instance.
     *
     * @return {@code TableWithMissingIndexExtractor} instance
     */
    public static DbRowExtractor<TableWithMissingIndex> of() {
        return new TableWithMissingIndexExtractor();
    }
}
