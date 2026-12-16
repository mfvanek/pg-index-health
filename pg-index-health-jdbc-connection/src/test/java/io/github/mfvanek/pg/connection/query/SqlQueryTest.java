/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.query;

import nl.jqno.equalsverifier.EqualsVerifier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class SqlQueryTest {

    private static final String SQL = "select * from t where a = :first::text and b = :second and c = :first";

    @SuppressWarnings("ConstantConditions")
    @Test
    void shouldThrowExceptionWhenPassedInvalidData() {
        assertThatThrownBy(() -> SqlQuery.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("sql cannot be null");
        assertThatThrownBy(() -> SqlQuery.of("  "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("sql cannot be blank");

        final SqlQuery query = SqlQuery.of(SQL);
        assertThatThrownBy(() -> query.render(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("markers cannot be null");
        assertThatThrownBy(() -> query.resolveParameterValues(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("parameters cannot be null");
    }

    @Test
    void shouldKeepOriginalSqlAndParameterNamesInOrderOfOccurrence() {
        final SqlQuery query = SqlQuery.of(SQL);
        assertThat(query.getSql())
            .isEqualTo(SQL);
        assertThat(query.getParameterNames())
            .containsExactly("first", "second", "first")
            .isUnmodifiable();
    }

    @Test
    void shouldRenderEveryOccurrenceWithItsOwnMarker() {
        final SqlQuery query = SqlQuery.of(SQL);
        assertThat(query.render(BindMarkers.QUESTION_MARK))
            .isEqualTo("select * from t where a = ?::text and b = ? and c = ?");
        assertThat(query.render(BindMarkers.DOLLAR_NUMBERED))
            .isEqualTo("select * from t where a = $1::text and b = $2 and c = $3");
    }

    @Test
    void shouldRenderQueryWithoutParametersAsIs() {
        final SqlQuery query = SqlQuery.of("select ':first', 1::int -- :second");
        assertThat(query.getParameterNames())
            .isEmpty();
        assertThat(query.render(BindMarkers.QUESTION_MARK))
            .isEqualTo("select ':first', 1::int -- :second");
        assertThat(query.render(BindMarkers.DOLLAR_NUMBERED))
            .isEqualTo("select ':first', 1::int -- :second");
    }

    @Test
    void shouldResolveParameterValuesInOrderOfOccurrence() {
        final SqlQuery query = SqlQuery.of(SQL);
        assertThat(query.resolveParameterValues(Map.of("first", "a", "second", 2L, "unused", 3.0)))
            .containsExactly("a", 2L, "a")
            .isUnmodifiable();
        assertThat(SqlQuery.of("select 1").resolveParameterValues(Map.of("unused", 1)))
            .isEmpty();
    }

    @Test
    void shouldFailWhenParameterIsNotSpecifiedOrNull() {
        final SqlQuery query = SqlQuery.of(SQL);
        final Map<String, Object> withoutSecond = Map.of("first", "a");
        assertThatThrownBy(() -> query.resolveParameterValues(withoutSecond))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Parameter 'second' is not specified");

        final Map<String, Object> withNullSecond = new HashMap<>();
        withNullSecond.put("first", "a");
        withNullSecond.put("second", null);
        assertThatThrownBy(() -> query.resolveParameterValues(withNullSecond))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("Value of parameter 'second' cannot be null");
    }

    @Test
    void testToString() {
        assertThat(SqlQuery.of("select :p"))
            .hasToString("SqlQuery{sql='select :p', parameterNames=[p]}");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void equalsAndHashCode() {
        final SqlQuery first = SqlQuery.of(SQL);
        final SqlQuery theSame = SqlQuery.of(SQL);
        final SqlQuery second = SqlQuery.of("select 1");

        assertThat(first.equals(null)).isFalse();
        //noinspection EqualsBetweenInconvertibleTypes
        assertThat(first.equals(Integer.MAX_VALUE)).isFalse();

        assertThat(first)
            .isEqualTo(first)
            .hasSameHashCodeAs(first)
            .isEqualTo(theSame)
            .hasSameHashCodeAs(theSame)
            .isNotEqualTo(second)
            .doesNotHaveSameHashCodeAs(second);
    }

    @Test
    void equalsHashCodeShouldAdhereContracts() {
        EqualsVerifier.forClass(SqlQuery.class)
            .withNonnullFields("sql")
            .withIgnoredFields("textSegments", "parameterNames")
            .verify();
    }
}
