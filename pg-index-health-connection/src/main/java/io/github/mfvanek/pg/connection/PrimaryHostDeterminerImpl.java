/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection;

import io.github.mfvanek.pg.connection.query.SqlQuery;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Standard implementation of a service that determines if a given database connection is established with a primary host.
 * <p>
 * The query is executed with a timeout of 10 seconds, so a host that does not answer cannot block the check of other hosts for long.
 */
public class PrimaryHostDeterminerImpl implements PrimaryHostDeterminer {

    private static final Logger LOGGER = Logger.getLogger(PrimaryHostDeterminerImpl.class.getName());
    private static final String IS_PRIMARY = "is_primary";
    private static final SqlQuery SQL_QUERY = SqlQuery.of("select not pg_is_in_recovery() as " + IS_PRIMARY);
    private static final Duration QUERY_TIMEOUT = Duration.ofSeconds(10L);

    /**
     * Constructs a new instance of {@code PrimaryHostDeterminerImpl}.
     */
    public PrimaryHostDeterminerImpl() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isPrimary(final PgConnection pgConnection) {
        Objects.requireNonNull(pgConnection, "pgConnection cannot be null");
        LOGGER.fine(() -> String.format(Locale.ROOT, "Executing on host %s query: %s", pgConnection.getHost(), SQL_QUERY.getSql()));

        if (pgConnection.getHost().cannotBePrimary()) {
            return false;
        }

        final List<Boolean> result = pgConnection.executeQuery(SQL_QUERY, Map.of(), row -> row.getBoolean(IS_PRIMARY), QUERY_TIMEOUT);
        final boolean executionResult = result.get(0);
        LOGGER.fine(() -> "Query completed with result " + executionResult);
        return executionResult;
    }
}
