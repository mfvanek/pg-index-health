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
import io.github.mfvanek.pg.model.table.Table;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("fast")
class TableExtractorTest {

    @Test
    void shouldCreateInstance() {
        assertThat(TableExtractor.of())
            .isNotNull()
            .isInstanceOf(TableExtractor.class);
    }

    @Test
    void extractDataShouldWork() {
        final DbRow row = mock(DbRow.class);
        final DbRowExtractor<@NonNull Table> extractor = TableExtractor.of();
        when(row.getString(anyString())).thenReturn("tst");
        when(row.getLong(anyString())).thenReturn(11L);
        assertThat(extractor.extractData(row))
            .usingRecursiveComparison()
            .isEqualTo(Table.of("tst", 11L));
    }
}
