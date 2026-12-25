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
import io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection;
import io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class DatabaseStructureHealthJdbcAutoConfigurationTest extends AutoConfigurationTestBase {

    @Test
    void propertiesDefaultValueShouldBeUsed() {
        assertWithTestConfig()
            .run(context -> assertThat(context.getBean(DatabaseStructureHealthJdbcProperties.class))
                .isInstanceOf(DatabaseStructureHealthJdbcProperties.class)
                .satisfies(p -> assertThat(p.isEnabled()).isTrue()));
    }

    @Test
    void withoutDataSource() {
        assertWithTestConfig()
            .run(context -> assertThat(context.getBeanDefinitionNames())
                .isNotEmpty()
                .filteredOn(beanNamesFilter)
                .isEmpty());
    }

    @Test
    void withDataSource() {
        // The bean with the standard name is used even when the application has other data sources
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatBeansAreNotNullBean(context);
            });
    }

    @Test
    void withDataSourceWithOtherName() {
        // The connection details are ignored: Spring Boot does not create them for a data source of the application
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432")
            .withInitializer(AutoConfigurationTestBase::initializeWithOtherName)
            .withInitializer(c -> registerConnectionDetails(c, URL_FROM_DETAILS))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatBeansAreNotNullBean(context);
                assertThatPgConnectionHasUrl(context, "jdbc:postgresql://localhost:5432");
            });
    }

    @Test
    void withConnectionDetails() {
        // With @ServiceConnection the properties are not used: their hosts must not be connected to, and their placeholders may be unresolvable
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://${UNKNOWN_HOST}:5432,host-2:5432/demo",
                "spring.datasource.username=${UNKNOWN_USER}",
                "spring.datasource.password=${UNKNOWN_PASSWORD}")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, URL_FROM_DETAILS))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatPgConnectionHasUrl(context, URL_FROM_DETAILS);
            });
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "jdbc:postgresql://[::1]:49153/demo",
        "jdbc:postgresql://container-host:80/demo"
    })
    void withConnectionDetailsWithUnsupportedHost(final String urlFromDetails) {
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(c -> registerConnectionDetails(c, urlFromDetails))
            .run(context -> assertThatPgConnectionHasUrl(context, "jdbc:postgresql://localhost:5432"));
    }

    @Test
    void withConnectionDetailsCreatedFromProperties() {
        // The configured URL property takes precedence over spring.datasource.url, from which Spring Boot creates the connection details
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://spring-host:5432/demo",
                "custom.datasource.url=jdbc:postgresql://custom-host:5432/demo",
                "pg.index.health.test.datasource-url-property-name=custom.datasource.url")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .withInitializer(AutoConfigurationTestBase::registerConnectionDetailsFromProperties)
            .run(context -> assertThatPgConnectionHasUrl(context, "jdbc:postgresql://custom-host:5432/demo"));
    }

    @Test
    void withConnectionDetailsCreatedFromPropertiesButWithoutConnectionString() throws SQLException {
        try (Connection connectionMock = mock(Connection.class)) {
            setMocks(connectionMock);

            // An XA data source does not need spring.datasource.url: its connection details throw an exception instead of returning a URL
            assertWithTestConfig()
                .withInitializer(AutoConfigurationTestBase::initialize)
                .withInitializer(AutoConfigurationTestBase::registerConnectionDetailsFromProperties)
                .run(this::assertThatPgConnectionIsValid);
        }
    }

    @Test
    void withUnresolvablePlaceholderInConnectionString() {
        // The error must not contain values of other placeholders
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://${UNKNOWN_HOST}:5432/demo?password=${DB_PASSWORD}",
                "DB_PASSWORD=secret")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> assertThat(context)
                .getFailure()
                .hasStackTraceContaining("Could not resolve placeholder 'UNKNOWN_HOST' in value \"jdbc:postgresql://${UNKNOWN_HOST}:5432/demo?password=${DB_PASSWORD}\""));
    }

    @Test
    void withEscapedPlaceholderInConnectionString() {
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432/demo?password=\\${x}")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> assertThatPgConnectionHasUrl(context, "jdbc:postgresql://localhost:5432/demo?password=${x}"));
    }

    @Test
    void withMissingCustomDataSource() {
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432",
                "pg.index.health.test.datasource-bean-name=customDataSource")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> assertThat(context)
                .getFailure()
                .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class)
                .hasStackTraceContaining("No bean named 'customDataSource' available"));
    }

    @Test
    void withDataSourceAndConnectionStringWithMultipleHosts() {
        // Hosts of a connection string to replicas cannot be primary
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:postgresql://host-1:5432,host-2:5432/demo?targetServerType=secondary",
                "spring.datasource.username=demo",
                "spring.datasource.password=secret")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> assertThat(context)
                .getFailure()
                .hasRootCauseInstanceOf(NoSuchElementException.class)
                .hasStackTraceContaining("Primary host not found among [host-1:5432, host-2:5432]"));
    }

    @Test
    void shouldPassCredentialsFromConfiguredProperties() {
        final String multiHostUrl = "jdbc:postgresql://host-1:5432,host-2:5432/demo?targetServerType=primary";
        final PgConnection pgConnection = mock(PgConnection.class);
        try (MockedStatic<JdbcPgConnection> jdbcPgConnection = mockStatic(JdbcPgConnection.class)) {
            jdbcPgConnection.when(() -> JdbcPgConnection.ofUrl(any(), any(), any(), any()))
                .thenReturn(pgConnection);

            assertWithTestConfig()
                .withPropertyValues("spring.datasource.url=" + multiHostUrl,
                    "spring.datasource.username=demo",
                    "spring.datasource.password=secret")
                .withInitializer(AutoConfigurationTestBase::initialize)
                .run(context -> assertThat(context.getBean(PgConnection.class)).isSameAs(pgConnection));
            jdbcPgConnection.verify(() -> JdbcPgConnection.ofUrl(any(), eq(multiHostUrl), eq("demo"), eq("secret")));

            assertWithTestConfig()
                .withPropertyValues("spring.datasource.url=" + multiHostUrl,
                    "custom.datasource.username=custom-user",
                    "custom.datasource.password=custom-secret",
                    "pg.index.health.test.datasource-username-property-name=custom.datasource.username",
                    "pg.index.health.test.datasource-password-property-name=custom.datasource.password")
                .withInitializer(AutoConfigurationTestBase::initialize)
                .run(context -> assertThat(context.getBean(PgConnection.class)).isSameAs(pgConnection));
            jdbcPgConnection.verify(() -> JdbcPgConnection.ofUrl(any(), eq(multiHostUrl), eq("custom-user"), eq("custom-secret")));
        }
    }

    @Test
    void shouldPassCredentialsFromConnectionDetails() {
        final String multiHostUrl = "jdbc:postgresql://host-1:5432,host-2:5432/demo?targetServerType=primary";
        final PgConnection pgConnection = mock(PgConnection.class);
        try (MockedStatic<JdbcPgConnection> jdbcPgConnection = mockStatic(JdbcPgConnection.class)) {
            jdbcPgConnection.when(() -> JdbcPgConnection.ofUrl(any(), eq(multiHostUrl), eq("demo"), eq("secret")))
                .thenReturn(pgConnection);

            assertWithTestConfig()
                .withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432",
                    "spring.datasource.username=other-user",
                    "spring.datasource.password=other-secret")
                .withInitializer(AutoConfigurationTestBase::initialize)
                .withInitializer(c -> registerConnectionDetails(c, multiHostUrl))
                .run(context -> assertThat(context.getBean(PgConnection.class)).isSameAs(pgConnection));
        }
    }

    @Test
    void withCustomDataSource() {
        assertWithTestConfig()
            .withPropertyValues("custom.datasource.jdbcUrl=jdbc:postgresql://localhost:5432",
                "pg.index.health.test.datasource-bean-name=customDataSource",
                "pg.index.health.test.datasource-url-property-name=custom.datasource.jdbcUrl")
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
            .withInitializer(c -> registerConnectionDetails(c, URL_FROM_DETAILS))
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatBeansAreNotNullBean(context);
                assertThatPgConnectionHasUrl(context, "jdbc:postgresql://localhost:5432");
            });
    }

    @Test
    void withDataSourceButWithoutConnectionString() throws SQLException {
        try (Connection connectionMock = mock(Connection.class)) {
            setMocks(connectionMock);

            assertWithTestConfig()
                .withInitializer(AutoConfigurationTestBase::initialize)
                .run(context -> {
                    assertThatBeansPresent(context);
                    assertThatBeansAreNotNullBean(context);
                    assertThatPgConnectionIsValid(context);
                });
        }
    }

    @Test
    void withCustomDataSourceButWithoutConnectionString() throws SQLException {
        try (Connection connectionMock = mock(Connection.class)) {
            setMocks(connectionMock);

            assertWithTestConfig()
                .withInitializer(AutoConfigurationTestBase::initializeCustom)
                .withPropertyValues("pg.index.health.test.datasource-bean-name=customDataSource",
                    "pg.index.health.test.datasource-url-property-name=custom.datasource.url")
                .run(context -> {
                    assertThatBeansPresent(context);
                    assertThatBeansAreNotNullBean(context);
                    assertThatPgConnectionIsValid(context);
                });
        }
    }

    @Test
    void withDataSourceAndEmptyConnectionString() throws SQLException {
        try (Connection connectionMock = mock(Connection.class)) {
            setMocks(connectionMock);

            assertWithTestConfig()
                .withPropertyValues("spring.datasource.url=")
                .withInitializer(AutoConfigurationTestBase::initialize)
                .run(context -> {
                    assertThatBeansPresent(context);
                    assertThatBeansAreNotNullBean(context);
                    assertThatPgConnectionIsValid(context);
                });
        }
    }

    @Test
    void withCustomDataSourceAndEmptyConnectionString() throws SQLException {
        try (Connection connectionMock = mock(Connection.class)) {
            setMocks(connectionMock);

            assertWithTestConfig()
                .withPropertyValues("custom.datasource.url=",
                    "pg.index.health.test.datasource-bean-name=customDataSource",
                    "pg.index.health.test.datasource-url-property-name=custom.datasource.url")
                .withInitializer(AutoConfigurationTestBase::initializeCustom)
                .run(context -> {
                    assertThatBeansPresent(context);
                    assertThatBeansAreNotNullBean(context);
                    assertThatPgConnectionIsValid(context);
                });
        }
    }

    @Test
    void withDataSourceAndWrongConnectionString() {
        assertWithTestConfig()
            .withPropertyValues("spring.datasource.url=jdbc:mysql://localhost/test")
            .withInitializer(AutoConfigurationTestBase::initialize)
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
    void withCustomDataSourceAndWrongConnectionString() {
        assertWithTestConfig()
            .withPropertyValues("custom.datasource.url=jdbc:mysql://localhost/test",
                "pg.index.health.test.datasource-bean-name=customDataSource",
                "pg.index.health.test.datasource-url-property-name=custom.datasource.url")
            .withInitializer(AutoConfigurationTestBase::initializeCustom)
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
    void withDataSourceAndTestcontainersConnectionString() throws SQLException {
        try (Connection connectionMock = mock(Connection.class)) {
            setMocks(connectionMock);

            // The connection details contain no real host for a Testcontainers URL
            assertWithTestConfig()
                .withPropertyValues("spring.datasource.url=jdbc:tc:postgresql:17.6:///test")
                .withInitializer(AutoConfigurationTestBase::initialize)
                .withInitializer(c -> registerConnectionDetails(c, "jdbc:tc:postgresql:17.6:///test"))
                .run(context -> {
                    assertThatBeansPresent(context);
                    assertThatBeansAreNotNullBean(context);
                    assertThatPgConnectionIsValid(context);
                });
        }
    }

    @Test
    void shouldNotCreateAutoConfigurationWithDisabledProperty() {
        assertWithTestConfig()
            .withPropertyValues("pg.index.health.test.enabled=false")
            .withInitializer(AutoConfigurationTestBase::initialize)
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
    void shouldCreateAutoConfigurationWhenPropertyExplicitlySet() {
        assertWithTestConfig()
            .withPropertyValues("pg.index.health.test.enabled=true",
                "spring.datasource.url=jdbc:postgresql://localhost:5432")
            .withInitializer(AutoConfigurationTestBase::initialize)
            .run(context -> {
                assertThatBeansPresent(context);
                assertThatBeansAreNotNullBean(context);
            });
    }

    @Test
    void withDataSourceAndExceptionWhileObtainingUrlFromMetadata() throws SQLException {
        try (Connection connectionMock = mock(Connection.class)) {
            when(DATA_SOURCE_MOCK.getConnection())
                .thenReturn(connectionMock);
            when(connectionMock.getMetaData())
                .thenThrow(SQLException.class);

            final ApplicationContextRunner contextRunner = assertWithTestConfig()
                .withInitializer(AutoConfigurationTestBase::initialize);
            assertThatThrownBy(() -> contextRunner.run(this::assertThatPgConnectionIsValid))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("""
                    Unstarted application context org.springframework.boot.test.context.assertj.AssertableApplicationContext[\
                    startupFailure=org.springframework.beans.factory.BeanCreationException] failed to start""")
                .hasStackTraceContaining("Factory method 'pgConnection' threw exception with message: null");
        }
    }

    @Test
    void checksAutoConfigurationShouldRunAfterThisAutoConfiguration() {
        final AutoConfiguration annotation = DatabaseStructureChecksAutoConfiguration.class.getAnnotation(AutoConfiguration.class);
        assertThat(annotation)
            .isNotNull();
        assertThat(annotation.afterName())
            .as("The checks need the PgConnection bean created by this autoconfiguration")
            .contains(DatabaseStructureHealthJdbcAutoConfiguration.class.getName());
    }

    private void assertThatBeansPresent(final ConfigurableApplicationContext context) {
        assertThat(context.getBeanDefinitionNames())
            .isNotEmpty()
            .filteredOn(beanNamesFilter)
            .hasSameSizeAs(EXPECTED_BEANS)
            .containsAll(EXPECTED_BEANS);
    }

    private void assertThatPgConnectionIsValid(final ConfigurableApplicationContext context) {
        assertThat(context.getBean("pgConnection", PgConnection.class))
            .isNotNull()
            .satisfies(c -> assertThat(c.getHost())
                .isEqualTo(PgHostImpl.ofUrl("jdbc:postgresql://192.168.1.1:6432")));
    }

    private void setMocks(final Connection connectionMock) throws SQLException {
        when(DATA_SOURCE_MOCK.getConnection())
            .thenReturn(connectionMock);
        final DatabaseMetaData metaDataMock = mock(DatabaseMetaData.class);
        when(connectionMock.getMetaData())
            .thenReturn(metaDataMock);
        when(metaDataMock.getURL())
            .thenReturn("jdbc:postgresql://192.168.1.1:6432");
    }
}
