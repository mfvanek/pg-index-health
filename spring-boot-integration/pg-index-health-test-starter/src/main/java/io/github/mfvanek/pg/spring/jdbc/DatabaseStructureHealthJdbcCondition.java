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

import io.github.mfvanek.pg.connection.host.JdbcPgUrlParser;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Custom {@link SpringBootCondition} to disable starter when configured a data source to another database (not PostgreSQL).
 */
public class DatabaseStructureHealthJdbcCondition extends SpringBootCondition {

    /**
     * Constructs a new instance of {@code DatabaseStructureHealthJdbcCondition}.
     */
    public DatabaseStructureHealthJdbcCondition() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ConditionOutcome getMatchOutcome(final ConditionContext context, final AnnotatedTypeMetadata metadata) {
        final ConditionMessage.Builder message = ConditionMessage.forCondition("pg.index.health.test PostgreSQL condition");
        final String datasourceUrlPropertyName = getDatasourceUrlPropertyName(context);
        final String jdbcUrl = readProperty(context.getEnvironment(), datasourceUrlPropertyName);
        if (!jdbcUrl.isBlank()) {
            if (jdbcUrl.startsWith(JdbcPgUrlParser.URL_HEADER) || jdbcUrl.startsWith(JdbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX)) {
                return ConditionOutcome.match(message.foundExactly("PostgreSQL connection in " + datasourceUrlPropertyName));
            }
            return ConditionOutcome.noMatch(message.notAvailable("not PostgreSQL connection"));
        }
        return ConditionOutcome.match(message.didNotFind(datasourceUrlPropertyName).items());
    }

    /**
     * Retrieves the value of the given property.
     * <p>
     * Unlike {@link Binder}, it accepts any name, e.g. {@code app.datasource.jdbcUrl} and not only {@code app.datasource.jdbc-url}.
     * Unlike {@link Environment#getProperty(String)}, it does not fail on a placeholder that cannot be resolved:
     * the application may not use the property, e.g. with {@code @ServiceConnection}.
     *
     * @param environment  the environment to get the property from
     * @param propertyName the name of the property
     * @return the value or an empty string if there is no such property
     */
    static String readProperty(final Environment environment, final String propertyName) {
        return environment.resolvePlaceholders("${" + propertyName + ":}");
    }

    private static String getDatasourceUrlPropertyName(final ConditionContext context) {
        return Binder.get(context.getEnvironment())
            .bind("pg.index.health.test.datasource-url-property-name", String.class)
            .orElse(DatabaseStructureHealthJdbcProperties.STANDARD_DATASOURCE_URL_PROPERTY_NAME);
    }
}
