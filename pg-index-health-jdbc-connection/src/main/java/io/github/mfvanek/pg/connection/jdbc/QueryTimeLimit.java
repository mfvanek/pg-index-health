/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.jdbc;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Collections;
import java.util.List;

/**
 * Limits the time of a single query in two ways:
 * <ul>
 *     <li>the query timeout of the statement: the driver asks the server to cancel the query;</li>
 *     <li>the network timeout of the connection: without it, a query to a host that has stopped answering never ends.
 *     It leaves some time for the cancellation of the query.</li>
 * </ul>
 * The initial network timeout is restored on closing, because the connection may return to a pool.
 */
final class QueryTimeLimit implements AutoCloseable {

    private static final Duration CANCELLATION_TIME = Duration.ofSeconds(10L);
    // The network timeout is an int number of milliseconds
    private static final Duration MAX_QUERY_TIMEOUT = Duration.ofMillis(Integer.MAX_VALUE).minus(CANCELLATION_TIME);
    private static final long ALMOST_SECOND_NANOS = 999_999_999L;

    private final Connection connection;
    private final Duration queryTimeout;
    private final int initialNetworkTimeout;

    private QueryTimeLimit(final Connection connection, final Duration queryTimeout, final int initialNetworkTimeout) {
        this.connection = connection;
        this.queryTimeout = queryTimeout;
        this.initialNetworkTimeout = initialNetworkTimeout;
    }

    static QueryTimeLimit of(final Connection connection, final Duration timeout) throws SQLException {
        final Duration queryTimeout = Collections.min(List.of(timeout, MAX_QUERY_TIMEOUT));
        final int networkTimeout = Math.toIntExact(queryTimeout.plus(CANCELLATION_TIME).toMillis());
        final int initialNetworkTimeout = connection.getNetworkTimeout();
        // Zero means no limit; a shorter timeout set by the user is kept
        connection.setNetworkTimeout(Runnable::run, initialNetworkTimeout == 0 ? networkTimeout : Math.min(initialNetworkTimeout, networkTimeout));
        return new QueryTimeLimit(connection, queryTimeout, initialNetworkTimeout);
    }

    void applyTo(final Statement statement) throws SQLException {
        // Rounded up to a whole second: zero would mean no limit
        statement.setQueryTimeout(Math.toIntExact(queryTimeout.plusNanos(ALMOST_SECOND_NANOS).toSeconds()));
    }

    @Override
    public void close() throws SQLException {
        // The driver closes the connection when the network timeout expires
        if (!connection.isClosed()) {
            connection.setNetworkTimeout(Runnable::run, initialNetworkTimeout);
        }
    }
}
