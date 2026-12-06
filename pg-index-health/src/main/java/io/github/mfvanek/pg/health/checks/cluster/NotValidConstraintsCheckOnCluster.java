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
import io.github.mfvanek.pg.core.checks.host.NotValidConstraintsCheckOnHost;
import io.github.mfvanek.pg.model.constraint.Constraint;

/**
 * Check for not valid constraints on all hosts in the cluster.
 *
 * @author Blohny
 * @since 0.11.0
 */
public class NotValidConstraintsCheckOnCluster extends AbstractCheckOnCluster<Constraint> {

    /**
     * Constructs a new instance of {@code NotValidConstraintsCheckOnCluster}.
     *
     * @param haPgConnection the high-availability connection to the PostgreSQL cluster; must not be null
     */
    public NotValidConstraintsCheckOnCluster(final HighAvailabilityPgConnection haPgConnection) {
        super(haPgConnection, NotValidConstraintsCheckOnHost::new);
    }
}
