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
import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.constraint.ForeignKey;
import io.github.mfvanek.pg.model.constraint.ForeignKeyCycle;
import io.github.mfvanek.pg.model.context.PgContext;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("fast")
class ForeignKeyCycleExtractorTest {

    private final DbRowExtractor<@NonNull ForeignKeyCycle> extractor = ForeignKeyCycleExtractor.of();

    @Test
    void shouldCreateInstance() {
        assertThat(extractor)
            .isNotNull()
            .isInstanceOf(ForeignKeyCycleExtractor.class);
    }

    @Test
    void shouldExtractCycleOfSingleColumnForeignKeys() {
        final PgContext ctx = PgContext.ofDefault();
        final DbRow row = prepare(
            List.of("t1", "t2"),
            List.of("fk", "fk"),
            List.of("col1,true,integer", "col2,false,integer"));
        assertThat(extractor.extractData(row))
            .usingRecursiveComparison()
            .isEqualTo(ForeignKeyCycle.of(
                ForeignKey.ofInteger(ctx, "t1", "fk", "col1"),
                ForeignKey.ofNullableInteger(ctx, "t2", "fk", "col2")));
    }

    @Test
    void shouldGroupColumnsOfMulticolumnForeignKeys() {
        final PgContext ctx = PgContext.ofDefault();
        final DbRow row = prepare(
            List.of("t1", "t1", "t2", "t3", "t3", "t3"),
            List.of("c1", "c1", "c2", "c3", "c3", "c3"),
            List.of("a,true,integer", "b,false,integer", "c,true,integer", "d,true,integer", "e,true,integer", "f,false,integer"));
        assertThat(extractor.extractData(row))
            .usingRecursiveComparison()
            .isEqualTo(ForeignKeyCycle.of(
                ForeignKey.of(ctx, "t1", "c1", Column.ofInteger(ctx, "t1", "a"), Column.ofNullableInteger(ctx, "t1", "b")),
                ForeignKey.ofInteger(ctx, "t2", "c2", "c"),
                ForeignKey.of(ctx, "t3", "c3",
                    Column.ofInteger(ctx, "t3", "d"), Column.ofInteger(ctx, "t3", "e"), Column.ofNullableInteger(ctx, "t3", "f"))));
    }

    @Test
    void shouldNotMergeDifferentForeignKeysOfTheSameTable() {
        final DbRow row = prepare(
            List.of("t1", "t1", "t2"),
            List.of("c1", "c2", "c3"),
            List.of("a,true,integer", "b,true,integer", "c,true,integer"));
        assertThatThrownBy(() -> extractor.extractData(row))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Table name must not be repeated within a cycle");
    }

    @Test
    void shouldThrowExceptionWhenArraysHaveDifferentLength() {
        final DbRow rowWithFewerConstraints = prepare(
            List.of("t1", "t2"),
            List.of("c1"),
            List.of("a,true,integer", "b,true,integer"));
        assertThatThrownBy(() -> extractor.extractData(rowWithFewerConstraints))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Arrays table_names, constraint_names and columns must have the same length");

        final DbRow rowWithFewerColumns = prepare(
            List.of("t1", "t2"),
            List.of("c1", "c2"),
            List.of("a,true,integer"));
        assertThatThrownBy(() -> extractor.extractData(rowWithFewerColumns))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Arrays table_names, constraint_names and columns must have the same length");
    }

    @Test
    void shouldThrowExceptionOnEmptyArrays() {
        final DbRow row = prepare(List.of(), List.of(), List.of());
        assertThatThrownBy(() -> extractor.extractData(row))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("foreignKeys should contain at least two items");
    }

    private static DbRow prepare(final List<String> tableNames, final List<String> constraintNames, final List<String> columns) {
        final DbRow row = mock(DbRow.class);
        when(row.getStringArray(ForeignKeyCycleExtractor.TABLE_NAMES)).thenReturn(tableNames.toArray(String[]::new));
        when(row.getStringArray(ForeignKeyCycleExtractor.CONSTRAINT_NAMES)).thenReturn(constraintNames.toArray(String[]::new));
        when(row.getStringArray("columns")).thenReturn(columns.toArray(String[]::new));
        return row;
    }
}
