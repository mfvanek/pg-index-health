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

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.FilteredClassLoader;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseStructureHealthJdbcAutoConfigurationFilteringTest extends AutoConfigurationTestBase {

    @Test
    void withDataSourceAndEmptyConnectionStringAndWithoutDriver() {
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withClassLoader(new FilteredClassLoader("org.postgresql.Driver"::equals))
            .run(context -> {
                assertThat(context.getBeansOfType(DatabaseStructureHealthJdbcProperties.class))
                    .isEmpty();
                assertThat(context.getBeanDefinitionNames())
                    .isNotEmpty()
                    .filteredOn(beanNamesFilter)
                    .isEmpty();
            });
    }

    @Test
    void withDataSourceAndWithoutSpringBootJdbc() {
        // The connection details are ignored when Spring Boot JDBC support is not on the classpath of the application
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, URL_FROM_DETAILS))
            .withClassLoader(new FilteredClassLoader(ConnectionDetailsUrlResolver.CONNECTION_DETAILS_CLASS_NAME::equals))
            .run(context -> assertThatPgConnectionHasUrl(context, "jdbc:postgresql://localhost:5432"));
    }
}
