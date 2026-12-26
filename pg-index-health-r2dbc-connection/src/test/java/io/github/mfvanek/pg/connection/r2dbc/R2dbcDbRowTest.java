/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.r2dbc;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import io.github.mfvanek.pg.connection.r2dbc.factory.R2dbcPgConnectionFactory;
import io.github.mfvanek.pg.connection.r2dbc.support.R2dbcAwareTestBase;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class R2dbcDbRowTest extends R2dbcAwareTestBase {

    private static final SqlQuery VALUES_QUERY = SqlQuery.of("""
        select
            'abc'::text as string_value,
            'pg_class'::name as name_value,
            null::text as null_string,
            42::bigint as long_value,
            7::integer as integer_value,
            3::smallint as smallint_value,
            3000000000::oid as oid_value,
            null::bigint as null_long,
            12.5::numeric as numeric_value,
            0.25::double precision as double_value,
            1.5::real as real_value,
            null::numeric as null_double,
            true as boolean_value,
            null::boolean as null_boolean,
            array['a', 'b']::text[] as array_value,
            array[]::text[] as empty_array,
            null::text[] as null_array,
            '2025-01-02 03:04:05+00'::timestamptz as timestamp_value,
            'infinity'::timestamptz as infinity_value,
            '-infinity'::timestamptz as negative_infinity_value,
            null::timestamptz as null_timestamp""");

    @Test
    void shouldReadNotNullValues() {
        final List<Object> values = readFirstRow(row -> List.of(
            row.getString("string_value"),
            row.getString("name_value"),
            row.getLong("long_value"),
            row.getLong("integer_value"),
            row.getLong("smallint_value"),
            row.getLong("oid_value"),
            row.getDouble("numeric_value"),
            row.getDouble("double_value"),
            row.getDouble("real_value"),
            row.getDouble("integer_value"),
            row.getDouble("oid_value"),
            row.getBoolean("boolean_value"),
            Objects.requireNonNull(row.getObject("timestamp_value", OffsetDateTime.class)),
            Objects.requireNonNull(row.getObject("infinity_value", OffsetDateTime.class)),
            Objects.requireNonNull(row.getObject("negative_infinity_value", OffsetDateTime.class)),
            Objects.requireNonNull(row.getObject("string_value", String.class))));
        assertThat(values)
            .containsExactly("abc", "pg_class", 42L, 7L, 3L, 3_000_000_000L, 12.5, 0.25, 1.5, 7.0, 3.0e9, Boolean.TRUE,
                OffsetDateTime.parse("2025-01-02T03:04:05Z"), OffsetDateTime.MAX, OffsetDateTime.MIN, "abc");
    }

    @Test
    void shouldReadArrays() {
        final List<String[]> values = readFirstRow(row -> List.of(row.getStringArray("array_value"), row.getStringArray("empty_array")));
        assertThat(values)
            .satisfiesExactly(
                a -> assertThat(a).containsExactly("a", "b"),
                a -> assertThat(a).isEmpty());
    }

    @Test
    void shouldReadNullValuesAsJdbcDoes() {
        final List<Object> values = readFirstRow(row -> List.of(
            row.getLong("null_long"),
            row.getDouble("null_double"),
            row.getBoolean("null_boolean"),
            Optional.ofNullable(row.getObject("null_timestamp", OffsetDateTime.class))));
        assertThat(values)
            .containsExactly(0L, 0.0, Boolean.FALSE, Optional.empty());
    }

    @Test
    void shouldThrowExceptionOnNullStringOrArray() {
        assertThatThrownBy(() -> readFirstRow(row -> row.getString("null_string")))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("Column null_string cannot be null");
        assertThatThrownBy(() -> readFirstRow(row -> row.getStringArray("null_array")))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("Column null_array cannot be null");
    }

    @Test
    void shouldRethrowDriverExceptionOnUnknownColumn() {
        assertThatThrownBy(() -> readFirstRow(row -> row.getString("unknown")))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessageContaining("unknown");
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void shouldThrowExceptionOnNullRow() {
        assertThatThrownBy(() -> R2dbcDbRow.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("row cannot be null");
    }

    @Test
    void shouldReadTimestampWithUtcOffsetRegardlessOfSessionTimeZone() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        final PgConnection connection = new R2dbcPgConnectionFactory()
            .forUrl(getR2dbcUrl() + "?timeZone=Asia/Tokyo", credentials.getUserName(), credentials.getPassword());
        final SqlQuery query = SqlQuery.of("select current_setting('TimeZone') as time_zone, '2025-01-02 03:04:05+00'::timestamptz as timestamp_value");
        assertThat(connection.executeQuery(query, row -> row.getString("time_zone") + ' ' + row.getObject("timestamp_value", OffsetDateTime.class)))
            .containsExactly("Asia/Tokyo 2025-01-02T03:04:05Z");
    }

    private static <T> T readFirstRow(final DbRowExtractor<T> extractor) {
        final List<T> result = getR2dbcPgConnection().executeQuery(VALUES_QUERY, extractor);
        assertThat(result)
            .hasSize(1);
        return result.get(0);
    }
}
