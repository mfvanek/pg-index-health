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
import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.env.Environment;

import java.lang.reflect.Method;

import static io.github.mfvanek.pg.spring.r2dbc.DatabaseStructureHealthR2dbcCondition.readProperty;
import static io.github.mfvanek.pg.spring.r2dbc.DatabaseStructureHealthR2dbcProperties.STANDARD_CONNECTION_FACTORY_BEAN_NAME;

/**
 * Autoconfiguration for using pg-index-health with R2DBC in component/integration tests.
 * <p>
 * The host of the {@link PgConnection} bean is determined in the following order:
 * <ol>
 *     <li>from the {@code R2dbcConnectionDetails} bean (e.g. created by {@code @ServiceConnection}) when the connection factory is created by Spring Boot
 *     and the connection details contain a single host supported by the library; the bean that Spring Boot creates from its own properties is ignored,
 *     and a connection factory declared by the application may not use the connection details at all;</li>
 *     <li>from the R2DBC URL property ({@code spring.r2dbc.url} by default) when it contains a real host;
 *     for a {@code failover} URL with several hosts the primary host is found with the credentials
 *     from the {@code spring.r2dbc.username} and {@code spring.r2dbc.password} properties,
 *     which are required for such a URL (the credentials {@code user:password@} of the URL are not used);</li>
 *     <li>from the database itself (e.g. for a Testcontainers URL {@code r2dbc:tc:postgresql:...}), see {@link R2dbcPgConnection#ofUrl(ConnectionFactory, String, String, String)}.</li>
 * </ol>
 *
 * @author Ivan Vakhrushev
 * @since 0.61.0
 */
@AutoConfiguration(afterName = {
    "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration",
    "org.springframework.boot.r2dbc.autoconfigure.R2dbcInitializationAutoConfiguration"
})
@EnableConfigurationProperties(DatabaseStructureHealthR2dbcProperties.class)
@ConditionalOnClass(value = ConnectionFactory.class, name = "io.r2dbc.postgresql.PostgresqlConnectionFactory")
@Conditional(DatabaseStructureHealthR2dbcCondition.class)
@ConditionalOnProperty(name = "pg.index.health.test.enabled", matchIfMissing = true, havingValue = "true")
public class DatabaseStructureHealthR2dbcAutoConfiguration {

    // Spring Boot R2DBC support is optional, so its classes must not be used here
    private static final String SPRING_BOOT_R2DBC_PACKAGE = "org.springframework.boot.r2dbc.autoconfigure";

    /**
     * Configuration properties for the database structure health check.
     */
    private final DatabaseStructureHealthR2dbcProperties properties;

    /**
     * Constructs a new instance of {@code DatabaseStructureHealthR2dbcAutoConfiguration}.
     *
     * @param properties the {@link DatabaseStructureHealthR2dbcProperties} containing
     *                   the configuration for this autoconfiguration (must not be null)
     */
    public DatabaseStructureHealthR2dbcAutoConfiguration(final DatabaseStructureHealthR2dbcProperties properties) {
        this.properties = properties;
    }

    /**
     * Creates and configures a {@link PgConnection} bean.
     * <p>
     * This bean is created only if:
     * <ul>
     * <li>A {@link ConnectionFactory} bean is available in the application context.</li>
     * <li>No other {@link PgConnection} bean is already defined.</li>
     * </ul>
     * The {@link ConnectionFactory} bean and R2DBC URL property are resolved dynamically
     * based on the configured {@link DatabaseStructureHealthR2dbcProperties}.
     * When the application has no bean with the standard name {@code connectionFactory} and no other name is configured,
     * the unique (or primary) {@link ConnectionFactory} bean is used.
     *
     * @param beanFactory the {@link BeanFactory} instance used to retrieve the {@link ConnectionFactory} bean
     * @param environment the {@link Environment} instance used to resolve the R2DBC URL and credentials properties
     * @return a configured {@link PgConnection} instance
     */
    @Bean
    @ConditionalOnBean(ConnectionFactory.class)
    @ConditionalOnMissingBean
    public PgConnection pgConnection(final BeanFactory beanFactory,
                                     final Environment environment) {
        final String connectionFactoryBeanName = properties.getConnectionFactoryBeanName();
        final boolean standardBeanName = STANDARD_CONNECTION_FACTORY_BEAN_NAME.equals(connectionFactoryBeanName);
        final boolean beanExists = beanFactory.containsBean(connectionFactoryBeanName);
        final ConnectionFactory connectionFactory;
        if (beanExists || !standardBeanName) {
            connectionFactory = beanFactory.getBean(connectionFactoryBeanName, ConnectionFactory.class);
        } else {
            // The application has its own connection factory with another name
            connectionFactory = beanFactory.getBeanProvider(ConnectionFactory.class).getObject();
        }
        // The connection details describe only the connection factory of Spring Boot: the application's own one may connect to another database.
        // With @ServiceConnection the connection factory ignores the URL property: its hosts must not be connected to.
        // getProperty() fails on a placeholder that cannot be resolved, so it is called only for a URL that is used. It prints the URL
        // without the values of other placeholders, so do not resolve the placeholders twice: the values may contain a password
        final String resolvedUrl = isCreatedBySpringBoot(beanFactory, connectionFactoryBeanName) ? ConnectionDetailsUrlResolver.resolve(beanFactory) : null;
        final String r2dbcUrl = resolvedUrl == null ? environment.getProperty(properties.getR2dbcUrlPropertyName(), "") : resolvedUrl;
        return R2dbcPgConnection.ofUrl(connectionFactory, r2dbcUrl,
            readProperty(environment, properties.getR2dbcUsernamePropertyName()), readProperty(environment, properties.getR2dbcPasswordPropertyName()));
    }

    private static boolean isCreatedBySpringBoot(final BeanFactory beanFactory, final String beanName) {
        try {
            final BeanDefinition beanDefinition = ((ConfigurableBeanFactory) beanFactory).getMergedBeanDefinition(beanName);
            final Method factoryMethod = ((RootBeanDefinition) beanDefinition).getResolvedFactoryMethod();
            return factoryMethod != null && SPRING_BOOT_R2DBC_PACKAGE.equals(factoryMethod.getDeclaringClass().getPackageName());
        } catch (NoSuchBeanDefinitionException ex) {
            // The connection factory has another name or is registered as a singleton
            return false;
        }
    }
}
