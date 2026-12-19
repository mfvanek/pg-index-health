/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.r2dbc.config;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.Objects;

/**
 * Configures a PostgreSQL container and an R2DBC connection factory connected to it.
 */
@Configuration(proxyBeanMethods = false)
public class DatabaseConfig {

    /**
     * Constructs a new instance of {@code DatabaseConfig}.
     */
    public DatabaseConfig() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Creates a PostgreSQL container that is started and stopped together with the application context.
     * <p>
     * The PostgreSQL version is taken from the {@code TEST_PG_VERSION} environment variable (19.0 by default).
     * The {@code pg-index-health-testing} module is not used here: it would bring JDBC into the classpath.
     *
     * @return a new {@link PostgreSQLContainer} instance
     */
    @SuppressWarnings({"java:S2095", "java:S1452", "resource"})
    @Bean(initMethod = "start", destroyMethod = "stop")
    public PostgreSQLContainer postgreSQLContainer() {
        final String pgVersion = Objects.requireNonNullElse(System.getenv("TEST_PG_VERSION"), "19.0");
        return new PostgreSQLContainer(DockerImageName.parse("postgres").withTag(pgVersion))
            .withDatabaseName("demo_for_pg_index_health_starter")
            .withUsername("demo_user")
            .withPassword("myUniquePassword")
            .waitingFor(Wait.forListeningPort());
    }

    /**
     * Creates an R2DBC connection factory connected to the PostgreSQL container.
     * <p>
     * Also registers the {@code spring.r2dbc.url} property if it is not set yet.
     *
     * @param postgreSQLContainer the PostgreSQL container to connect to
     * @param environment         the application environment
     * @return a new {@link ConnectionFactory} instance
     */
    @Bean
    public ConnectionFactory connectionFactory(@NonNull final PostgreSQLContainer postgreSQLContainer,
                                               @NonNull final Environment environment) {
        ConfigurableEnvironmentMutator.addR2dbcUrlIfNeed(postgreSQLContainer, environment);
        final ConnectionFactoryOptions options = ConnectionFactoryOptions.parse(ConfigurableEnvironmentMutator.getR2dbcUrl(postgreSQLContainer))
            .mutate()
            .option(ConnectionFactoryOptions.USER, postgreSQLContainer.getUsername())
            .option(ConnectionFactoryOptions.PASSWORD, postgreSQLContainer.getPassword())
            .build();
        return ConnectionFactories.get(options);
    }
}
