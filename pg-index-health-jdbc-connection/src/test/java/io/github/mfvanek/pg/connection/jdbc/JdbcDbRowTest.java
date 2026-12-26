/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.jdbc;

import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.jdbc.support.DatabaseAwareTestBase;
import io.github.mfvanek.pg.connection.query.DbRow;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JdbcDbRowTest extends DatabaseAwareTestBase {

    private static final String VALUES_QUERY = """
        select
            'abc'::text as string_value,
            null::text as null_string,
            42::bigint as long_value,
            7::integer as integer_value,
            3000000000::oid as oid_value,
            null::bigint as null_long,
            12.5::numeric as numeric_value,
            0.25::double precision as double_value,
            null::numeric as null_double,
            true as boolean_value,
            null::boolean as null_boolean,
            array['a', 'b']::text[] as array_value,
            array[]::text[] as empty_array,
            null::text[] as null_array,
            '2025-01-02 03:04:05+00'::timestamptz as timestamp_value,
            'infinity'::timestamptz as infinity_value,
            '-infinity'::timestamptz as negative_infinity_value,
            null::timestamptz as null_timestamp""";

    @Test
    void shouldReadNotNullValues() throws SQLException {
        withFirstRow(VALUES_QUERY, row -> {
            assertThat(row.getString("string_value"))
                .isEqualTo("abc");
            assertThat(row.getLong("long_value"))
                .isEqualTo(42L);
            assertThat(row.getLong("integer_value"))
                .isEqualTo(7L);
            assertThat(row.getLong("oid_value"))
                .isEqualTo(3_000_000_000L);
            assertThat(row.getDouble("numeric_value"))
                .isEqualTo(12.5);
            assertThat(row.getDouble("double_value"))
                .isEqualTo(0.25);
            assertThat(row.getBoolean("boolean_value"))
                .isTrue();
            assertThat(row.getStringArray("array_value"))
                .containsExactly("a", "b");
            assertThat(row.getStringArray("empty_array"))
                .isEmpty();
            assertThat(row.getObject("timestamp_value", OffsetDateTime.class))
                .isEqualTo(OffsetDateTime.of(2025, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC));
            assertThat(row.getObject("infinity_value", OffsetDateTime.class))
                .isEqualTo(OffsetDateTime.MAX);
            assertThat(row.getObject("negative_infinity_value", OffsetDateTime.class))
                .isEqualTo(OffsetDateTime.MIN);
        });
    }

    @Test
    void shouldReadNullValuesAsJdbcDoes() throws SQLException {
        withFirstRow(VALUES_QUERY, row -> {
            assertThat(row.getLong("null_long"))
                .isZero();
            assertThat(row.getDouble("null_double"))
                .isZero();
            assertThat(row.getBoolean("null_boolean"))
                .isFalse();
            assertThat(row.getObject("null_timestamp", OffsetDateTime.class))
                .isNull();
        });
    }

    @Test
    void shouldThrowExceptionOnNullStringOrArray() throws SQLException {
        withFirstRow(VALUES_QUERY, row -> {
            assertThatThrownBy(() -> row.getString("null_string"))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Column null_string cannot be null");
            assertThatThrownBy(() -> row.getStringArray("null_array"))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Column null_array cannot be null");
        });
    }

    @Test
    void shouldWrapSqlExceptionOnUnknownColumn() throws SQLException {
        withFirstRow(VALUES_QUERY, row -> {
            assertThatThrownBy(() -> row.getString("unknown"))
                .isInstanceOf(PgSqlException.class)
                .hasCauseInstanceOf(SQLException.class)
                .hasMessageContaining("unknown")
                .hasFieldOrPropertyWithValue("sqlState", "42703");
            assertThatThrownBy(() -> row.getLong("unknown"))
                .isInstanceOf(PgSqlException.class)
                .hasCauseInstanceOf(SQLException.class)
                .hasMessageContaining("unknown");
            assertThatThrownBy(() -> row.getDouble("unknown"))
                .isInstanceOf(PgSqlException.class)
                .hasCauseInstanceOf(SQLException.class)
                .hasMessageContaining("unknown");
            assertThatThrownBy(() -> row.getBoolean("unknown"))
                .isInstanceOf(PgSqlException.class)
                .hasCauseInstanceOf(SQLException.class)
                .hasMessageContaining("unknown");
            assertThatThrownBy(() -> row.getStringArray("unknown"))
                .isInstanceOf(PgSqlException.class)
                .hasCauseInstanceOf(SQLException.class)
                .hasMessageContaining("unknown");
            assertThatThrownBy(() -> row.getObject("unknown", OffsetDateTime.class))
                .isInstanceOf(PgSqlException.class)
                .hasCauseInstanceOf(SQLException.class)
                .hasMessageContaining("unknown");
        });
    }

    @Test
    void shouldReadCurrentRowWhenReusedAcrossRows() throws SQLException {
        try (Connection connection = getDataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select n, 'row' || n as name from generate_series(1, 3) as n")) {
            final DbRow row = JdbcDbRow.of(resultSet);
            final List<String> names = new ArrayList<>();
            while (resultSet.next()) {
                names.add(row.getString("name") + ":" + row.getLong("n"));
            }
            assertThat(names)
                .containsExactly("row1:1", "row2:2", "row3:3");
        }
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void shouldThrowExceptionOnNullResultSet() {
        assertThatThrownBy(() -> JdbcDbRow.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("resultSet cannot be null");
    }

    @SuppressWarnings("PMD.CheckResultSet")
    private static void withFirstRow(final String sqlQuery, final Consumer<DbRow> action) throws SQLException {
        try (Connection connection = getDataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sqlQuery)) {
            assertThat(resultSet.next())
                .isTrue();
            action.accept(JdbcDbRow.of(resultSet));
        }
    }
}
