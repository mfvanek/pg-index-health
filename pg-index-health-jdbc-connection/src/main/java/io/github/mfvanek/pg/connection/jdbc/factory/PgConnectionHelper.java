/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.jdbc.factory;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.PgUrlValidators;
import io.github.mfvanek.pg.model.validation.Validators;
import org.apache.commons.dbcp2.BasicDataSource;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Utility class for creating and configuring PostgreSQL data sources.
 * <p>
 * Provides factory methods for initializing {@link BasicDataSource}
 * instances with PostgreSQL-specific connection settings and credentials.
 */
public final class PgConnectionHelper {

    private static final String LOGIN_TIMEOUT_SECONDS = "10";
    // 10% longer than the default query timeout: a query must be cancelled before the connection is broken
    private static final Duration SOCKET_TIMEOUT = PgConnection.DEFAULT_QUERY_TIMEOUT.multipliedBy(110L).dividedBy(100L);
    private static final Duration VALIDATION_TIMEOUT = Duration.ofSeconds(5L);
    private static final Pattern ONE_SLASH_AFTER_HOSTS = Pattern.compile("jdbc:postgresql://[^/?]+/[^/?]*(\\?.*)?");
    private static final Pattern INVALID_ESCAPE = Pattern.compile("%(?!\\p{XDigit}{2})");

    private PgConnectionHelper() {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates and configures a {@link BasicDataSource} for connecting to PostgreSQL.
     * <p>
     * The data source is configured with the PostgreSQL JDBC driver, the specified
     * connection credentials, and default connection pool settings.
     * <p>
     * The connection pool is configured with a maximum of two active connections and one idle connection:
     * the second connection is opened only when the first one is busy, e.g. to look for the primary host during a long query.
     * <p>
     * Connecting and logging in to the database is limited to 10 seconds unless the URL sets {@code loginTimeout};
     * the validation of a pooled connection is limited to 5 seconds.
     * <p>
     * Waiting for data from the server is limited to {@link PgConnection#DEFAULT_QUERY_TIMEOUT} plus 10% unless the URL sets {@code socketTimeout}:
     * without this limit, each login attempt to a host that does not answer would leave a waiting thread of the driver.
     *
     * @param pgUrl    PostgreSQL JDBC connection URL; must not be blank and must be valid
     * @param userName database username; must not be blank
     * @param password database password; must not be blank
     * @return a configured PostgreSQL {@link BasicDataSource}
     * @throws IllegalArgumentException if any argument is blank or the JDBC URL is invalid,
     *                                  including a URL without {@code /} after the hosts and a {@code %} that is not a part of an escape sequence
     */
    public static BasicDataSource createDataSource(final String pgUrl,
                                                   final String userName,
                                                   final String password) {
        PgUrlValidators.jdbcUrlNotBlankAndValid(pgUrl);
        shouldBeAcceptedByDriver(pgUrl);
        Validators.notBlank(userName, "userName");
        Validators.notBlank(password, "password");
        final BasicDataSource dataSource = new BasicDataSource();
        setCommonProperties(dataSource, userName, password);
        dataSource.setUrl(pgUrl);
        return dataSource;
    }

    // The driver rejects such URLs, and then the URL with its password gets into the log and the exception
    private static void shouldBeAcceptedByDriver(final String pgUrl) {
        if (!ONE_SLASH_AFTER_HOSTS.matcher(pgUrl).matches()) {
            throw new IllegalArgumentException("pgUrl must contain exactly one '/' after the hosts: jdbc:postgresql://host:port/database");
        }
        if (INVALID_ESCAPE.matcher(pgUrl).find()) {
            throw new IllegalArgumentException("pgUrl contains '%' that is not a part of an escape sequence: use %25 instead");
        }
    }

    private static void setCommonProperties(final BasicDataSource dataSource,
                                            final String userName,
                                            final String password) {
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUsername(userName);
        dataSource.setPassword(password);
        // Without a validation query the pool calls Connection.isValid(): unlike a query, it fails in time even if the host has stopped answering
        dataSource.setValidationQueryTimeout(VALIDATION_TIMEOUT);
        // The driver prefers the values from the URL
        dataSource.addConnectionProperty("loginTimeout", LOGIN_TIMEOUT_SECONDS);
        dataSource.addConnectionProperty("socketTimeout", String.valueOf(SOCKET_TIMEOUT.toSeconds()));
        dataSource.setMaxTotal(2);
        dataSource.setMaxIdle(1);
    }
}
