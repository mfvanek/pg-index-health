/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.health.checks.cluster;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.core.checks.host.UniqueIndexesContainingAnotherUniqueKeyCheckOnHost;
import io.github.mfvanek.pg.model.index.DuplicatedIndexes;

/**
 * Check for unique indexes whose key columns contain all key columns of another unique index on all hosts in the cluster.
 *
 * @author Ivan Vakhrushev
 * @since 0.60.0
 */
public class UniqueIndexesContainingAnotherUniqueKeyCheckOnCluster extends AbstractCheckOnCluster<DuplicatedIndexes> {

    /**
     * Constructs a new instance of {@code UniqueIndexesContainingAnotherUniqueKeyCheckOnCluster}.
     *
     * @param haPgConnection the high-availability connection to the PostgreSQL cluster; must not be null
     */
    public UniqueIndexesContainingAnotherUniqueKeyCheckOnCluster(final HighAvailabilityPgConnection haPgConnection) {
        super(haPgConnection, UniqueIndexesContainingAnotherUniqueKeyCheckOnHost::new);
    }
}
