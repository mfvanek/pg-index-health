/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.checks.host;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.core.checks.common.Diagnostic;
import io.github.mfvanek.pg.core.checks.extractors.IndexWithColumnsExtractor;
import io.github.mfvanek.pg.model.index.IndexWithColumns;

/**
 * Check for unique indexes with nullable columns on a specific host.
 * <p>
 * In PostgreSQL {@code null} is not equal to {@code null}, so a unique index (or a unique constraint)
 * with a nullable key column does not prevent duplicate rows when that column contains {@code null}.
 * Primary keys, indexes declared as {@code nulls not distinct}, columns from the {@code include} clause
 * and nullable columns referenced in the predicate of a partial index are not taken into account.
 * All key columns of the reported index are returned in their original order.
 *
 * @author Ivan Vakhrushev
 * @see <a href="https://www.postgresql.org/docs/current/indexes-unique.html">Unique Indexes</a>
 * @since 0.60.0
 */
public class UniqueIndexesWithNullableColumnsCheckOnHost extends AbstractCheckOnHost<IndexWithColumns> {

    /**
     * Constructs a new instance of {@code UniqueIndexesWithNullableColumnsCheckOnHost}.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     */
    public UniqueIndexesWithNullableColumnsCheckOnHost(final PgConnection pgConnection) {
        super(IndexWithColumns.class, pgConnection, Diagnostic.UNIQUE_INDEXES_WITH_NULLABLE_COLUMNS, IndexWithColumnsExtractor.of());
    }
}
