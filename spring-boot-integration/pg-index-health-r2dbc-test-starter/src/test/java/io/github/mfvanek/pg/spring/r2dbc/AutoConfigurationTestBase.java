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
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.StandardChecksOnHost;
import io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import io.r2dbc.spi.Result;
import io.r2dbc.spi.Row;
import io.r2dbc.spi.RowMetadata;
import io.r2dbc.spi.Statement;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcConnectionDetails;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static io.github.mfvanek.pg.spring.r2dbc.DatabaseStructureHealthR2dbcProperties.STANDARD_CONNECTION_FACTORY_BEAN_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

abstract class AutoConfigurationTestBase {

    protected static final List<String> EXPECTED_BEANS = Stream.concat(
            Stream.of("pgConnection"),
            getCheckTypes().stream()
                .map(Class::getSimpleName)
                .map(s -> s.substring(0, 1).toLowerCase(Locale.ROOT) + s.substring(1)))
        .toList();

    protected static final Class<?>[] EXPECTED_TYPES = {PgConnection.class, DatabaseCheckOnHost.class};
    /**
     * The URL of the host that the mocked connection factory returns from the database.
     */
    protected static final String URL_FROM_DATABASE = "r2dbc:postgresql://db-container:5432/demo";
    protected static final ConnectionFactory CONNECTION_FACTORY_MOCK = mockConnectionFactory();
    /**
     * Connection details of a PostgreSQL host that differs from {@link #URL_FROM_DATABASE}.
     */
    protected static final ConnectionFactoryOptions FULL_OPTIONS = ConnectionFactoryOptions.builder()
        .option(ConnectionFactoryOptions.DRIVER, "postgresql")
        .option(ConnectionFactoryOptions.HOST, "remote-host")
        .option(ConnectionFactoryOptions.PORT, 6432)
        .option(ConnectionFactoryOptions.DATABASE, "demo")
        .build();

    private static final String CUSTOM_CONNECTION_FACTORY_BEAN_NAME = "customConnectionFactory";
    private static final String OTHER_CONNECTION_FACTORY_BEAN_NAME = "postgresConnectionFactory";
    private static final String CONNECTION_DETAILS_BEAN_NAME = "r2dbcConnectionDetails";

    protected final Predicate<String> beanNamesFilter = b -> !b.startsWith("org.springframework") &&
        !b.startsWith("pg.index.health.test") &&
        !b.endsWith("AutoConfiguration") &&
        !STANDARD_CONNECTION_FACTORY_BEAN_NAME.equals(b) &&
        !CUSTOM_CONNECTION_FACTORY_BEAN_NAME.equals(b) &&
        !OTHER_CONNECTION_FACTORY_BEAN_NAME.equals(b) &&
        !CONNECTION_DETAILS_BEAN_NAME.equals(b);
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

    protected ApplicationContextRunner assertWithTestConfig() {
        return contextRunner.withUserConfiguration(DatabaseStructureHealthR2dbcAutoConfiguration.class, DatabaseStructureChecksAutoConfiguration.class);
    }

    protected static <C extends ConfigurableApplicationContext> void initialize(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(STANDARD_CONNECTION_FACTORY_BEAN_NAME, ConnectionFactory.class, () -> CONNECTION_FACTORY_MOCK);
    }

    protected static <C extends ConfigurableApplicationContext> void initializeCustom(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(CUSTOM_CONNECTION_FACTORY_BEAN_NAME, ConnectionFactory.class, () -> CONNECTION_FACTORY_MOCK);
    }

    /**
     * Registers the only connection factory of the application with a name that is neither standard nor configured.
     */
    protected static <C extends ConfigurableApplicationContext> void initializeWithOtherName(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(OTHER_CONNECTION_FACTORY_BEAN_NAME, ConnectionFactory.class, () -> CONNECTION_FACTORY_MOCK);
    }

    protected static <C extends ConfigurableApplicationContext> void registerConnectionDetails(final C applicationContext,
                                                                                            final ConnectionFactoryOptions options) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(CONNECTION_DETAILS_BEAN_NAME, R2dbcConnectionDetails.class, () -> () -> options);
    }

    /**
     * Registers the connection details that Spring Boot creates from the {@code spring.r2dbc} properties. Their class is not public.
     */
    protected static <C extends ConfigurableApplicationContext> void registerConnectionDetailsFromProperties(final C applicationContext) {
        final GenericApplicationContext context = (GenericApplicationContext) applicationContext;
        context.registerBean(R2dbcProperties.class);
        context.registerBeanDefinition(CONNECTION_DETAILS_BEAN_NAME, BeanDefinitionBuilder
            .genericBeanDefinition("org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration$PropertiesR2dbcConnectionDetails")
            .getBeanDefinition());
    }

    protected void assertThatBeansPresent(final ConfigurableApplicationContext context) {
        assertThat(context.getBeanDefinitionNames())
            .isNotEmpty()
            .filteredOn(beanNamesFilter)
            .hasSameSizeAs(EXPECTED_BEANS)
            .containsAll(EXPECTED_BEANS);
        EXPECTED_BEANS.forEach(beanName ->
            assertThat(context.getBean(beanName))
                .isInstanceOfAny(EXPECTED_TYPES));
    }

    protected void assertThatBeansAbsent(final ConfigurableApplicationContext context) {
        assertThat(context.getBeansOfType(DatabaseStructureHealthR2dbcProperties.class))
            .isEmpty();
        assertThat(context.getBeanDefinitionNames())
            .isNotEmpty()
            .filteredOn(beanNamesFilter)
            .isEmpty();
    }

    protected void assertThatPgConnectionHasUrl(final ConfigurableApplicationContext context, final String expectedUrl) {
        assertThat(context.getBean("pgConnection", PgConnection.class))
            .isNotNull()
            .satisfies(c -> assertThat(c.getHost().getPgUrl())
                .isEqualTo(expectedUrl));
    }

    private static List<Class<?>> getCheckTypes() {
        final PgConnection pgConnectionMock = mock(PgConnection.class);
        return new StandardChecksOnHost().apply(pgConnectionMock).stream()
            .<Class<?>>map(Object::getClass)
            .toList();
    }

    /**
     * Creates a mock of {@link ConnectionFactory} that returns the server address from {@link #URL_FROM_DATABASE} for any query.
     */
    @SuppressWarnings("unchecked")
    private static ConnectionFactory mockConnectionFactory() {
        final Row row = mock(Row.class);
        when(row.get("server_address", String.class)).thenReturn("db-container");
        when(row.get("port", Long.class)).thenReturn(5432L);
        when(row.get("database_name", String.class)).thenReturn("demo");
        final Result result = mock(Result.class);
        when(result.map(any(BiFunction.class))).thenAnswer(invocation -> {
            final BiFunction<Row, RowMetadata, ?> mapper = invocation.getArgument(0);
            return Mono.just(mapper.apply(row, mock(RowMetadata.class)));
        });
        final Statement statement = mock(Statement.class);
        doReturn(Mono.just(result)).when(statement).execute();
        final Connection connection = mock(Connection.class);
        when(connection.createStatement(anyString())).thenReturn(statement);
        doReturn(Mono.empty()).when(connection).close();
        final ConnectionFactory connectionFactory = mock(ConnectionFactory.class);
        doReturn(Mono.just(connection)).when(connectionFactory).create();
        return connectionFactory;
    }
}
