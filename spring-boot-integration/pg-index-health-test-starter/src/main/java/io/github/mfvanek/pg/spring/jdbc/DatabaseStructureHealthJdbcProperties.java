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

import io.github.mfvanek.pg.model.validation.Validators;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Represents properties for managing pg-index-health-test-starter configuration.
 *
 * @author Ivan Vakhrushev
 * @since 2021.08.29
 */
@ConfigurationProperties(prefix = "pg.index.health.test")
public class DatabaseStructureHealthJdbcProperties {

    /**
     * The standard name of the primary {@link javax.sql.DataSource} bean.
     * <p>
     * This constant is used as the default name when no custom datasource bean name
     * is specified in the configuration.
     * </p>
     */
    public static final String STANDARD_DATASOURCE_BEAN_NAME = "dataSource";

    /**
     * The standard property name for the datasource URL in Spring configuration.
     * <p>
     * This constant is used as the default key for retrieving the datasource URL
     * from the {@link org.springframework.core.env.Environment}.
     * </p>
     */
    public static final String STANDARD_DATASOURCE_URL_PROPERTY_NAME = "spring.datasource.url";

    /**
     * The standard property name for the datasource user name in Spring configuration.
     *
     * @since 0.61.0
     */
    public static final String STANDARD_DATASOURCE_USERNAME_PROPERTY_NAME = "spring.datasource.username";

    /**
     * The standard property name for the datasource password in Spring configuration.
     *
     * @since 0.61.0
     */
    public static final String STANDARD_DATASOURCE_PASSWORD_PROPERTY_NAME = "spring.datasource.password";

    /**
     * Indicates whether the starter is enabled, even if it is present on the classpath.
     * This allows for manual control over autoconfiguration.
     * <p>
     * Default value: {@code true}.
     * </p>
     */
    private final boolean enabled;

    /**
     * The name of the datasource bean to use for health checks.
     * <p>
     * Default value: {@code "dataSource"}.
     * </p>
     */
    private final String datasourceBeanName;

    /**
     * The name of the datasource URL property used in the configuration.
     * <p>
     * Default value: {@code "spring.datasource.url"}.
     * </p>
     */
    private final String datasourceUrlPropertyName;

    /**
     * The name of the datasource user name property used in the configuration.
     * It is read only for a datasource URL with several hosts: to find the primary host among them.
     * <p>
     * Default value: {@code "spring.datasource.username"}.
     * </p>
     */
    private final String datasourceUsernamePropertyName;

    /**
     * The name of the datasource password property used in the configuration.
     * It is read only for a datasource URL with several hosts: to find the primary host among them.
     * <p>
     * Default value: {@code "spring.datasource.password"}.
     * </p>
     */
    private final String datasourcePasswordPropertyName;

    /**
     * Constructs a new instance of {@code DatabaseStructureHealthJdbcProperties} with the specified values.
     *
     * @param enabled                        whether the autoconfiguration is enabled (default: {@code true})
     * @param datasourceBeanName             the name of the datasource bean (default: {@code "dataSource"}; must not be blank)
     * @param datasourceUrlPropertyName      the name of the datasource URL property (default: {@code "spring.datasource.url"}; must not be blank)
     * @param datasourceUsernamePropertyName the name of the datasource user name property
     *                                       (default: {@code "spring.datasource.username"}; must not be blank)
     * @param datasourcePasswordPropertyName the name of the datasource password property
     *                                       (default: {@code "spring.datasource.password"}; must not be blank)
     * @throws IllegalArgumentException if any of the names is blank
     * @since 0.61.0
     */
    public DatabaseStructureHealthJdbcProperties(@DefaultValue("true") final boolean enabled,
                                                 @DefaultValue(STANDARD_DATASOURCE_BEAN_NAME) final String datasourceBeanName,
                                                 @DefaultValue(STANDARD_DATASOURCE_URL_PROPERTY_NAME) final String datasourceUrlPropertyName,
                                                 @DefaultValue(STANDARD_DATASOURCE_USERNAME_PROPERTY_NAME) final String datasourceUsernamePropertyName,
                                                 @DefaultValue(STANDARD_DATASOURCE_PASSWORD_PROPERTY_NAME) final String datasourcePasswordPropertyName) {
        this.enabled = enabled;
        this.datasourceBeanName = Validators.notBlank(datasourceBeanName, "datasourceBeanName");
        this.datasourceUrlPropertyName = Validators.notBlank(datasourceUrlPropertyName, "datasourceUrlPropertyName");
        this.datasourceUsernamePropertyName = Validators.notBlank(datasourceUsernamePropertyName, "datasourceUsernamePropertyName");
        this.datasourcePasswordPropertyName = Validators.notBlank(datasourcePasswordPropertyName, "datasourcePasswordPropertyName");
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
     * Retrieves the name of the datasource bean to be used.
     *
     * @return the name of the datasource bean (default: {@code "dataSource"})
     */
    public String getDatasourceBeanName() {
        return datasourceBeanName;
    }

    /**
     * Retrieves the name of the datasource URL property.
     *
     * @return the name of the datasource URL property (default: {@code "spring.datasource.url"})
     */
    public String getDatasourceUrlPropertyName() {
        return datasourceUrlPropertyName;
    }

    /**
     * Retrieves the name of the datasource user name property.
     *
     * @return the name of the datasource user name property (default: {@code "spring.datasource.username"})
     * @since 0.61.0
     */
    public String getDatasourceUsernamePropertyName() {
        return datasourceUsernamePropertyName;
    }

    /**
     * Retrieves the name of the datasource password property.
     *
     * @return the name of the datasource password property (default: {@code "spring.datasource.password"})
     * @since 0.61.0
     */
    public String getDatasourcePasswordPropertyName() {
        return datasourcePasswordPropertyName;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return DatabaseStructureHealthJdbcProperties.class.getSimpleName() + '{' +
            "enabled=" + enabled +
            ", datasourceBeanName='" + datasourceBeanName + '\'' +
            ", datasourceUrlPropertyName='" + datasourceUrlPropertyName + '\'' +
            ", datasourceUsernamePropertyName='" + datasourceUsernamePropertyName + '\'' +
            ", datasourcePasswordPropertyName='" + datasourcePasswordPropertyName + '\'' +
            '}';
    }
}
