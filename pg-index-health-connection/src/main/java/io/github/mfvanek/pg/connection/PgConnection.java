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

import io.github.mfvanek.pg.connection.host.HostAware;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * A connection to a specific PostgreSQL host that executes queries without exposing the nature of the driver.
 * <p>
 * A connection created by a {@link io.github.mfvanek.pg.connection.factory.PgConnectionFactory} owns its connection pool: close it when it is no longer needed.
 *
 * @author Ivan Vakhrushev
 * @see HostAware
 * @see PgHost
 */
public interface PgConnection extends HostAware, AutoCloseable {

    /**
     * The default timeout of a query execution: 2 minutes.
     *
     * @since 0.61.0
     */
    Duration DEFAULT_QUERY_TIMEOUT = Duration.ofMinutes(2L);

    /**
     * The maximum timeout of a query execution: 24 hours. A longer timeout is reduced to it.
     *
     * @since 0.61.0
     */
    Duration MAX_QUERY_TIMEOUT = Duration.ofDays(1L);

    /**
     * Executes the given query with the given values of named parameters and maps every row of the result.
     * <p>
     * The default timeout is used.
     *
     * @param query      the query to execute; must not be null
     * @param parameters the values of named parameters used in the query; must not be null
     * @param extractor  the extractor used to map each row of the query result; must not be null
     * @param <T>        the type of the result
     * @return a list of mapped rows; never null
     * @throws IllegalArgumentException if the query uses a parameter that is not specified
     * @throws io.github.mfvanek.pg.connection.exception.PgSqlException if a database access error occurs
     * @see #DEFAULT_QUERY_TIMEOUT
     * @since 0.61.0
     */
    default <T> List<T> executeQuery(final SqlQuery query, final Map<String, ?> parameters, final DbRowExtractor<T> extractor) {
        return executeQuery(query, parameters, extractor, DEFAULT_QUERY_TIMEOUT);
    }

    /**
     * Executes the given query with the given timeout.
     * <p>
     * Whether the time to connect to the database is included in the timeout depends on the implementation.
     *
     * @param query        the query to execute; must not be null
     * @param parameters   the values of named parameters used in the query; must not be null
     * @param extractor    the extractor used to map each row of the query result; must not be null
     * @param queryTimeout the maximum time to wait for the result of the query; must be positive;
     *                     a timeout longer than {@link #MAX_QUERY_TIMEOUT} is reduced to it
     * @param <T>          the type of the result
     * @return a list of mapped rows; never null
     * @throws IllegalArgumentException if the query uses a parameter that is not specified or the timeout is not positive
     * @throws io.github.mfvanek.pg.connection.exception.PgSqlException if a database access error occurs
     * @since 0.61.0
     */
    <T> List<T> executeQuery(SqlQuery query, Map<String, ?> parameters, DbRowExtractor<T> extractor, Duration queryTimeout);

    /**
     * Executes the given query without named parameters and maps every row of the result.
     *
     * @param query     the query to execute; must not be null
     * @param extractor the extractor used to map each row of the query result; must not be null
     * @param <T>       the type of the result
     * @return a list of mapped rows; never null
     * @throws IllegalArgumentException if the query uses a named parameter
     * @throws io.github.mfvanek.pg.connection.exception.PgSqlException if a database access error occurs
     * @since 0.61.0
     */
    default <T> List<T> executeQuery(final SqlQuery query, final DbRowExtractor<T> extractor) {
        return executeQuery(query, Map.of(), extractor);
    }

    /**
     * Closes the connection pool if this connection owns it; otherwise does nothing.
     * <p>
     * A connection that owns its pool must not be used after closing.
     *
     * @since 0.61.0
     */
    @Override
    void close();
}
