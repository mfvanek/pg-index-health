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
import org.springframework.core.io.ResourceLoader;
import org.springframework.util.ClassUtils;

import javax.sql.DataSource;

import static io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcCondition.readProperty;
import static io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties.STANDARD_DATASOURCE_BEAN_NAME;

/**
 * Autoconfiguration for using pg-index-health in component/integration tests.
 * <p>
 * The host of the {@link PgConnection} bean is determined in the following order:
 * <ol>
 *     <li>from the {@code JdbcConnectionDetails} bean of Spring Boot (e.g. created by {@code @ServiceConnection})
 *     when the standard {@code dataSource} bean is used;</li>
 *     <li>from the database URL property ({@code spring.datasource.url} by default);</li>
 *     <li>from the connection metadata when there is no real host in the URL (e.g. in a Testcontainers URL {@code jdbc:tc:postgresql:...}),
 *     see {@link JdbcPgConnection#ofUrl(DataSource, String, String, String)}.</li>
 * </ol>
 * For a URL with several hosts, the primary host is found with the credentials
 * from the {@code spring.datasource.username} and {@code spring.datasource.password} properties. They are required for such a URL,
 * but the driver prefers the {@code user} and {@code password} parameters of the URL to them.
 *
 * @author Ivan Vakhrushev
 * @since 0.3.1
 */
@AutoConfiguration(afterName = {
    "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
    "org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration"
})
@EnableConfigurationProperties(DatabaseStructureHealthJdbcProperties.class)
@ConditionalOnClass(value = DataSource.class, name = "org.postgresql.Driver")
@Conditional(DatabaseStructureHealthJdbcCondition.class)
@ConditionalOnProperty(name = "pg.index.health.test.enabled", matchIfMissing = true, havingValue = "true")
public class DatabaseStructureHealthJdbcAutoConfiguration {

    /**
     * Configuration properties for the database structure health check.
     */
    private final DatabaseStructureHealthJdbcProperties properties;

    /**
     * Constructs a new instance of {@code DatabaseStructureHealthJdbcAutoConfiguration}.
     *
     * @param properties the {@link DatabaseStructureHealthJdbcProperties} containing
     *                   the configuration for this autoconfiguration (must not be null)
     */
    public DatabaseStructureHealthJdbcAutoConfiguration(final DatabaseStructureHealthJdbcProperties properties) {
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
     * based on the configured {@link DatabaseStructureHealthJdbcProperties}.
     * When the application has no bean with the standard name {@code dataSource} and no other name is configured,
     * the unique (or primary) {@link DataSource} bean is used.
     *
     * @param beanFactory    the {@link BeanFactory} instance used to retrieve the {@link DataSource} bean
     * @param environment    the {@link Environment} instance used to resolve the database URL and credentials properties
     * @param resourceLoader the {@link ResourceLoader} instance used to check whether Spring Boot JDBC support is present
     * @return a configured {@link PgConnection} instance
     */
    @Bean
    @ConditionalOnBean(DataSource.class)
    @ConditionalOnMissingBean
    public PgConnection pgConnection(final BeanFactory beanFactory,
                                     final Environment environment,
                                     final ResourceLoader resourceLoader) {
        final String datasourceBeanName = properties.getDatasourceBeanName();
        final boolean standardBeanName = STANDARD_DATASOURCE_BEAN_NAME.equals(datasourceBeanName);
        final boolean beanExists = beanFactory.containsBean(datasourceBeanName);
        final DataSource dataSource;
        if (beanExists || !standardBeanName) {
            dataSource = beanFactory.getBean(datasourceBeanName, DataSource.class);
        } else {
            // The application has its own data source with another name
            dataSource = beanFactory.getBeanProvider(DataSource.class).getObject();
        }
        // Spring Boot creates the connection details only for its own data source
        final boolean useConnectionDetails = beanExists && standardBeanName;
        final String databaseUrl = resolveDatabaseUrl(readProperty(environment, properties.getDatasourceUrlPropertyName()), useConnectionDetails, beanFactory, resourceLoader);
        // A placeholder that cannot be resolved is an error only in the URL that is used
        return JdbcPgConnection.ofUrl(dataSource, environment.resolveRequiredPlaceholders(databaseUrl),
            readProperty(environment, properties.getDatasourceUsernamePropertyName()), readProperty(environment, properties.getDatasourcePasswordPropertyName()));
    }

    private static String resolveDatabaseUrl(final String databaseUrl,
                                             final boolean useConnectionDetails,
                                             final BeanFactory beanFactory,
                                             final ResourceLoader resourceLoader) {
        if (!useConnectionDetails || !ClassUtils.isPresent(ConnectionDetailsUrlResolver.CONNECTION_DETAILS_CLASS_NAME, resourceLoader.getClassLoader())) {
            return databaseUrl;
        }
        // With @ServiceConnection the data source ignores the URL property: its hosts must not be connected to
        return ConnectionDetailsUrlResolver.resolve(beanFactory)
            .orElse(databaseUrl);
    }
}
