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

import io.github.mfvanek.pg.core.checks.common.ResultSetExtractor;
import io.github.mfvanek.pg.model.index.DuplicatedIndexes;
import io.github.mfvanek.pg.model.index.IndexWithColumns;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * A mapper from raw data to {@link DuplicatedIndexes} model.
 * <p>
 * Each row contains a pair of indexes: the index that can be dropped (default fields)
 * and the index that makes it redundant (fields with the given prefix).
 * </p>
 *
 * @author Ivan Vakhrushev
 * @since 0.30.0
 */
public final class DuplicatedIndexesExtractor implements ResultSetExtractor<DuplicatedIndexes> {

    private final ResultSetExtractor<IndexWithColumns> defaultExtractor;
    private final ResultSetExtractor<IndexWithColumns> prefixedExtractor;

    private DuplicatedIndexesExtractor(final String prefix) {
        this.prefixedExtractor = IndexWithColumnsExtractor.withPrefix(prefix);
        this.defaultExtractor = IndexWithColumnsExtractor.of();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DuplicatedIndexes extractData(final ResultSet resultSet) throws SQLException {
        final IndexWithColumns first = defaultExtractor.extractData(resultSet);
        final IndexWithColumns second = prefixedExtractor.extractData(resultSet);
        return DuplicatedIndexes.of(first, second);
    }

    /**
     * Creates a new {@code DuplicatedIndexesExtractor} with the specified prefix for the fields of the second index.
     *
     * @param prefix the prefix of the fields of the second index; must not be blank
     * @return a {@code DuplicatedIndexesExtractor} configured with the given prefix
     */
    public static ResultSetExtractor<DuplicatedIndexes> of(final String prefix) {
        return new DuplicatedIndexesExtractor(prefix);
    }
}
