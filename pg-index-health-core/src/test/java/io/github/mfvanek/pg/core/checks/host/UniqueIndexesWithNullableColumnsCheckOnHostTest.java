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
import io.github.mfvanek.pg.core.fixtures.support.DatabaseAwareTestBase;
import io.github.mfvanek.pg.core.fixtures.support.DatabasePopulator;
import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.index.IndexWithColumns;
import io.github.mfvanek.pg.model.predicates.SkipIndexesByNamePredicate;
import io.github.mfvanek.pg.model.predicates.SkipTablesByNamePredicate;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.github.mfvanek.pg.core.support.AbstractCheckOnHostAssert.assertThat;

class UniqueIndexesWithNullableColumnsCheckOnHostTest extends DatabaseAwareTestBase {

    private final DatabaseCheckOnHost<@NonNull IndexWithColumns> check = new UniqueIndexesWithNullableColumnsCheckOnHost(getJdbcPgConnection());

    @Test
    void shouldSatisfyContract() {
        assertThat(check)
            .hasType(IndexWithColumns.class)
            .hasDiagnostic(Diagnostic.UNIQUE_INDEXES_WITH_NULLABLE_COLUMNS)
            .hasHost(getHost())
            .isStatic();
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void onDatabaseWithThem(final String schemaName) {
        executeTestOnDatabase(schemaName, DatabasePopulator::withNaturalKeysAndTimestampInTheMiddle, ctx -> {
            assertThat(check)
                .executing(ctx)
                .hasSize(3)
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("index.indexSizeInBytes")
                .containsExactly(
                    IndexWithColumns.of(ctx, "\"t-multi\"", "idx_multi_unique_ref_code_id",
                        Column.ofNullableText(ctx, "\"t-multi\"", "\"Ref-Code\""),
                        Column.ofInteger(ctx, "\"t-multi\"", "id")),
                    IndexWithColumns.ofNullableText(ctx, "\"t-multi\"", "idx_multi_unique_upper_name_name", "name"),
                    IndexWithColumns.of(ctx, "\"t-multi\"", "idx_unique_ts",
                        Column.ofInteger(ctx, "\"t-multi\"", "id"),
                        Column.ofNullableTimestamp(ctx, "\"t-multi\"", "ts"),
                        Column.ofInteger(ctx, "\"t-multi\"", "id")))
                .allMatch(i -> i.getIndexSizeInBytes() > 1L);

            assertThat(check)
                .executing(ctx, SkipTablesByNamePredicate.ofNames(ctx, "\"t-multi\""))
                .isEmpty();

            assertThat(check)
                .executing(ctx, SkipIndexesByNamePredicate.ofNames(ctx, "idx_multi_unique_ref_code_id", "idx_multi_unique_upper_name_name", "idx_unique_ts"))
                .isEmpty();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldWorkWithPartitionedTables(final String schemaName) {
        executeTestOnDatabase(schemaName, DatabasePopulator::withNullableIndexesInPartitionedTable, ctx ->
            assertThat(check)
                .executing(ctx)
                .hasSize(1)
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(
                    IndexWithColumns.of(ctx, "custom_entity_reference_with_very_very_very_long_name",
                        "idx_custom_entity_reference_with_very_very_very_long_name_3",
                        Column.ofNullableVarchar(ctx, "custom_entity_reference_with_very_very_very_long_name", "ref_value"),
                        Column.ofTimestamptz(ctx, "custom_entity_reference_with_very_very_very_long_name", "creation_date"))
                ));
    }
}
