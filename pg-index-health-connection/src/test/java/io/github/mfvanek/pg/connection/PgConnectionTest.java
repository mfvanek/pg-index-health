/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection;

import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("fast")
class PgConnectionTest {

    @Test
    void executeQueryWithoutParametersShouldPassEmptyParameters() {
        final PgConnection pgConnection = mock(PgConnection.class);
        final SqlQuery query = SqlQuery.of("select 1 as n");
        final DbRowExtractor<Long> extractor = row -> row.getLong("n");
        when(pgConnection.executeQuery(query, extractor)).thenCallRealMethod();
        when(pgConnection.executeQuery(query, Map.of(), extractor)).thenReturn(List.of(1L));

        assertThat(pgConnection.executeQuery(query, extractor))
            .containsExactly(1L);
        verify(pgConnection).executeQuery(query, Map.of(), extractor);
    }

    @Test
    void executeQueryWithoutTimeoutShouldUseDefaultTimeout() {
        final PgConnection pgConnection = mock(PgConnection.class);
        final SqlQuery query = SqlQuery.of("select :value as n");
        final Map<String, Object> parameters = Map.of("value", 1L);
        final DbRowExtractor<Long> extractor = row -> row.getLong("n");
        when(pgConnection.executeQuery(query, parameters, extractor)).thenCallRealMethod();
        when(pgConnection.executeQuery(query, parameters, extractor, Duration.ofMinutes(2L))).thenReturn(List.of(1L));

        assertThat(pgConnection.executeQuery(query, parameters, extractor))
            .containsExactly(1L);
    }
}
