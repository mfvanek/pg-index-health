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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.JdbcPgUrlParser;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.query.BindMarkers;
import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import org.jspecify.annotations.Nullable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * A JDBC implementation of {@code PgConnection} interface on top of a {@link DataSource} with awareness of real host.
 *
 * @author Ivan Vakhrushev
 * @see PgConnection
 * @since 0.61.0
 */
public final class JdbcPgConnection implements PgConnection {

    private static final Logger LOGGER = Logger.getLogger(JdbcPgConnection.class.getName());

    private final DataSource dataSource;
    private final PgHost host;

    private JdbcPgConnection(final DataSource dataSource, final PgHost host) {
        this.dataSource = validateDataSource(dataSource);
        this.host = Objects.requireNonNull(host, "host cannot be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PgHost getHost() {
        return host;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> List<T> executeQuery(final SqlQuery query,
                                    final Map<String, ?> parameters,
                                    final DbRowExtractor<T> extractor) {
        Objects.requireNonNull(query, "query cannot be null");
        Objects.requireNonNull(extractor, "extractor cannot be null");
        final List<Object> values = query.resolveParameterValues(parameters);
        final String sql = query.render(BindMarkers.QUESTION_MARK);
        LOGGER.fine(() -> String.format(Locale.ROOT, "Executing query on host %s with parameters %s: %s", host.getName(), values, sql));
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.size(); ++i) {
                statement.setObject(i + 1, values.get(i));
            }
            final List<T> executionResult = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                final DbRow row = JdbcDbRow.of(resultSet);
                while (resultSet.next()) {
                    executionResult.add(extractor.extractData(row));
                }
            }
            LOGGER.fine(() -> "Query completed with result " + executionResult);
            return executionResult;
        } catch (SQLException e) {
            throw JdbcExceptions.wrap(e);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof final PgConnection that)) {
            return false;
        }

        return Objects.equals(host, that.getHost());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Objects.hashCode(host);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return JdbcPgConnection.class.getSimpleName() + '{' +
            "host=" + host +
            '}';
    }

    /**
     * Constructs a {@code PgConnection} object with given dataSource and host.
     *
     * @param dataSource a factory for connections to the physical database; must not be null
     * @param host       information about database host; must not be null
     * @return {@code PgConnection}
     * @see DataSource
     * @see PgHost
     */
    public static PgConnection of(final DataSource dataSource, final PgHost host) {
        return new JdbcPgConnection(dataSource, host);
    }

    /**
     * Constructs a {@code PgConnection} object with given dataSource and connection string.
     *
     * @param dataSource  a factory for connections to the physical database; must not be null
     * @param databaseUrl a connection string to the physical database; can be obtained from connection metadata
     * @return {@code PgConnection} object
     * @see Connection#getMetaData()
     * @see java.sql.DatabaseMetaData
     * @since 0.14.2
     */
    public static PgConnection ofUrl(final DataSource dataSource, @Nullable final String databaseUrl) {
        final PgHost host;
        if (databaseUrl == null || needToGetUrlFromMetaData(databaseUrl)) {
            try (Connection connection = validateDataSource(dataSource).getConnection()) {
                host = PgHostImpl.ofUrl(connection.getMetaData().getURL());
            } catch (SQLException ex) {
                throw JdbcExceptions.wrap(ex);
            }
        } else {
            host = PgHostImpl.ofUrl(databaseUrl);
            if (!JdbcPgUrlParser.supports(databaseUrl)) {
                throw new IllegalArgumentException("pgUrl has invalid format");
            }
        }
        return new JdbcPgConnection(dataSource, host);
    }

    private static DataSource validateDataSource(final DataSource dataSource) {
        return Objects.requireNonNull(dataSource, "dataSource cannot be null");
    }

    private static boolean needToGetUrlFromMetaData(final String databaseUrl) {
        return databaseUrl.isBlank() ||
            databaseUrl.startsWith(JdbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX);
    }
}
