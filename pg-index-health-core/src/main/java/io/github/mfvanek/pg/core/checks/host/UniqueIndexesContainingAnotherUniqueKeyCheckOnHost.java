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
import io.github.mfvanek.pg.core.checks.extractors.DuplicatedIndexesExtractor;
import io.github.mfvanek.pg.model.index.DuplicatedIndexes;

/**
 * Check for unique indexes whose key columns contain all key columns of another unique index on a specific host.
 * <p>
 * Uniqueness of the smaller key already guarantees uniqueness of any wider set of columns,
 * so the wider unique index does not add any new constraint.
 * Each pair is returned as {@link DuplicatedIndexes}: the first index is the redundant unique index,
 * the second one is the unique key (primary key, unique constraint or unique index) contained in it.
 *
 * @author Ivan Vakhrushev
 * @since 0.60.0
 */
public class UniqueIndexesContainingAnotherUniqueKeyCheckOnHost extends AbstractCheckOnHost<DuplicatedIndexes> {

    /**
     * Constructs a new instance of {@code UniqueIndexesContainingAnotherUniqueKeyCheckOnHost}.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     */
    public UniqueIndexesContainingAnotherUniqueKeyCheckOnHost(final PgConnection pgConnection) {
        super(DuplicatedIndexes.class, pgConnection, Diagnostic.UNIQUE_INDEXES_CONTAINING_ANOTHER_UNIQUE_KEY, DuplicatedIndexesExtractor.of("contained"));
    }
}
