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
import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class QueryParametersTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(QueryParameters.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void shouldThrowExceptionWhenPassedInvalidData() {
        assertThatThrownBy(() -> QueryParameters.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("ctx cannot be null");
    }

    @Test
    void shouldTakeValuesFromContext() {
        final PgContext ctx = PgContext.of("custom", 15.0, 25.0);
        assertThat(QueryParameters.of(ctx))
            .containsOnly(
                Map.entry("schema_name_param", "custom"),
                Map.entry("bloat_percentage_threshold", 15.0),
                Map.entry("remaining_percentage_threshold", 25.0));
    }
}
