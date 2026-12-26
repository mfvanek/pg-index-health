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
import io.github.mfvanek.pg.connection.PrimaryHostFinder;
import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.factory.PgConnectionValidators;
import io.github.mfvanek.pg.connection.host.JdbcPgUrlParser;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.PgUrlValidators;
import io.github.mfvanek.pg.connection.jdbc.factory.PgConnectionHelper;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * A JDBC implementation of {@code PgConnection} interface on top of a {@link DataSource} with awareness of real host.
 * <p>
 * The result of a query is awaited for no longer than the given timeout: when it expires, the driver cancels the query on the server.
 * The timeout is rounded up to a whole second and limited to {@link PgConnection#MAX_QUERY_TIMEOUT}.
 * If the server does not answer at all, the query fails 10 seconds later and the JDBC connection is closed.
 * <p>
 * The timeout does not include the time to get a connection from the {@link DataSource}: limit it in the settings of your data source
 * (e.g. with the {@code loginTimeout} parameter of the PostgreSQL JDBC driver, which is not set by default,
 * and with the maximum time to wait for a connection from the pool).
 *
 * @author Ivan Vakhrushev
 * @see PgConnection
 * @since 0.61.0
 */
public final class JdbcPgConnection implements PgConnection {

    private static final Logger LOGGER = Logger.getLogger(JdbcPgConnection.class.getName());

    private final DataSource dataSource;
    private final PgHost host;
    @Nullable
    private final AutoCloseable ownedPool;

    private JdbcPgConnection(final DataSource dataSource, final PgHost host, @Nullable final AutoCloseable ownedPool) {
        this.dataSource = validateDataSource(dataSource);
        this.host = Objects.requireNonNull(host, "host cannot be null");
        this.ownedPool = ownedPool;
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
                                    final DbRowExtractor<T> extractor,
                                    final Duration queryTimeout) {
        Objects.requireNonNull(query, "query cannot be null");
        Objects.requireNonNull(extractor, "extractor cannot be null");
        PgConnectionValidators.timeoutIsPositive(queryTimeout);
        final List<Object> values = query.resolveParameterValues(parameters);
        final String sql = query.render(BindMarkers.QUESTION_MARK);
        LOGGER.fine(() -> String.format(Locale.ROOT, "Executing query on host %s with parameters %s: %s", host.getName(), values, sql));
        try (Connection connection = dataSource.getConnection();
             QueryTimeLimit timeLimit = QueryTimeLimit.of(connection, queryTimeout);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            timeLimit.applyTo(statement);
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
     * <p>
     * Only a connection created with {@code ofOwned(...)} owns its data source.
     *
     * @throws PgSqlException if the data source cannot be closed
     * @since 0.61.0
     */
    @Override
    @SuppressWarnings("checkstyle:IllegalCatch")
    public void close() {
        if (ownedPool != null) {
            try {
                ownedPool.close();
            } catch (Exception e) {
                throw new PgSqlException(e.getMessage(), null, e);
            }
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
     * <p>
     * The data source belongs to the caller: closing the connection does not close it.
     *
     * @param dataSource a factory for connections to the physical database; must not be null
     * @param host       information about database host; must not be null
     * @return {@code PgConnection}
     * @see DataSource
     * @see PgHost
     */
    public static PgConnection of(final DataSource dataSource, final PgHost host) {
        return new JdbcPgConnection(dataSource, host, null);
    }

    /**
     * Constructs a {@code PgConnection} object that owns the given dataSource: closing the connection closes the data source.
     *
     * @param dataSource a closeable factory for connections to the physical database, e.g. a connection pool; must not be null
     * @param host       information about database host; must not be null
     * @param <T>        the type of the data source
     * @return {@code PgConnection}
     * @since 0.61.0
     */
    public static <T extends DataSource & AutoCloseable> PgConnection ofOwned(final T dataSource, final PgHost host) {
        return new JdbcPgConnection(dataSource, host, dataSource);
    }

    /**
     * Constructs a {@code PgConnection} object with given dataSource and connection string.
     * <p>
     * When the connection string does not contain a real host ({@code null}, blank or a Testcontainers URL
     * {@code jdbc:tc:postgresql:...}), it is obtained from the connection metadata.
     * <p>
     * When the connection string contains several hosts (e.g. {@code jdbc:postgresql://host-1:5432,host-2:5432/db?targetServerType=primary}),
     * the primary host is found among them: a short-lived connection to each host is opened with the given credentials
     * (the driver prefers the {@code user} and {@code password} parameters of the connection string to them).
     * The given {@code dataSource} must connect to the primary host.
     *
     * @param dataSource  a factory for connections to the physical database; must not be null
     * @param databaseUrl a connection string to the physical database; can be obtained from connection metadata
     * @param userName    the name of the user to connect to each host of a connection string with several hosts;
     *                    required (not null or blank) for such a connection string, ignored otherwise
     * @param password    the password of the user; required (not null or blank) for a connection string with several hosts, ignored otherwise
     * @return {@code PgConnection} object
     * @throws NullPointerException             if the connection string contains several hosts and {@code userName} or {@code password} is null
     * @throws IllegalArgumentException         if the connection string contains several hosts and {@code userName} or {@code password} is blank
     * @throws java.util.NoSuchElementException if none of several hosts is the primary
     * @see Connection#getMetaData()
     * @see java.sql.DatabaseMetaData
     * @see PrimaryHostFinder
     * @since 0.61.0
     */
    @SuppressWarnings("NullAway")
    public static PgConnection ofUrl(final DataSource dataSource,
                                     @Nullable final String databaseUrl,
                                     @Nullable final String userName,
                                     @Nullable final String password) {
        final String pgUrl = getPgUrl(dataSource, databaseUrl);

        if (!JdbcPgUrlParser.hasMultipleHosts(pgUrl)) {
            return of(dataSource, PgHostImpl.ofUrl(pgUrl));
        }

        final PgHost primaryHost = PrimaryHostFinder.findPrimaryHost(pgUrl, userName, password, JdbcPgConnection::testHost);
        return of(dataSource, primaryHost);
    }

    private static String getPgUrl(final DataSource dataSource, @Nullable final String databaseUrl) {
        if (databaseUrl == null || needToGetUrlFromMetaData(databaseUrl)) {
            return getUrlFromMetaData(validateDataSource(dataSource));
        }
        return PgUrlValidators.jdbcUrlNotBlankAndValid(databaseUrl);
    }

    private static DataSource validateDataSource(final DataSource dataSource) {
        return Objects.requireNonNull(dataSource, "dataSource cannot be null");
    }

    private static boolean needToGetUrlFromMetaData(final String databaseUrl) {
        return databaseUrl.isBlank() ||
            databaseUrl.startsWith(JdbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX);
    }

    private static String getUrlFromMetaData(final DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            // The metadata contains the URL of the data source as is, with all its hosts
            return connection.getMetaData().getURL();
        } catch (SQLException ex) {
            throw JdbcExceptions.wrap(ex);
        }
    }

    private static boolean testHost(final PgHost host,
                                    final String userName,
                                    final String password,
                                    final Predicate<PgConnection> check) {
        // A short-lived data source: it is closed right after the check
        try (BasicDataSource dataSourceToHost = PgConnectionHelper.createDataSource(host.getPgUrl(), userName, password)) {
            return check.test(of(dataSourceToHost, host));
        } catch (SQLException ex) {
            throw JdbcExceptions.wrap(ex);
        }
    }
}
