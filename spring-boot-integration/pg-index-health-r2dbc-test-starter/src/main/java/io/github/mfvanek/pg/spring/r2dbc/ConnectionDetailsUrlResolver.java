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

import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcConnectionDetails;

import java.util.Optional;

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

    private ConnectionDetailsUrlResolver() {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds an R2DBC URL to the host from the unique {@link R2dbcConnectionDetails} bean.
     *
     * @param beanFactory the bean factory to get the connection details from
     * @return the R2DBC URL or an empty {@code Optional} if there is no unique bean or its options do not contain a host
     */
    static Optional<String> resolve(final BeanFactory beanFactory) {
        final R2dbcConnectionDetails connectionDetails = beanFactory.getBeanProvider(R2dbcConnectionDetails.class).getIfUnique();
        if (connectionDetails == null) {
            return Optional.empty();
        }
        final ConnectionFactoryOptions options = connectionDetails.getConnectionFactoryOptions();
        final Object host = options.getValue(ConnectionFactoryOptions.HOST);
        if (host == null) {
            return Optional.empty();
        }
        final Object port = options.getValue(ConnectionFactoryOptions.PORT);
        final Object database = options.getValue(ConnectionFactoryOptions.DATABASE);
        return Optional.of(R2dbcPgUrlParser.URL_HEADER + host +
            (port == null ? "" : ":" + port) +
            (database == null ? "" : "/" + database));
    }
}
