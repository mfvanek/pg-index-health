/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.statistics;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.query.SqlQuery;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of the StatisticsMaintenanceOnHost interface, responsible for
 * handling database statistics on a specific PostgreSQL host.
 */
public class StatisticsMaintenanceOnHostImpl implements StatisticsMaintenanceOnHost {

    private static final SqlQuery RESET_STATISTICS = SqlQuery.of("select pg_stat_reset()");
    private static final String STATS_RESET = "stats_reset";
    private static final SqlQuery LAST_STATS_RESET = SqlQuery.of(
        "select " + STATS_RESET + " from pg_stat_database where datname = current_database()");

    /**
     * A connection to a specific host in the cluster.
     */
    private final PgConnection pgConnection;

    /**
     * Constructs a new instance of {@code StatisticsMaintenanceOnHostImpl}
     * that manages database statistics on the host of the given {@link PgConnection}.
     *
     * @param pgConnection the connection to a specific PostgreSQL host; must not be null
     */
    public StatisticsMaintenanceOnHostImpl(final PgConnection pgConnection) {
        this.pgConnection = Objects.requireNonNull(pgConnection, "pgConnection cannot be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PgHost getHost() {
        return pgConnection.getHost();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean resetStatistics() {
        final List<Boolean> result = pgConnection.executeQuery(RESET_STATISTICS, row -> Boolean.TRUE);
        return !result.isEmpty() && result.get(0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<OffsetDateTime> getLastStatsResetTimestamp() {
        final List<Optional<OffsetDateTime>> statsResetTimes = pgConnection.executeQuery(LAST_STATS_RESET,
            row -> Optional.ofNullable(row.getObject(STATS_RESET, OffsetDateTime.class)));
        return statsResetTimes.isEmpty() ? Optional.empty() : statsResetTimes.get(0);
    }
}
