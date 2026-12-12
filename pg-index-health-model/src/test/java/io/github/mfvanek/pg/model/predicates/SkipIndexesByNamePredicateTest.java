/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.predicates;

import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.column.ColumnWithSerialType;
import io.github.mfvanek.pg.model.column.PgColumnType;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.index.DuplicatedIndexes;
import io.github.mfvanek.pg.model.index.Index;
import io.github.mfvanek.pg.model.index.IndexWithColumns;
import io.github.mfvanek.pg.model.sequence.SequenceState;
import io.github.mfvanek.pg.model.table.Table;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class SkipIndexesByNamePredicateTest {

    @SuppressWarnings("DataFlowIssue")
    @Test
    void shouldThrowExceptionWhenInvalidDataPassed() {
        assertThatThrownBy(() -> SkipIndexesByNamePredicate.ofNames(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("rawIndexNameToSkip cannot be null");

        assertThatThrownBy(() -> SkipIndexesByNamePredicate.ofNames(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("rawIndexNameToSkip cannot be blank");

        assertThatThrownBy(() -> SkipIndexesByNamePredicate.ofNames("   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("rawIndexNameToSkip cannot be blank");

        assertThatThrownBy(() -> SkipIndexesByNamePredicate.ofDefault(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("rawNamesToSkip cannot be null");

        assertThatThrownBy(() -> SkipIndexesByNamePredicate.of(null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("ctx cannot be null");

        final PgContext ctx = PgContext.ofDefault();
        assertThatThrownBy(() -> SkipIndexesByNamePredicate.of(ctx, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("rawNamesToSkip cannot be null");

        assertThatThrownBy(() -> SkipIndexesByNamePredicate.ofNames(ctx, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("rawIndexNameToSkip cannot be null");

        assertThatThrownBy(() -> SkipIndexesByNamePredicate.ofNames(ctx, ""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("rawIndexNameToSkip cannot be blank");

        assertThatThrownBy(() -> SkipIndexesByNamePredicate.ofNames(ctx, "   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("rawIndexNameToSkip cannot be blank");
    }

    @Test
    void shouldNotCastObjectsWhenExclusionsIsEmpty() {
        final Index mockIndex = mock(Index.class);
        assertThat(SkipIndexesByNamePredicate.ofDefault(List.of()))
            .accepts(mockIndex);
        verify(mockIndex, never()).getIndexName();
    }

    @Test
    void shouldWorkForSingleItem() {
        assertThat(SkipIndexesByNamePredicate.ofNames("i2"))
            .accepts(Table.of("t"))
            .accepts(Index.of("t1", "i1"))
            .accepts(DuplicatedIndexes.of(
                indexOf("t1", "i1"),
                indexOf("t1", "i3")))
            .rejects(Index.of("t2", "i2"))
            .rejects(Index.of("t2", "I2"))
            .rejects(DuplicatedIndexes.of(
                indexOf("t1", "i1"),
                indexOf("t1", "i2")));

        final PgContext ctx = PgContext.of("CUSTOM");
        assertThat(SkipIndexesByNamePredicate.ofNames(ctx, "I2"))
            .accepts(Table.of("custom.t"))
            .accepts(Index.of("custom.t1", "custom.i1"))
            .accepts(DuplicatedIndexes.of(
                indexOf("custom.t1", "custom.i1"),
                indexOf("custom.t1", "custom.i3")))
            .rejects(Index.of("custom.t2", "custom.i2"))
            .rejects(Index.of("custom.T2", "custom.I2"))
            .rejects(DuplicatedIndexes.of(
                indexOf("custom.t1", "custom.i1"),
                indexOf("custom.t1", "custom.i2")));
    }

    @Test
    void shouldWorkForMultipleItems() {
        final PgContext ctx = PgContext.ofDefault();
        assertThat(SkipIndexesByNamePredicate.ofDefault(Set.of("i1", "I2")))
            .accepts(Table.of("t"))
            .accepts(SequenceState.of("s11", "int", 80.0))
            .accepts(ColumnWithSerialType.of(ctx, "t", "c", false, PgColumnType.SERIAL, "s1"))
            .accepts(DuplicatedIndexes.of(
                indexOf("t1", "i"),
                indexOf("t1", "i3")))
            .rejects(Index.of("t1", "i1"))
            .rejects(Index.of("t2", "i1"))
            .rejects(Index.of("T2", "I2"))
            .rejects(DuplicatedIndexes.of(
                indexOf("t1", "i1"),
                indexOf("t1", "i2")));

        assertThat(SkipIndexesByNamePredicate.ofNames("i1", "I2", "i1"))
            .accepts(Index.of("t1", "i3"))
            .rejects(Index.of("t1", "i1"))
            .rejects(Index.of("T2", "I2"));

        final PgContext customCtx = PgContext.of("custom");
        assertThat(SkipIndexesByNamePredicate.ofNames(customCtx, "i1", "I2"))
            .accepts(Index.of("custom.t1", "custom.i3"))
            .accepts(Index.of("t1", "i1"))
            .rejects(Index.of("custom.t1", "custom.i1"))
            .rejects(Index.of("custom.t2", "custom.i2"));
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldWorkWithCustomSchema(final String schemaName) {
        final PgContext ctx = PgContext.of(schemaName);
        assertThat(SkipIndexesByNamePredicate.of(ctx, Set.of("i1", "i2")))
            .accepts(Table.of(ctx, "t"))
            .accepts(Index.of(ctx, "t1", "i11"))
            .rejects(Index.of(ctx, "t2", "i2"));
    }

    private static IndexWithColumns indexOf(final String tableName, final String indexName) {
        return IndexWithColumns.of(Index.of(tableName, indexName, 1L), Column.of(tableName, "c", false, "integer"));
    }
}
