/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.health.checks.management;

import io.github.mfvanek.pg.core.statistics.StatisticsAware;
import io.github.mfvanek.pg.core.statistics.StatisticsMaintenanceOnHost;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Manages database statistics on all hosts in the cluster.
 * <p>
 * Allows resetting statistics and retrieving the time of their last reset.
 */
public interface DatabaseManagement extends StatisticsAware {

    /**
     * Resets all statistics counters on all hosts in the cluster to zero.
     * <p>
     * It is safe to run this method on a production database:
     * it only resets the counters without any impact on performance.
     *
     * @return true if the operation is successful
     * @see StatisticsMaintenanceOnHost
     */
    @Override
    boolean resetStatistics();

    /**
     * Retrieves the time at which database statistics were last reset on the primary host.
     *
     * @return {@code Optional} of null or time at which database statistics were last reset
     */
    @Override
    Optional<OffsetDateTime> getLastStatsResetTimestamp();
}
