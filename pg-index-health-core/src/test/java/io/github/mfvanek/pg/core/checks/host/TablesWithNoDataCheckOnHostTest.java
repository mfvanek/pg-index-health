/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.checks.host;

import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.common.Diagnostic;
import io.github.mfvanek.pg.core.fixtures.support.StatisticsAwareTestBase;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.predicates.SkipTablesByNamePredicate;
import io.github.mfvanek.pg.model.table.Table;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.github.mfvanek.pg.core.support.AbstractCheckOnHostAssert.assertThat;

class TablesWithNoDataCheckOnHostTest extends StatisticsAwareTestBase {

    private final DatabaseCheckOnHost<@NonNull Table> check = new TablesWithNoDataCheckOnHost(getJdbcPgConnection());

    @Test
    void shouldSatisfyContract() {
        assertThat(check)
            .hasType(Table.class)
            .hasDiagnostic(Diagnostic.TABLES_WITH_NO_DATA)
            .hasHost(getHost())
            .isRuntime();
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void onDatabaseWithThem(final String schemaName) {
        executeTestOnDatabase(schemaName, dbp -> dbp.withEmptyTable().withBadlyNamedObjects().withData(), ctx -> {
            collectStatistics(schemaName);

            assertThat(check)
                .executing(ctx)
                .hasSize(6)
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(
                    Table.of(ctx, "\"1st_table\""),
                    Table.of(ctx, "\"bad-table\""),
                    Table.of(ctx, "\"bad-table-two\"", 8_192L),
                    Table.of(ctx, "empty"),
                    Table.of(ctx, "\"ext-table\""),
                    Table.of(ctx, "\"UpperCaseTable\"")
                );

            assertThat(check)
                .executing(ctx, SkipTablesByNamePredicate.ofNames(ctx, "empty"))
                .hasSize(5);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldWorkWithPartitionedTables(final String schemaName) {
        executeTestOnDatabase(schemaName, dbp -> dbp.withData().withEmptyPartitionedTables(), ctx -> {
            collectStatistics(schemaName);

            assertThat(check)
                .executing(ctx)
                .hasSize(4)
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(
                    Table.of(ctx, "chain_a"),
                    Table.of(ctx, "\"EmptyPartitioned\""),
                    Table.of(ctx, "partitioned_table_with_no_data"),
                    Table.of(ctx, "two_level_partitioned_empty"));
        });
    }
}
