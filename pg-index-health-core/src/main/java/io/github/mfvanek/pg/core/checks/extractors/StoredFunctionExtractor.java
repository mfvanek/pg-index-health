/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.checks.extractors;

import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.model.function.StoredFunction;

/**
 * A mapper from raw data to {@link StoredFunction} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.30.0
 */
public final class StoredFunctionExtractor implements DbRowExtractor<StoredFunction> {

    private StoredFunctionExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StoredFunction extractData(final DbRow row) {
        final String functionName = row.getString("function_name");
        final String functionSignature = row.getString("function_signature");
        return StoredFunction.of(functionName, functionSignature);
    }

    /**
     * Creates {@code StoredFunctionExtractor} instance.
     *
     * @return a {@code StoredFunctionExtractor} instance
     */
    public static DbRowExtractor<StoredFunction> of() {
        return new StoredFunctionExtractor();
    }
}
