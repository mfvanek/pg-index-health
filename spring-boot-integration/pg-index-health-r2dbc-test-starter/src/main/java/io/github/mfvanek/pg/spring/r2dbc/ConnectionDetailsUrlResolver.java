/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.r2dbc;

import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcConnectionDetails;

/**
 * Builds an R2DBC URL from the {@link R2dbcConnectionDetails} bean (e.g. created by {@code @ServiceConnection}).
 * <p>
 * Spring Boot R2DBC support is an optional dependency of the starter:
 * this class may be loaded only when {@link #CONNECTION_DETAILS_CLASS_NAME} is present on the classpath.
 */
final class ConnectionDetailsUrlResolver {

    /**
     * The name of the Spring Boot class that describes the connection details.
     */
    static final String CONNECTION_DETAILS_CLASS_NAME = "org.springframework.boot.r2dbc.autoconfigure.R2dbcConnectionDetails";

    private static final String POSTGRESQL_DRIVER = "postgresql";
    private static final String POOL_DRIVER = "pool";

    private ConnectionDetailsUrlResolver() {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds an R2DBC URL to the host from the unique {@link R2dbcConnectionDetails} bean.
     *
     * @param beanFactory the bean factory to get the connection details from
     * @return the R2DBC URL or {@code null} if there is no unique bean, Spring Boot created it from its own properties,
     *     its options are not for PostgreSQL or do not contain a single host supported by the library (e.g. they contain an IPv6 address)
     */
    @Nullable
    static String resolve(final BeanFactory beanFactory) {
        final R2dbcConnectionDetails connectionDetails = beanFactory.getBeanProvider(R2dbcConnectionDetails.class).getIfUnique();
        if (connectionDetails == null || isCreatedFromProperties(connectionDetails)) {
            return null;
        }
        final ConnectionFactoryOptions options = connectionDetails.getConnectionFactoryOptions();
        final Object host = options.getValue(ConnectionFactoryOptions.HOST);
        if (host == null || !isPostgresql(options)) {
            return null;
        }
        final Object port = options.getValue(ConnectionFactoryOptions.PORT);
        final Object database = options.getValue(ConnectionFactoryOptions.DATABASE);
        final String r2dbcUrl = R2dbcPgUrlParser.URL_HEADER + host +
            (port == null ? "" : ":" + port) +
            (database == null ? "" : "/" + database);
        return isSupportedUrl(r2dbcUrl) ? r2dbcUrl : null;
    }

    private static boolean isCreatedFromProperties(final R2dbcConnectionDetails connectionDetails) {
        // Such details lose the scheme and the parameters of the URL property, and Spring Boot cannot parse every URL supported by the library.
        // Their class is not public; the details of containers are in other packages
        return R2dbcConnectionDetails.class.getPackageName().equals(connectionDetails.getClass().getPackageName());
    }

    private static boolean isPostgresql(final ConnectionFactoryOptions options) {
        final Object driver = options.getValue(ConnectionFactoryOptions.DRIVER);
        if (POOL_DRIVER.equals(driver)) {
            // r2dbc:pool:postgresql://...
            return POSTGRESQL_DRIVER.equals(options.getValue(ConnectionFactoryOptions.PROTOCOL));
        }
        return POSTGRESQL_DRIVER.equals(driver);
    }

    private static boolean isSupportedUrl(final String r2dbcUrl) {
        try {
            PgHostImpl.ofUrl(r2dbcUrl);
            return true;
        } catch (IllegalArgumentException ex) {
            // An IPv6 address, a list of hosts or an unsupported port
            return false;
        }
    }
}
