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
import io.github.mfvanek.pg.model.index.IndexWithBloat;

/**
 * A mapper from raw data to {@link IndexWithBloat} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.30.0
 */
public final class IndexWithBloatExtractor implements DbRowExtractor<IndexWithBloat> {

    /**
     * Represents the column name used to retrieve bloat size from the database result set.
     */
    public static final String BLOAT_SIZE = "bloat_size";
    /**
     * Represents the column name used to retrieve bloat percentage from the database result set.
     */
    public static final String BLOAT_PERCENTAGE = "bloat_percentage";

    private IndexWithBloatExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IndexWithBloat extractData(final DbRow row) {
        final String tableName = row.getString(TableExtractor.TABLE_NAME);
        final String indexName = row.getString(IndexExtractor.INDEX_NAME);
        final long indexSize = row.getLong(IndexExtractor.INDEX_SIZE);
        final long bloatSize = row.getLong(BLOAT_SIZE);
        final double bloatPercentage = row.getDouble(BLOAT_PERCENTAGE);
        return IndexWithBloat.of(tableName, indexName, indexSize, bloatSize, bloatPercentage);
    }

    /**
     * Creates {@code IndexWithBloatExtractor} instance.
     *
     * @return {@code IndexWithBloatExtractor} instance
     */
    public static DbRowExtractor<IndexWithBloat> of() {
        return new IndexWithBloatExtractor();
    }
}
