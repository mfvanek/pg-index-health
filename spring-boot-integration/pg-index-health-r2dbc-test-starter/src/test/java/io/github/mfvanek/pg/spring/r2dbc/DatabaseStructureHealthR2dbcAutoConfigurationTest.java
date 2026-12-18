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

import io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseStructureHealthR2dbcAutoConfigurationTest extends AutoConfigurationTestBase {

    private static final String TESTCONTAINERS_URL = "r2dbc:tc:postgresql:///demo?TC_IMAGE_TAG=17";
    private static final ConnectionFactoryOptions FULL_OPTIONS = ConnectionFactoryOptions.builder()
        .option(ConnectionFactoryOptions.DRIVER, "postgresql")
        .option(ConnectionFactoryOptions.HOST, "remote-host")
        .option(ConnectionFactoryOptions.PORT, 6432)
        .option(ConnectionFactoryOptions.DATABASE, "demo")
        .build();

    @Test
    void propertiesDefaultValueShouldBeUsed() {
        assertWithTestConfig()
            .run(context -> assertThat(context.getBean(DatabaseStructureHealthR2dbcProperties.class))
                .isInstanceOf(DatabaseStructureHealthR2dbcProperties.class)
                .satisfies(p -> assertThat(p.isEnabled()).isTrue()));
    }

    @Test
    void withoutConnectionFactory() {
        assertWithTestConfig()
            .run(context -> assertThat(context.getBeanDefinitionNames())
                .isNotEmpty()
                .filteredOn(beanNamesFilter)
                .isEmpty());
    }

    @Test
    void withConnectionFactory() {
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=r2dbc:pool:postgresql://localhost:5432/demo")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, FULL_OPTIONS))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, "r2dbc:pool:postgresql://localhost:5432/demo");
            });
    }

    @Test
    void withCustomConnectionFactory() {
        assertWithTestConfig()
            .withPropertyValues("custom.r2dbc.url=r2dbcs:postgresql://localhost:5432/demo",
                "pg.index.health.test.connection-factory-bean-name=customConnectionFactory",
                "pg.index.health.test.r2dbc-url-property-name=custom.r2dbc.url")
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, "r2dbcs:postgresql://localhost:5432/demo");
            });
    }

    @Test
    void withConnectionFactoryButWithoutConnectionString() {
        assertWithTestConfig()
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DATABASE);
            });
    }

    @Test
    void withCustomConnectionFactoryButWithoutConnectionString() {
        assertWithTestConfig()
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
            .withPropertyValues("pg.index.health.test.connection-factory-bean-name=customConnectionFactory",
                "pg.index.health.test.r2dbc-url-property-name=custom.r2dbc.url")
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DATABASE);
            });
    }

    @Test
    void withConnectionFactoryAndEmptyConnectionString() {
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DATABASE);
            });
    }

    @Test
    void withConnectionFactoryAndWrongConnectionString() {
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=r2dbc:mysql://localhost/test")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(this::assertThatBeansAbsent);
    }

    @Test
    void withCustomConnectionFactoryAndWrongConnectionString() {
        assertWithTestConfig()
            .withPropertyValues("custom.r2dbc.url=r2dbc:mysql://localhost/test",
                "pg.index.health.test.connection-factory-bean-name=customConnectionFactory",
                "pg.index.health.test.r2dbc-url-property-name=custom.r2dbc.url")
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
            .run(this::assertThatBeansAbsent);
    }

    @Test
    void withConnectionFactoryAndTestcontainersConnectionString() {
        // Spring Boot creates connection details from the URL property: they contain no host for a Testcontainers URL
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=" + TESTCONTAINERS_URL)
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, ConnectionFactoryOptions.parse(TESTCONTAINERS_URL)))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DATABASE);
            });
    }

    @Test
    void withConnectionDetails() {
        assertWithTestConfig()
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, FULL_OPTIONS))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, "r2dbc:postgresql://remote-host:6432/demo");
            });
    }

    @Test
    void withConnectionDetailsWithoutPortAndDatabase() {
        final ConnectionFactoryOptions options = ConnectionFactoryOptions.builder()
            .option(ConnectionFactoryOptions.HOST, "remote-host")
            .build();
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, options))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, "r2dbc:postgresql://remote-host");
            });
    }

    @Test
    void shouldNotCreateAutoConfigurationWithDisabledProperty() {
        assertWithTestConfig()
            .withPropertyValues("pg.index.health.test.enabled=false")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(this::assertThatBeansAbsent);
    }

    @Test
    void shouldCreateAutoConfigurationWhenPropertyExplicitlySet() {
        assertWithTestConfig()
            .withPropertyValues("pg.index.health.test.enabled=true",
                "spring.r2dbc.url=r2dbc:postgresql://localhost:5432/demo")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(this::assertThatBeansPresent);
    }

    @Test
    void checksAutoConfigurationShouldRunAfterThisAutoConfiguration() {
        final AutoConfiguration annotation = DatabaseStructureChecksAutoConfiguration.class.getAnnotation(AutoConfiguration.class);
        assertThat(annotation)
            .isNotNull();
        assertThat(annotation.afterName())
            .as("The checks need the PgConnection bean created by this autoconfiguration")
            .contains(DatabaseStructureHealthR2dbcAutoConfiguration.class.getName());
    }
}
