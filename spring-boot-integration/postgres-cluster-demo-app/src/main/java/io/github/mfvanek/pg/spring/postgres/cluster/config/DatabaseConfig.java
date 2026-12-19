/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.cluster.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.mfvanek.pg.testing.PostgreSqlClusterWrapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;
import javax.sql.DataSource;

/**
 * Configures a PostgreSQL cluster (primary and standby) and a datasource connected to it via a multi-host URL.
 */
@Configuration(proxyBeanMethods = false)
public class DatabaseConfig {

    /**
     * The name of the property with the datasource URL.
     */
    public static final String DATASOURCE_URL_PROP_NAME = "spring.datasource.url";

    /**
     * The name of the property with the datasource user name.
     */
    public static final String DATASOURCE_USERNAME_PROP_NAME = "spring.datasource.username";

    /**
     * The name of the property with the datasource password.
     */
    public static final String DATASOURCE_PASSWORD_PROP_NAME = "spring.datasource.password";

    /**
     * Constructs a new instance of {@code DatabaseConfig}.
     */
    public DatabaseConfig() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Creates a PostgreSQL cluster that is started together with the application context and stopped with it.
     *
     * @return a new {@link PostgreSqlClusterWrapper} instance with started containers
     */
    @SuppressWarnings({"java:S2095", "resource"})
    @Bean(destroyMethod = "close")
    public PostgreSqlClusterWrapper postgreSqlCluster() {
        return PostgreSqlClusterWrapper.builder().build();
    }

    /**
     * Creates a datasource connected to the primary node of the cluster via a multi-host URL
     * ({@code jdbc:postgresql://host-1:port-1,host-2:port-2/db?targetServerType=primary...}).
     * <p>
     * Also registers this URL and the credentials as the {@code spring.datasource.url}, {@code spring.datasource.username}
     * and {@code spring.datasource.password} properties.
     *
     * @param cluster     the PostgreSQL cluster to connect to
     * @param environment the application environment
     * @return a new {@link DataSource} instance
     */
    @Bean
    public DataSource dataSource(final PostgreSqlClusterWrapper cluster,
                                 final ConfigurableEnvironment environment) {
        final String commonUrlToPrimary = cluster.getCommonUrlToPrimary();
        environment.getPropertySources().addFirst(new MapPropertySource("connectionString",
            Map.of(DATASOURCE_URL_PROP_NAME, commonUrlToPrimary,
                DATASOURCE_USERNAME_PROP_NAME, cluster.getUsername(),
                DATASOURCE_PASSWORD_PROP_NAME, cluster.getPassword())));
        final HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(commonUrlToPrimary);
        hikariConfig.setUsername(cluster.getUsername());
        hikariConfig.setPassword(cluster.getPassword());
        return new HikariDataSource(hikariConfig);
    }
}
