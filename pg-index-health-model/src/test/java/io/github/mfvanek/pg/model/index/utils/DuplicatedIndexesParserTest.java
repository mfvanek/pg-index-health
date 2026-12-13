/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.index.utils;

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import io.github.mfvanek.pg.model.table.Table;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DuplicatedIndexesParserTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(DuplicatedIndexesParser.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void combineShouldThrowExceptionOnInvalidArguments() {
        assertThatThrownBy(() -> DuplicatedIndexesParser.combine(null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("firstObject cannot be null");

        final Table first = Table.of("t1", 1L);
        assertThatThrownBy(() -> DuplicatedIndexesParser.combine(first, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("secondObject cannot be null");

        final Table second = Table.of("t2", 1L);
        final Table third = Table.of("t3", 1L);
        assertThatThrownBy(() -> DuplicatedIndexesParser.combine(first, second, third, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("otherObjects cannot contain nulls");
    }

    @Test
    void combineShouldWork() {
        final Table first = Table.of("t1", 1L);
        final Table second = Table.of("t2", 1L);
        final Table third = Table.of("t3", 1L);

        assertThat(DuplicatedIndexesParser.combine(first, second, third))
            .hasSize(3)
            .containsExactly(first, second, third);
    }
}
