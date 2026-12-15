/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.utils;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.jdbc.JdbcDbRow;
import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.model.context.PgContext;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * Utility class for executing SQL queries with various context parameters.
 */
public final class QueryExecutors {

    private static final Logger LOGGER = Logger.getLogger(QueryExecutors.class.getName());

    private QueryExecutors() {
        throw new UnsupportedOperationException();
    }

    /**
     * Executes a given SQL query and extracts results using the provided {@link DbRowExtractor}.
     *
     * @param pgConnection the PostgreSQL connection; must not be null
     * @param sqlQuery     the SQL query to execute; must not be null
     * @param rse          the extractor used to map each row of the query result; must not be null
     * @param <T>          the type of the result
     * @return a list of results extracted by the {@link DbRowExtractor}
     * @throws NullPointerException if any of the parameters are null
     * @throws PgSqlException       if a database access error occurs
     */
    public static <T> List<T> executeQuery(final PgConnection pgConnection,
                                           final String sqlQuery,
                                           final DbRowExtractor<T> rse) {
        LOGGER.fine(() -> "Executing query: " + sqlQuery);
        Objects.requireNonNull(sqlQuery, "sqlQuery cannot be null");
        final DataSource dataSource = pgConnection.getDataSource();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            final List<T> executionResult;
            try (ResultSet resultSet = statement.executeQuery(sqlQuery)) {
                executionResult = extractAll(resultSet, rse);
            }
            LOGGER.fine(() -> "Query completed with result " + executionResult);
            return executionResult;
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    /**
     * Executes a given SQL query within the context of the provided schema name.
     *
     * @param pgConnection the PostgreSQL connection; must not be null
     * @param ctx          the context containing the schema name; must not be null
     * @param sqlQuery     the SQL query to execute; must not be null
     * @param rse          the extractor used to map each row of the query result; must not be null
     * @param <T>          the type of the result
     * @return a list of results extracted by the {@link DbRowExtractor}
     * @throws NullPointerException if any of the parameters are null
     * @throws PgSqlException       if a database access error occurs
     */
    public static <T> List<T> executeQueryWithSchema(final PgConnection pgConnection,
                                                     final PgContext ctx,
                                                     final String sqlQuery,
                                                     final DbRowExtractor<T> rse) {
        return executeQuery(pgConnection, ctx, sqlQuery, rse, statement -> {
            try {
                statement.setString(1, ctx.getSchemaName());
            } catch (SQLException e) {
                throw new PgSqlException(e);
            }
        });
    }

    /**
     * Executes a given SQL query within the context of the provided schema name and bloat threshold.
     *
     * @param pgConnection the PostgreSQL connection; must not be null
     * @param ctx          the context containing the schema name and bloat threshold; must not be null
     * @param sqlQuery     the SQL query to execute; must not be null
     * @param rse          the extractor used to map each row of the query result; must not be null
     * @param <T>          the type of the result
     * @return a list of results extracted by the {@link DbRowExtractor}
     * @throws NullPointerException if any of the parameters are null
     * @throws PgSqlException       if a database access error occurs
     */
    public static <T> List<T> executeQueryWithBloatThreshold(final PgConnection pgConnection,
                                                             final PgContext ctx,
                                                             final String sqlQuery,
                                                             final DbRowExtractor<T> rse) {
        return executeQuery(pgConnection, ctx, sqlQuery, rse, statement -> {
            try {
                statement.setString(1, ctx.getSchemaName());
                statement.setDouble(2, ctx.getBloatPercentageThreshold());
            } catch (SQLException e) {
                throw new PgSqlException(e);
            }
        });
    }

    /**
     * Executes a given SQL query within the context of the provided schema name and remaining percentage threshold.
     *
     * @param pgConnection the PostgreSQL connection; must not be null
     * @param ctx          the context containing the schema name and remaining percentage threshold; must not be null
     * @param sqlQuery     the SQL query to execute; must not be null
     * @param rse          the extractor used to map each row of the query result; must not be null
     * @param <T>          the type of the result
     * @return a list of results extracted by the {@link DbRowExtractor}
     * @throws NullPointerException if any of the parameters are null
     * @throws PgSqlException       if a database access error occurs
     */
    public static <T> List<T> executeQueryWithRemainingPercentageThreshold(final PgConnection pgConnection,
                                                                           final PgContext ctx,
                                                                           final String sqlQuery,
                                                                           final DbRowExtractor<T> rse) {
        return executeQuery(pgConnection, ctx, sqlQuery, rse, statement -> {
            try {
                statement.setString(1, ctx.getSchemaName());
                statement.setDouble(2, ctx.getRemainingPercentageThreshold());
            } catch (SQLException e) {
                throw new PgSqlException(e);
            }
        });
    }

    private static <T> List<T> executeQuery(final PgConnection pgConnection,
                                            final PgContext ctx,
                                            final String sqlQuery,
                                            final DbRowExtractor<T> rse,
                                            final Consumer<PreparedStatement> paramsSetter) {
        LOGGER.fine(() -> String.format(Locale.ROOT, "Executing query with context %s: %s", ctx, sqlQuery));
        Objects.requireNonNull(sqlQuery, "sqlQuery");
        final DataSource dataSource = pgConnection.getDataSource();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sqlQuery)) {
            paramsSetter.accept(statement);
            final List<T> executionResult;
            try (ResultSet resultSet = statement.executeQuery()) {
                executionResult = extractAll(resultSet, rse);
            }
            LOGGER.fine(() -> "Query completed with result " + executionResult);
            return executionResult;
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    private static <T> List<T> extractAll(final ResultSet resultSet, final DbRowExtractor<T> rse) throws SQLException {
        final DbRow row = JdbcDbRow.of(resultSet);
        final List<T> executionResult = new ArrayList<>();
        while (resultSet.next()) {
            executionResult.add(rse.extractData(row));
        }
        return executionResult;
    }
}
