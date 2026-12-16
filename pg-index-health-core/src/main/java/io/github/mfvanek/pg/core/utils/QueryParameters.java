/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.utils;

import io.github.mfvanek.pg.model.context.PgContext;

import java.util.Map;
import java.util.Objects;

/**
 * Named parameters that are available to the SQL queries of checks.
 * <p>
 * Their values are taken from a {@link PgContext}; a query may use any subset of them.
 *
 * @author Ivan Vakhrushev
 * @see io.github.mfvanek.pg.connection.query.SqlQuery
 * @since 0.61.0
 */
public final class QueryParameters {

    /**
     * The name of the parameter with the schema name: {@code :schema_name_param}.
     */
    public static final String SCHEMA_NAME = "schema_name_param";

    /**
     * The name of the parameter with the bloat percentage threshold: {@code :bloat_percentage_threshold}.
     */
    public static final String BLOAT_PERCENTAGE_THRESHOLD = "bloat_percentage_threshold";

    /**
     * The name of the parameter with the remaining percentage threshold: {@code :remaining_percentage_threshold}.
     */
    public static final String REMAINING_PERCENTAGE_THRESHOLD = "remaining_percentage_threshold";

    private QueryParameters() {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the values of all named parameters available to the SQL queries of checks from the given context.
     *
     * @param ctx the context of the check; must not be null
     * @return an unmodifiable map from the parameter name to its value; never null
     */
    public static Map<String, Object> of(final PgContext ctx) {
        Objects.requireNonNull(ctx, "ctx cannot be null");
        return Map.of(
            SCHEMA_NAME, ctx.getSchemaName(),
            BLOAT_PERCENTAGE_THRESHOLD, ctx.getBloatPercentageThreshold(),
            REMAINING_PERCENTAGE_THRESHOLD, ctx.getRemainingPercentageThreshold());
    }
}
