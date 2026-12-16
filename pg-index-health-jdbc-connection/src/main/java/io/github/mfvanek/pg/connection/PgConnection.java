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

import java.util.List;
import java.util.Map;

/**
 * A connection to a specific PostgreSQL host that executes queries without exposing the nature of the driver.
 *
 * @author Ivan Vakhrushev
 * @see HostAware
 * @see PgHost
 */
public interface PgConnection extends HostAware {

    /**
     * Executes the given query with the given values of named parameters and maps every row of the result.
     *
     * @param query      the query to execute; must not be null
     * @param parameters the values of named parameters used in the query; must not be null
     * @param extractor  the extractor used to map each row of the query result; must not be null
     * @param <T>        the type of the result
     * @return a list of mapped rows; never null
     * @throws IllegalArgumentException if the query uses a parameter that is not specified
     * @throws io.github.mfvanek.pg.connection.exception.PgSqlException if a database access error occurs
     * @since 0.61.0
     */
    <T> List<T> executeQuery(SqlQuery query, Map<String, ?> parameters, DbRowExtractor<T> extractor);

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
}
