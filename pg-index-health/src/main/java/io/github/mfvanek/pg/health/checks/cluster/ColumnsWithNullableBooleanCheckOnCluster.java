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
import io.github.mfvanek.pg.core.checks.host.ColumnsWithNullableBooleanCheckOnHost;
import io.github.mfvanek.pg.model.column.Column;

/**
 * Check for columns of the {@code boolean} type that allow {@code null} values on all hosts in the cluster.
 *
 * @author Ivan Vakhrushev
 * @since 0.60.0
 */
public class ColumnsWithNullableBooleanCheckOnCluster extends AbstractCheckOnCluster<Column> {

    /**
     * Constructs a new instance of {@code ColumnsWithNullableBooleanCheckOnCluster}.
     *
     * @param haPgConnection the high-availability connection to the PostgreSQL cluster; must not be null
     */
    public ColumnsWithNullableBooleanCheckOnCluster(final HighAvailabilityPgConnection haPgConnection) {
        super(haPgConnection, ColumnsWithNullableBooleanCheckOnHost::new);
    }
}
