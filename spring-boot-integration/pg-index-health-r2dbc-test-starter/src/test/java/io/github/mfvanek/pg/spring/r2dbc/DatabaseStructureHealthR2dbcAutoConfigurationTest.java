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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.r2dbc.R2dbcPgConnection;
import io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

class DatabaseStructureHealthR2dbcAutoConfigurationTest extends AutoConfigurationTestBase {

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
        // The bean with the standard name is used even when the application has other connection factories
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=r2dbc:pool:postgresql://localhost:5432/demo")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, "r2dbc:pool:postgresql://localhost:5432/demo");
            });
    }

    @Test
    void withConnectionFactoryWithOtherName() {
        // The connection details are ignored: Spring Boot does not create them for a connection factory of the application
        assertWithTestConfig()
            .withInitializer(AutoConfigurationTestBase::initializeWithOtherName)
            .withInitializer(c -> registerConnectionDetails(c, FULL_OPTIONS))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DATABASE);
            });
    }

    @Test
    void withUnresolvablePlaceholderInConnectionString() {
        // The error must not contain values of other placeholders
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=r2dbc:postgresql://app:${DB_PASSWORD}@${UNKNOWN_HOST}:5432/demo",
                "DB_PASSWORD=secret")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> assertThat(context)
                .getFailure()
                .hasStackTraceContaining("Could not resolve placeholder 'UNKNOWN_HOST' in value \"r2dbc:postgresql://app:${DB_PASSWORD}@${UNKNOWN_HOST}:5432/demo\""));
    }

    @Test
    void withEscapedPlaceholderInConnectionString() {
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=r2dbc:postgresql://app:\\${x}@localhost:5432/demo")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> assertThatPgConnectionHasUrl(context, "r2dbc:postgresql://app:${x}@localhost:5432/demo"));
    }

    @Test
    void withMissingCustomConnectionFactory() {
        assertWithTestConfig()
            .withPropertyValues("pg.index.health.test.connection-factory-bean-name=customConnectionFactory")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> assertThat(context)
                .getFailure()
                .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class)
                .hasStackTraceContaining("No bean named 'customConnectionFactory' available"));
    }

    @Test
    void withConnectionFactoryAndFailoverConnectionString() {
        // The connection details are ignored because they contain several hosts.
        // Hosts of a connection string to replicas cannot be primary
        final String failoverUrl = "r2dbc:postgresql:failover://demo@host-1:5432,host-2:5432/demo?targetServerType=secondary";
        assertWithSpringBootConnectionFactory()
            .withPropertyValues("spring.r2dbc.url=" + failoverUrl,
                "spring.r2dbc.password=secret")
            .withInitializer(c -> registerConnectionDetails(c, ConnectionFactoryOptions.parse(failoverUrl)))
            .run(context -> assertThat(context)
                .getFailure()
                .hasRootCauseInstanceOf(NoSuchElementException.class)
                .hasStackTraceContaining("Primary host not found among [host-1:5432, host-2:5432]"));
    }

    @Test
    void shouldPassCredentialsFromConfiguredProperties() {
        final String failoverUrl = "r2dbc:postgresql:failover://host-1:5432,host-2:5432/demo?targetServerType=primary";
        final PgConnection pgConnection = mock(PgConnection.class);
        try (MockedStatic<R2dbcPgConnection> r2dbcPgConnection = mockStatic(R2dbcPgConnection.class)) {
            r2dbcPgConnection.when(() -> R2dbcPgConnection.ofUrl(any(), any(), any(), any()))
                .thenReturn(pgConnection);

            assertWithTestConfig()
                .withPropertyValues("spring.r2dbc.url=" + failoverUrl,
                    "spring.r2dbc.username=demo",
                    "spring.r2dbc.password=secret")
                .withInitializer(AutoConfigurationTestBase::initialize)
                .run(context -> assertThat(context.getBean(PgConnection.class)).isSameAs(pgConnection));
            r2dbcPgConnection.verify(() -> R2dbcPgConnection.ofUrl(any(), eq(failoverUrl), eq("demo"), eq("secret")));

            assertWithTestConfig()
                .withPropertyValues("spring.r2dbc.url=" + failoverUrl,
                    "custom.r2dbc.username=custom-user",
                    "custom.r2dbc.password=custom-secret",
                    "pg.index.health.test.r2dbc-username-property-name=custom.r2dbc.username",
                    "pg.index.health.test.r2dbc-password-property-name=custom.r2dbc.password")
                .withInitializer(AutoConfigurationTestBase::initialize)
                .run(context -> assertThat(context.getBean(PgConnection.class)).isSameAs(pgConnection));
            r2dbcPgConnection.verify(() -> R2dbcPgConnection.ofUrl(any(), eq(failoverUrl), eq("custom-user"), eq("custom-secret")));
        }
    }

    @Test
    void withCustomConnectionFactory() {
        assertWithTestConfig()
            .withPropertyValues("custom.r2dbc.databaseUrl=r2dbcs:postgresql://localhost:5432/demo",
                "pg.index.health.test.connection-factory-bean-name=customConnectionFactory",
                "pg.index.health.test.r2dbc-url-property-name=custom.r2dbc.databaseUrl")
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
        // The connection details describe the standard connection factory, so they are ignored for a custom one
        assertWithTestConfig()
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
            .withInitializer(c -> registerConnectionDetails(c, FULL_OPTIONS))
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
        assertWithTestConfig()
            .withPropertyValues("spring.r2dbc.url=r2dbc:tc:postgresql:///demo?TC_IMAGE_TAG=17")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DATABASE);
            });
    }

    @Test
    void withConnectionDetails() {
        // With @ServiceConnection the properties are not used: their hosts must not be connected to, and their placeholders may be unresolvable
        // (except for spring.r2dbc.url: Spring Boot itself reads it)
        assertWithSpringBootConnectionFactory()
            .withPropertyValues("spring.r2dbc.url=r2dbc:postgresql:failover://host-1:5432,host-2:5432/demo",
                "spring.r2dbc.username=${UNKNOWN_USER}",
                "spring.r2dbc.password=${UNKNOWN_PASSWORD}")
            .withInitializer(c -> registerConnectionDetails(c, FULL_OPTIONS))
            .run(context -> assertThatPgConnectionHasUrl(context, "r2dbc:postgresql://remote-host:6432/demo"));
    }

    @Test
    void withConnectionDetailsAndConnectionFactoryOfApplication() {
        // The application's own connection factory may connect to another database than the container with @ServiceConnection
        assertWithSpringBootConnectionFactory()
            .withUserConfiguration(ConnectionFactoryOfApplication.class)
            .withPropertyValues("spring.r2dbc.url=r2dbc:postgresql://localhost:5432/demo")
            .withInitializer(c -> registerConnectionDetails(c, FULL_OPTIONS))
            .run(context -> assertThatPgConnectionHasUrl(context, "r2dbc:postgresql://localhost:5432/demo"));
    }

    @Test
    void withConnectionDetailsCreatedFromProperties() {
        // The URL property is used as is
        final String r2dbcUrl = "r2dbcs:postgresql://replica:5432/demo?targetServerType=secondary";
        assertWithSpringBootConnectionFactory()
            .withPropertyValues("spring.r2dbc.url=" + r2dbcUrl)
            .run(context -> assertThatPgConnectionHasUrl(context, r2dbcUrl));
    }

    @Test
    void withConnectionDetailsCreatedFromPropertiesAndCustomConnectionString() {
        // The configured URL property takes precedence over spring.r2dbc.url, from which Spring Boot creates the connection details
        assertWithSpringBootConnectionFactory()
            .withPropertyValues("spring.r2dbc.url=r2dbc:postgresql://spring-host:5432/demo",
                "custom.r2dbc.url=r2dbc:postgresql://custom-host:5432/demo",
                "pg.index.health.test.r2dbc-url-property-name=custom.r2dbc.url")
            .run(context -> assertThatPgConnectionHasUrl(context, "r2dbc:postgresql://custom-host:5432/demo"));
    }

    @Test
    void withConnectionDetailsWithoutPortAndDatabase() {
        final ConnectionFactoryOptions options = ConnectionFactoryOptions.parse("r2dbc:postgresql://demo@remote-host");
        assertWithSpringBootConnectionFactory()
            .withPropertyValues("spring.r2dbc.url=")
            .withInitializer(c -> registerConnectionDetails(c, options))
            .run(context -> assertThatPgConnectionHasUrl(context, "r2dbc:postgresql://remote-host"));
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

    @Configuration(proxyBeanMethods = false)
    static class ConnectionFactoryOfApplication {

        @Bean
        ConnectionFactory connectionFactory() {
            return ConnectionFactories.get(FULL_OPTIONS);
        }
    }
}
