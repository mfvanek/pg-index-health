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
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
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
        final String r2dbcUrl = getR2dbcUrl(context, r2dbcUrlPropertyName);
        if (r2dbcUrl != null && !r2dbcUrl.isBlank()) {
            if (R2dbcPgUrlParser.supports(r2dbcUrl) || r2dbcUrl.startsWith(R2dbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX)) {
                // The URL itself is not logged: it may contain credentials
                return ConditionOutcome.match(message.foundExactly("PostgreSQL connection in " + r2dbcUrlPropertyName));
            }
            return ConditionOutcome.noMatch(message.notAvailable("not PostgreSQL connection"));
        }
        return ConditionOutcome.match(message.didNotFind(r2dbcUrlPropertyName).items());
    }

    @Nullable
    private static String getR2dbcUrl(final ConditionContext context,
                                      final String r2dbcUrlPropertyName) {
        return Binder.get(context.getEnvironment())
            .bind(r2dbcUrlPropertyName, String.class)
            .orElse(null);
    }

    private static String getR2dbcUrlPropertyName(final ConditionContext context) {
        return Binder.get(context.getEnvironment())
            .bind("pg.index.health.test.r2dbc-url-property-name", String.class)
            .orElse(DatabaseStructureHealthR2dbcProperties.STANDARD_R2DBC_URL_PROPERTY_NAME);
    }
}
