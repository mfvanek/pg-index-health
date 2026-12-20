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

import io.github.mfvanek.pg.model.validation.Validators;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Represents properties for managing pg-index-health-r2dbc-test-starter configuration.
 *
 * @author Ivan Vakhrushev
 * @since 0.61.0
 */
@ConfigurationProperties(prefix = "pg.index.health.test")
public class DatabaseStructureHealthR2dbcProperties {

    /**
     * The standard name of the primary {@link io.r2dbc.spi.ConnectionFactory} bean.
     */
    public static final String STANDARD_CONNECTION_FACTORY_BEAN_NAME = "connectionFactory";

    /**
     * The standard property name for the R2DBC URL in Spring configuration.
     */
    public static final String STANDARD_R2DBC_URL_PROPERTY_NAME = "spring.r2dbc.url";

    /**
     * The standard property name for the R2DBC user name in Spring configuration.
     */
    public static final String STANDARD_R2DBC_USERNAME_PROPERTY_NAME = "spring.r2dbc.username";

    /**
     * The standard property name for the R2DBC password in Spring configuration.
     */
    public static final String STANDARD_R2DBC_PASSWORD_PROPERTY_NAME = "spring.r2dbc.password";

    /**
     * Indicates whether the starter is enabled, even if it is present on the classpath.
     * This allows for manual control over autoconfiguration.
     * <p>
     * Default value: {@code true}.
     * </p>
     */
    private final boolean enabled;

    /**
     * The name of the connection factory bean to use for health checks.
     * <p>
     * Default value: {@code "connectionFactory"}.
     * </p>
     */
    private final String connectionFactoryBeanName;

    /**
     * The name of the R2DBC URL property used in the configuration.
     * <p>
     * Default value: {@code "spring.r2dbc.url"}.
     * </p>
     */
    private final String r2dbcUrlPropertyName;

    /**
     * The name of the R2DBC user name property used in the configuration.
     * It is read only for a {@code failover} URL with several hosts: to find the primary host among them.
     * <p>
     * Default value: {@code "spring.r2dbc.username"}.
     * </p>
     */
    private final String r2dbcUsernamePropertyName;

    /**
     * The name of the R2DBC password property used in the configuration.
     * It is read only for a {@code failover} URL with several hosts: to find the primary host among them.
     * <p>
     * Default value: {@code "spring.r2dbc.password"}.
     * </p>
     */
    private final String r2dbcPasswordPropertyName;

    /**
     * Constructs a new instance of {@code DatabaseStructureHealthR2dbcProperties} with the specified values.
     *
     * @param enabled                   whether the autoconfiguration is enabled (default: {@code true})
     * @param connectionFactoryBeanName the name of the connection factory bean (default: {@code "connectionFactory"}; must not be blank)
     * @param r2dbcUrlPropertyName      the name of the R2DBC URL property (default: {@code "spring.r2dbc.url"}; must not be blank)
     * @param r2dbcUsernamePropertyName the name of the R2DBC user name property (default: {@code "spring.r2dbc.username"}; must not be blank)
     * @param r2dbcPasswordPropertyName the name of the R2DBC password property (default: {@code "spring.r2dbc.password"}; must not be blank)
     * @throws IllegalArgumentException if any of the names is blank
     */
    public DatabaseStructureHealthR2dbcProperties(@DefaultValue("true") final boolean enabled,
                                                  @DefaultValue(STANDARD_CONNECTION_FACTORY_BEAN_NAME) final String connectionFactoryBeanName,
                                                  @DefaultValue(STANDARD_R2DBC_URL_PROPERTY_NAME) final String r2dbcUrlPropertyName,
                                                  @DefaultValue(STANDARD_R2DBC_USERNAME_PROPERTY_NAME) final String r2dbcUsernamePropertyName,
                                                  @DefaultValue(STANDARD_R2DBC_PASSWORD_PROPERTY_NAME) final String r2dbcPasswordPropertyName) {
        this.enabled = enabled;
        this.connectionFactoryBeanName = Validators.notBlank(connectionFactoryBeanName, "connectionFactoryBeanName");
        this.r2dbcUrlPropertyName = Validators.notBlank(r2dbcUrlPropertyName, "r2dbcUrlPropertyName");
        this.r2dbcUsernamePropertyName = Validators.notBlank(r2dbcUsernamePropertyName, "r2dbcUsernamePropertyName");
        this.r2dbcPasswordPropertyName = Validators.notBlank(r2dbcPasswordPropertyName, "r2dbcPasswordPropertyName");
    }

    /**
     * Determines whether the autoconfiguration is enabled.
     *
     * @return {@code true} if the starter is enabled; {@code false} otherwise
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Retrieves the name of the connection factory bean to be used.
     *
     * @return the name of the connection factory bean (default: {@code "connectionFactory"})
     */
    public String getConnectionFactoryBeanName() {
        return connectionFactoryBeanName;
    }

    /**
     * Retrieves the name of the R2DBC URL property.
     *
     * @return the name of the R2DBC URL property (default: {@code "spring.r2dbc.url"})
     */
    public String getR2dbcUrlPropertyName() {
        return r2dbcUrlPropertyName;
    }

    /**
     * Retrieves the name of the R2DBC user name property.
     *
     * @return the name of the R2DBC user name property (default: {@code "spring.r2dbc.username"})
     */
    public String getR2dbcUsernamePropertyName() {
        return r2dbcUsernamePropertyName;
    }

    /**
     * Retrieves the name of the R2DBC password property.
     *
     * @return the name of the R2DBC password property (default: {@code "spring.r2dbc.password"})
     */
    public String getR2dbcPasswordPropertyName() {
        return r2dbcPasswordPropertyName;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return DatabaseStructureHealthR2dbcProperties.class.getSimpleName() + '{' +
            "enabled=" + enabled +
            ", connectionFactoryBeanName='" + connectionFactoryBeanName + '\'' +
            ", r2dbcUrlPropertyName='" + r2dbcUrlPropertyName + '\'' +
            ", r2dbcUsernamePropertyName='" + r2dbcUsernamePropertyName + '\'' +
            ", r2dbcPasswordPropertyName='" + r2dbcPasswordPropertyName + '\'' +
            '}';
    }
}
