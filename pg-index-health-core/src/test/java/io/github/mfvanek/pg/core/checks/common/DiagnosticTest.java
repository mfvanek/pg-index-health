/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.checks.common;

import io.github.mfvanek.pg.core.utils.QueryParameters;
import io.github.mfvanek.pg.model.context.PgContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("fast")
class DiagnosticTest {

    @Test
    void checkTypeMustBeSet() {
        for (final Diagnostic diagnostic : Diagnostic.values()) {
            assertThat(diagnostic.isStatic() || diagnostic.isRuntime())
                .isTrue();
        }
    }

    @Test
    void shouldBeAtLeastTwoChecksAcrossTheCluster() {
        final long countOfChecksAcrossTheCluster = Arrays.stream(Diagnostic.values())
            .peek(d -> {
                assertThat(d.getExecutionTopology()).isNotNull();
            })
            .filter(Diagnostic::isAcrossCluster)
            .count();
        assertThat(countOfChecksAcrossTheCluster)
            .isEqualTo(2);
    }

    @Test
    void shouldBeAtLeastFiveRuntimeChecks() {
        final long countOfRuntimeChecks = Arrays.stream(Diagnostic.values())
            .filter(d -> d.isRuntime() && !d.isStatic())
            .count();
        assertThat(countOfRuntimeChecks)
            .isGreaterThanOrEqualTo(6);
    }

    @Test
    void allAcrossClusterChecksShouldBeRuntime() {
        final List<Diagnostic> diagnostics = Arrays.stream(Diagnostic.values())
            .filter(Diagnostic::isAcrossCluster)
            .toList();

        assertThat(diagnostics)
            .hasSizeGreaterThanOrEqualTo(2);
        diagnostics.forEach(d ->
            assertThat(d.isRuntime())
                .isTrue()
        );
    }

    @Test
    void toStringTest() {
        assertThat(Diagnostic.UNUSED_INDEXES)
            .hasToString("UNUSED_INDEXES");
    }

    @Test
    void canReadQueryFromFile() {
        for (final Diagnostic diagnostic : Diagnostic.values()) {
            assertThat(diagnostic.getSqlQuery().getSql())
                .isNotNull()
                .startsWith("/*"); // copyright comment
        }
    }

    @Test
    void allNamedParametersShouldBeAvailableToQueries() {
        final Set<String> availableParameters = QueryParameters.of(PgContext.ofDefault()).keySet();
        final Set<String> usedParameters = Arrays.stream(Diagnostic.values())
            .flatMap(d -> d.getSqlQuery().getParameterNames().stream())
            .collect(Collectors.toSet());
        assertThat(usedParameters)
            .containsExactlyInAnyOrderElementsOf(availableParameters);
    }
}
