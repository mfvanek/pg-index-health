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
import io.github.mfvanek.pg.connection.PrimaryHostDeterminer;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminerImpl;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.host.JdbcPgUrlParser;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.PgUrlValidators;
import io.github.mfvanek.pg.connection.query.BindMarkers;
import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import org.apache.commons.dbcp2.BasicDataSource;
import org.jspecify.annotations.Nullable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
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
    private static final PrimaryHostDeterminer PRIMARY_HOST_DETERMINER = new PrimaryHostDeterminerImpl();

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
     * <p>
     * When the connection string does not contain a real host ({@code null}, blank or a Testcontainers URL
     * {@code jdbc:tc:postgresql:...}), it is obtained from the connection metadata.
     * <p>
     * When the connection string contains several hosts (e.g. {@code jdbc:postgresql://host-1:5432,host-2:5432/db?targetServerType=primary}),
     * the primary host is found among them: a short-lived connection to each host is opened with the given credentials.
     * The given {@code dataSource} must connect to the primary host; it is checked once.
     *
     * @param dataSource  a factory for connections to the physical database; must not be null
     * @param databaseUrl a connection string to the physical database; can be obtained from connection metadata
     * @param userName    the name of the user to connect to each host; required only for a connection string with several hosts
     * @param password    the password of the user; required only for a connection string with several hosts
     * @return {@code PgConnection} object
     * @throws IllegalArgumentException if the connection string contains several hosts, but {@code userName} or {@code password} is not given
     * @throws NoSuchElementException   if none of several hosts is the primary
     * @throws IllegalStateException    if the connection string contains several hosts and {@code dataSource} does not connect to the primary host
     * @see Connection#getMetaData()
     * @see java.sql.DatabaseMetaData
     * @since 0.61.0
     */
    public static PgConnection ofUrl(final DataSource dataSource,
                                     @Nullable final String databaseUrl,
                                     @Nullable final String userName,
                                     @Nullable final String password) {
        validateDataSource(dataSource);
        try {
            final String pgUrl;
            if (databaseUrl == null || needToGetUrlFromMetaData(databaseUrl)) {
                pgUrl = getUrlFromMetaData(dataSource);
            } else {
                pgUrl = PgUrlValidators.jdbcUrlNotBlankAndValid(databaseUrl);
            }
            if (!JdbcPgUrlParser.hasMultipleHosts(pgUrl)) {
                return new JdbcPgConnection(dataSource, PgHostImpl.ofUrl(pgUrl));
            }
            final PgConnection connectionToPrimary = new JdbcPgConnection(dataSource, findPrimaryHost(pgUrl, userName, password));
            if (!PRIMARY_HOST_DETERMINER.isPrimary(connectionToPrimary)) {
                throw new IllegalStateException("dataSource does not connect to the primary host " + connectionToPrimary.getHost().getName() +
                    ':' + connectionToPrimary.getHost().getPort());
            }
            return connectionToPrimary;
        } catch (SQLException ex) {
            throw JdbcExceptions.wrap(ex);
        }
    }

    private static DataSource validateDataSource(final DataSource dataSource) {
        return Objects.requireNonNull(dataSource, "dataSource cannot be null");
    }

    private static boolean needToGetUrlFromMetaData(final String databaseUrl) {
        return databaseUrl.isBlank() ||
            databaseUrl.startsWith(JdbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX);
    }

    private static String getUrlFromMetaData(final DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            // The metadata contains the URL of the data source as is, with all its hosts
            return connection.getMetaData().getURL();
        }
    }

    private static PgHost findPrimaryHost(final String pgUrl,
                                          @Nullable final String userName,
                                          @Nullable final String password) throws SQLException {
        if (userName == null || password == null) {
            throw new IllegalArgumentException("userName and password are required for a connection string with several hosts");
        }
        final ConnectionCredentials credentials = ConnectionCredentials.ofUrl(pgUrl, userName, password);
        for (final Map.Entry<String, String> nameAndUrl : credentials.getNameWithPortAndUrlForEachHost()) {
            final PgHost host = PgHostImpl.ofUrl(nameAndUrl.getValue());
            if (isPrimary(host, nameAndUrl.getValue(), userName, password)) {
                return host;
            }
        }
        throw new NoSuchElementException("Primary host not found among " + credentials.getNameWithPortAndUrlForEachHost().stream()
            .map(Map.Entry::getKey)
            .toList());
    }

    private static boolean isPrimary(final PgHost host,
                                     final String pgUrl,
                                     final String userName,
                                     final String password) throws SQLException {
        // A short-lived data source: it is closed right after the check
        try (BasicDataSource dataSourceToHost = new BasicDataSource()) {
            dataSourceToHost.setUrl(pgUrl);
            dataSourceToHost.setUsername(userName);
            dataSourceToHost.setPassword(password);
            return PRIMARY_HOST_DETERMINER.isPrimary(new JdbcPgConnection(dataSourceToHost, host));
        }
    }
}
