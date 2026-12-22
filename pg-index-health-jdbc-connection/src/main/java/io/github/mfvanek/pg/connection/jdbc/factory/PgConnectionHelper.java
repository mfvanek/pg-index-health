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

import io.github.mfvanek.pg.connection.host.PgUrlValidators;
import io.github.mfvanek.pg.model.validation.Validators;
import org.apache.commons.dbcp2.BasicDataSource;

/**
 * Utility class for creating and configuring PostgreSQL data sources.
 * <p>
 * Provides factory methods for initializing {@link BasicDataSource}
 * instances with PostgreSQL-specific connection settings and credentials.
 */
public final class PgConnectionHelper {

    private PgConnectionHelper() {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates and configures a {@link BasicDataSource} for connecting to PostgreSQL.
     * <p>
     * The data source is configured with the PostgreSQL JDBC driver, the specified
     * connection credentials, and default connection pool settings.
     * <p>
     * The connection pool is configured with a maximum of one active connection,
     * one idle connection, and one open prepared statement.
     *
     * @param pgUrl    PostgreSQL JDBC connection URL; must not be blank and must be valid
     * @param userName database username; must not be blank
     * @param password database password; must not be blank
     * @return a configured PostgreSQL {@link BasicDataSource}
     * @throws IllegalArgumentException if any argument is blank or the JDBC URL is invalid
     */
    public static BasicDataSource createDataSource(final String pgUrl,
                                                   final String userName,
                                                   final String password) {
        PgUrlValidators.jdbcUrlNotBlankAndValid(pgUrl);
        Validators.notBlank(userName, "userName");
        Validators.notBlank(password, "password");
        final BasicDataSource dataSource = new BasicDataSource();
        setCommonProperties(dataSource, userName, password);
        dataSource.setUrl(pgUrl);
        return dataSource;
    }

    private static void setCommonProperties(final BasicDataSource dataSource,
                                            final String userName,
                                            final String password) {
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUsername(userName);
        dataSource.setPassword(password);
        dataSource.setValidationQuery("select 1");
        dataSource.setMaxTotal(1);
        dataSource.setMaxIdle(1);
        dataSource.setMaxOpenPreparedStatements(1);
    }
}
