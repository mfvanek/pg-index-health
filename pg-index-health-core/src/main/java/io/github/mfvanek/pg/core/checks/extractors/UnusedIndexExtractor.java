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
import io.github.mfvanek.pg.model.index.UnusedIndex;

/**
 * A mapper from raw data to {@link UnusedIndex} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.30.0
 */
public final class UnusedIndexExtractor implements DbRowExtractor<UnusedIndex> {

    private UnusedIndexExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UnusedIndex extractData(final DbRow row) {
        final String tableName = row.getString(TableExtractor.TABLE_NAME);
        final String indexName = row.getString(IndexExtractor.INDEX_NAME);
        final long indexSize = row.getLong(IndexExtractor.INDEX_SIZE);
        final long indexScans = row.getLong("index_scans");
        return UnusedIndex.of(tableName, indexName, indexSize, indexScans);
    }

    /**
     * Creates {@code UnusedIndexExtractor} instance.
     *
     * @return {@code UnusedIndexExtractor} instance
     */
    public static DbRowExtractor<UnusedIndex> of() {
        return new UnusedIndexExtractor();
    }
}
