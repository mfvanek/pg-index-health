/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring; // TODO try to rename package with jdbc suffix

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;

import static io.github.mfvanek.pg.spring.DatabaseStructureHealthProperties.STANDARD_DATASOURCE_BEAN_NAME;

/**
 * Autoconfiguration for using pg-index-health in component/integration tests.
 *
 * @author Ivan Vakhrushev
 * @since 0.3.1
 */
@AutoConfiguration(afterName = {
    "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
    "org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration"
})
@EnableConfigurationProperties(DatabaseStructureHealthProperties.class)
@ConditionalOnClass(value = DataSource.class, name = "org.postgresql.Driver")
@Conditional(DatabaseStructureHealthCondition.class)
@ConditionalOnProperty(name = "pg.index.health.test.enabled", matchIfMissing = true, havingValue = "true")
public class DatabaseStructureHealthAutoConfiguration {

    private static final String USERNAME_PROPERTY_NAME = "spring.datasource.username";
    private static final String PASSWORD_PROPERTY_NAME = "spring.datasource.password";

    /**
     * Configuration properties for the database structure health check.
     */
    private final DatabaseStructureHealthProperties properties;

    /**
     * Constructs a new instance of {@code DatabaseStructureHealthAutoConfiguration}.
     *
     * @param properties the {@link DatabaseStructureHealthProperties} containing
     *                   the configuration for this autoconfiguration (must not be null)
     */
    public DatabaseStructureHealthAutoConfiguration(final DatabaseStructureHealthProperties properties) {
        this.properties = properties;
    }

    /**
     * Creates and configures a {@link PgConnection} bean.
     * <p>
     * This bean is created only if:
     * <ul>
     * <li>A {@link DataSource} bean is available in the application context.</li>
     * <li>No other {@link PgConnection} bean is already defined.</li>
     * </ul>
     * The {@link DataSource} bean and database URL property are resolved dynamically
     * based on the configured {@link DatabaseStructureHealthProperties}.
     * When the application has no bean with the standard name {@code dataSource} and no other name is configured,
     * the unique (or primary) {@link DataSource} bean is used.
     * For a database URL with several hosts, the primary host is found with the credentials
     * from the {@code spring.datasource.username} and {@code spring.datasource.password} properties.
     *
     * @param beanFactory the {@link BeanFactory} instance used to retrieve the {@link DataSource} bean
     * @param environment the {@link Environment} instance used to resolve the database URL and credentials properties
     * @return a configured {@link PgConnection} instance
     */
    @Bean
    @ConditionalOnBean(DataSource.class)
    @ConditionalOnMissingBean
    public PgConnection pgConnection(final BeanFactory beanFactory,
                                     final Environment environment) {
        final String datasourceBeanName = properties.getDatasourceBeanName();
        final DataSource dataSource;
        if (beanFactory.containsBean(datasourceBeanName) || !STANDARD_DATASOURCE_BEAN_NAME.equals(datasourceBeanName)) {
            dataSource = beanFactory.getBean(datasourceBeanName, DataSource.class);
        } else {
            // The application has its own data source with another name
            dataSource = beanFactory.getBeanProvider(DataSource.class).getObject();
        }
        final String databaseUrl = environment.getProperty(properties.getDatasourceUrlPropertyName());
        return JdbcPgConnection.ofUrl(dataSource, databaseUrl,
            environment.getProperty(USERNAME_PROPERTY_NAME), environment.getProperty(PASSWORD_PROPERTY_NAME));
    }
}
