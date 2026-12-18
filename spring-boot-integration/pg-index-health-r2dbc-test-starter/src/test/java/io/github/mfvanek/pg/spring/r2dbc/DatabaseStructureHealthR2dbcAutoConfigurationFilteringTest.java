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

import io.r2dbc.spi.ConnectionFactoryOptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.FilteredClassLoader;

class DatabaseStructureHealthR2dbcAutoConfigurationFilteringTest extends AutoConfigurationTestBase {

    @Test
    void withConnectionFactoryAndConnectionStringAndWithoutDriver() {
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=r2dbc:postgresql://localhost:5432/demo")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withClassLoader(new FilteredClassLoader("io.r2dbc.postgresql.PostgresqlConnectionFactory"::equals))
            .run(this::assertThatBeansAbsent);
    }

    @Test
    void withConnectionFactoryWithoutConnectionStringAndWithoutSpringBootR2dbc() {
        final ConnectionFactoryOptions options = ConnectionFactoryOptions.builder()
            .option(ConnectionFactoryOptions.HOST, "remote-host")
            .build();
        // The connection details are ignored when Spring Boot R2DBC support is not on the classpath of the application
        assertWithTestConfig()
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, options))
            .withClassLoader(new FilteredClassLoader(ConnectionDetailsUrlResolver.CONNECTION_DETAILS_CLASS_NAME::equals))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DATABASE);
            });
    }
}
