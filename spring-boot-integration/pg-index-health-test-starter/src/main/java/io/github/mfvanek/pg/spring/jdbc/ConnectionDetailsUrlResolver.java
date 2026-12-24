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

import io.github.mfvanek.pg.connection.host.JdbcPgUrlParser;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;

import java.util.Optional;

/**
 * Takes the database URL from the {@link JdbcConnectionDetails} bean (e.g. created by {@code @ServiceConnection}).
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
     * Retrieves the database URL from the unique {@link JdbcConnectionDetails} bean.
     *
     * @param beanFactory the bean factory to get the connection details from
     * @return the URL or an empty {@code Optional} if there is no unique bean or its URL has no real PostgreSQL host
     *     (e.g. a Testcontainers URL or a URL of an embedded database)
     */
    static Optional<String> resolve(final BeanFactory beanFactory) {
        return Optional.ofNullable(beanFactory.getBeanProvider(JdbcConnectionDetails.class).getIfUnique())
            .map(JdbcConnectionDetails::getJdbcUrl)
            .filter(JdbcPgUrlParser::supports);
    }
}
