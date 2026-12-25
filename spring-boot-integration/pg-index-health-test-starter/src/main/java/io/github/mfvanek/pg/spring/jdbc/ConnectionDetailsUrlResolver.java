/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.jdbc;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.PgUrlParser;
import io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;

import javax.sql.DataSource;

/**
 * Takes the database URL and the credentials from the {@link JdbcConnectionDetails} bean (e.g. created by {@code @ServiceConnection}).
 * <p>
 * Spring Boot JDBC support is an optional dependency of the starter:
 * this class may be loaded only when {@link #CONNECTION_DETAILS_CLASS_NAME} is present on the classpath.
 */
final class ConnectionDetailsUrlResolver {

    /**
     * The name of the Spring Boot class that describes the connection details.
     */
    static final String CONNECTION_DETAILS_CLASS_NAME = "org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails";

    private ConnectionDetailsUrlResolver() {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates a {@link PgConnection} to the host from the unique {@link JdbcConnectionDetails} bean.
     *
     * @param beanFactory the bean factory to get the connection details from
     * @param dataSource  the data source that uses the connection details
     * @return the connection or {@code null} if there is no unique bean, Spring Boot created it from its own properties
     *     or its URL has no PostgreSQL host supported by the library (e.g. a Testcontainers URL or an IPv6 address)
     */
    @Nullable
    static PgConnection resolve(final BeanFactory beanFactory, final DataSource dataSource) {
        final JdbcConnectionDetails connectionDetails = beanFactory.getBeanProvider(JdbcConnectionDetails.class).getIfUnique();
        if (connectionDetails == null || isCreatedFromProperties(connectionDetails)) {
            return null;
        }
        final String jdbcUrl = connectionDetails.getJdbcUrl();
        if (!isSupportedUrl(jdbcUrl)) {
            return null;
        }
        return JdbcPgConnection.ofUrl(dataSource, jdbcUrl, connectionDetails.getUsername(), connectionDetails.getPassword());
    }

    private static boolean isCreatedFromProperties(final JdbcConnectionDetails connectionDetails) {
        // Such details add nothing to the URL property and fail when there is no URL (e.g. for an XA data source).
        // Their class is not public; the details of containers are in other packages
        return JdbcConnectionDetails.class.getPackageName().equals(connectionDetails.getClass().getPackageName());
    }

    private static boolean isSupportedUrl(final String jdbcUrl) {
        try {
            PgUrlParser.forUrl(jdbcUrl).extractNameWithPortAndUrlForEachHost(jdbcUrl)
                .forEach(nameAndUrl -> PgHostImpl.ofUrl(nameAndUrl.getValue()));
            return true;
        } catch (IllegalArgumentException ex) {
            // A Testcontainers URL, a URL of another database, an IPv6 address or an unsupported port
            return false;
        }
    }
}
