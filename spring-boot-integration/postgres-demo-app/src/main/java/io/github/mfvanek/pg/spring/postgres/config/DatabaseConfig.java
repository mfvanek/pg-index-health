/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.mfvanek.pg.testing.PostgresVersionHolder;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;

/**
 * Configures a PostgreSQL container and a datasource connected to it.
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
     *
     * @return a new {@link PostgreSQLContainer} instance
     */
    @SuppressWarnings({"java:S2095", "java:S1452", "resource"})
    @Bean(initMethod = "start", destroyMethod = "stop")
    public PostgreSQLContainer postgreSQLContainer() {
        final String pgVersion = PostgresVersionHolder.forSingleNode().getVersion();
        return new PostgreSQLContainer(DockerImageName.parse("postgres").withTag(pgVersion))
            .withDatabaseName("demo_for_pg_index_health_starter")
            .withUsername("demo_user")
            .withPassword("myUniquePassword")
            .waitingFor(Wait.forListeningPort());
    }

    /**
     * Creates a datasource connected to the PostgreSQL container.
     * <p>
     * Also registers the {@code spring.datasource.url} property if it is not set yet.
     *
     * @param postgreSQLContainer the PostgreSQL container to connect to
     * @param environment         the application environment
     * @return a new {@link DataSource} instance
     */
    @Bean
    public DataSource dataSource(@NonNull final PostgreSQLContainer postgreSQLContainer,
                                 @NonNull final Environment environment) {
        ConfigurableEnvironmentMutator.addDatasourceUrlIfNeed(postgreSQLContainer, environment);
        final HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(postgreSQLContainer.getJdbcUrl());
        hikariConfig.setUsername(postgreSQLContainer.getUsername());
        hikariConfig.setPassword(postgreSQLContainer.getPassword());
        return new HikariDataSource(hikariConfig);
    }
}
