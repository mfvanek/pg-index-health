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

import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Custom {@link SpringBootCondition} to disable starter when configured an R2DBC connection to another database (not PostgreSQL).
 *
 * @author Ivan Vakhrushev
 * @since 0.61.0
 */
public class DatabaseStructureHealthR2dbcCondition extends SpringBootCondition {

    /**
     * Constructs a new instance of {@code DatabaseStructureHealthR2dbcCondition}.
     */
    public DatabaseStructureHealthR2dbcCondition() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ConditionOutcome getMatchOutcome(final ConditionContext context, final AnnotatedTypeMetadata metadata) {
        final ConditionMessage.Builder message = ConditionMessage.forCondition("pg.index.health.test PostgreSQL R2DBC condition");
        final String r2dbcUrlPropertyName = getR2dbcUrlPropertyName(context);
        final String r2dbcUrl = readProperty(context.getEnvironment(), r2dbcUrlPropertyName);
        if (!r2dbcUrl.isBlank()) {
            if (R2dbcPgUrlParser.supports(r2dbcUrl) || r2dbcUrl.startsWith(R2dbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX)) {
                // The URL itself is not logged: it may contain credentials
                return ConditionOutcome.match(message.foundExactly("PostgreSQL connection in " + r2dbcUrlPropertyName));
            }
            return ConditionOutcome.noMatch(message.notAvailable("not PostgreSQL connection"));
        }
        return ConditionOutcome.match(message.didNotFind(r2dbcUrlPropertyName).items());
    }

    /**
     * Retrieves the value of the given property.
     * <p>
     * Unlike {@link Binder}, it accepts any name, e.g. {@code app.r2dbc.databaseUrl} and not only {@code app.r2dbc.database-url}.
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

    private static String getR2dbcUrlPropertyName(final ConditionContext context) {
        return Binder.get(context.getEnvironment())
            .bind("pg.index.health.test.r2dbc-url-property-name", String.class)
            .orElse(DatabaseStructureHealthR2dbcProperties.STANDARD_R2DBC_URL_PROPERTY_NAME);
    }
}
