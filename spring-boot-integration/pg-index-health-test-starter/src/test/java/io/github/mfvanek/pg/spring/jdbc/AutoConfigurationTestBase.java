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
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.StandardChecksOnHost;
import io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.sql.DataSource;

import static io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties.STANDARD_DATASOURCE_BEAN_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

abstract class AutoConfigurationTestBase {

    protected static final List<String> EXPECTED_BEANS = Stream.concat(
            Stream.of("pgConnection"),
            getCheckTypes().stream()
                .map(Class::getSimpleName)
                .map(s -> s.substring(0, 1).toLowerCase(Locale.ROOT) + s.substring(1)))
        .toList();

    protected static final Class<?>[] EXPECTED_TYPES = {PgConnection.class, DatabaseCheckOnHost.class};
    protected static final DataSource DATA_SOURCE_MOCK = mock(DataSource.class);

    protected static final String URL_FROM_DETAILS = "jdbc:postgresql://container-host:6432/demo";

    private static final String CUSTOM_DATASOURCE_BEAN_NAME = "customDataSource";
    private static final String OTHER_DATASOURCE_BEAN_NAME = "postgresDataSource";
    private static final String CONNECTION_DETAILS_BEAN_NAME = "jdbcConnectionDetails";

    protected final Predicate<String> beanNamesFilter = b -> !b.startsWith("org.springframework") &&
        !b.startsWith("pg.index.health.test") &&
        !b.endsWith("AutoConfiguration") &&
        !STANDARD_DATASOURCE_BEAN_NAME.equals(b) &&
        !CUSTOM_DATASOURCE_BEAN_NAME.equals(b) &&
        !OTHER_DATASOURCE_BEAN_NAME.equals(b) &&
        !CONNECTION_DETAILS_BEAN_NAME.equals(b);
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

    protected ApplicationContextRunner assertWithTestConfig() {
        return contextRunner.withUserConfiguration(DatabaseStructureHealthJdbcAutoConfiguration.class, DatabaseStructureChecksAutoConfiguration.class);
    }

    protected static <C extends ConfigurableApplicationContext> void initialize(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(STANDARD_DATASOURCE_BEAN_NAME, DataSource.class, () -> DATA_SOURCE_MOCK);
    }

    protected static <C extends ConfigurableApplicationContext> void initializeCustom(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(CUSTOM_DATASOURCE_BEAN_NAME, DataSource.class, () -> DATA_SOURCE_MOCK);
    }

    /**
     * Registers the only data source of the application with a name that is neither standard nor configured.
     */
    protected static <C extends ConfigurableApplicationContext> void initializeWithOtherName(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(OTHER_DATASOURCE_BEAN_NAME, DataSource.class, () -> DATA_SOURCE_MOCK);
    }

    protected static <C extends ConfigurableApplicationContext> void registerConnectionDetails(final C applicationContext, final String jdbcUrl) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        // Not a mock: it cannot be created with a class loader that hides JdbcConnectionDetails
        context.registerBean(CONNECTION_DETAILS_BEAN_NAME, JdbcConnectionDetails.class, () -> new JdbcConnectionDetails() {
            @Override
            public String getUsername() {
                return "demo";
            }

            @Override
            public String getPassword() {
                return "secret";
            }

            @Override
            public String getJdbcUrl() {
                return jdbcUrl;
            }
        });
    }

    /**
     * Registers the connection details that Spring Boot creates from the {@code spring.datasource} properties. Their class is not public.
     */
    protected static <C extends ConfigurableApplicationContext> void registerConnectionDetailsFromProperties(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(DataSourceProperties.class);
        context.registerBeanDefinition(CONNECTION_DETAILS_BEAN_NAME, BeanDefinitionBuilder
            .genericBeanDefinition("org.springframework.boot.jdbc.autoconfigure.PropertiesJdbcConnectionDetails")
            .getBeanDefinition());
    }

    protected void assertThatPgConnectionHasUrl(final ConfigurableApplicationContext context, final String expectedUrl) {
        assertThat(context.getBean("pgConnection", PgConnection.class))
            .satisfies(c -> assertThat(c.getHost().getPgUrl())
                .isEqualTo(expectedUrl));
    }

    protected void assertThatBeansAreNotNullBean(final ConfigurableApplicationContext context) {
        EXPECTED_BEANS.forEach(beanName ->
            assertThatBeanIsNotNullBean(context, beanName));
    }

    protected void assertThatBeanIsNotNullBean(final ConfigurableApplicationContext context, final String beanName) {
        assertThat(context.getBean(beanName))
            .isInstanceOfAny(EXPECTED_TYPES);
    }

    private static List<Class<?>> getCheckTypes() {
        final PgConnection pgConnectionMock = mock(PgConnection.class);
        return new StandardChecksOnHost().apply(pgConnectionMock).stream()
            .<Class<?>>map(Object::getClass)
            .toList();
    }
}
