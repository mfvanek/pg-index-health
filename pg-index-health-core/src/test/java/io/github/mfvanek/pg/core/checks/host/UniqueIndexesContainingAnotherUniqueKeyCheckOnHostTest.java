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
import io.github.mfvanek.pg.model.index.DuplicatedIndexes;
import io.github.mfvanek.pg.model.index.IndexWithColumns;
import io.github.mfvanek.pg.model.predicates.SkipIndexesByNamePredicate;
import io.github.mfvanek.pg.model.predicates.SkipTablesByNamePredicate;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.github.mfvanek.pg.core.support.AbstractCheckOnHostAssert.assertThat;

class UniqueIndexesContainingAnotherUniqueKeyCheckOnHostTest extends DatabaseAwareTestBase {

    private final DatabaseCheckOnHost<@NonNull DuplicatedIndexes> check = new UniqueIndexesContainingAnotherUniqueKeyCheckOnHost(getJdbcPgConnection());

    @Test
    void shouldSatisfyContract() {
        assertThat(check)
            .hasType(DuplicatedIndexes.class)
            .hasDiagnostic(Diagnostic.UNIQUE_INDEXES_CONTAINING_ANOTHER_UNIQUE_KEY)
            .hasHost(getHost())
            .isStatic();
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void onDatabaseWithThem(final String schemaName) {
        executeTestOnDatabase(schemaName, dbp -> dbp.withIndexesOfDifferentKinds().withNaturalKeysAndTimestampInTheMiddle().withCyclicAndSelfReferencedForeignKeys(), ctx -> {
            final IndexWithColumns uniqueTs = IndexWithColumns.of(ctx, "\"t-multi\"", "idx_unique_ts",
                Column.ofInteger(ctx, "\"t-multi\"", "id"),
                Column.ofNullableTimestamp(ctx, "\"t-multi\"", "ts"),
                Column.ofInteger(ctx, "\"t-multi\"", "id"));
            assertThat(check)
                .executing(ctx)
                .hasSize(4)
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("totalSize", "indexes.index.indexSizeInBytes")
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.of(ctx, "inter_deferred", "i_inter_deferred_d_x",
                            Column.ofNullableInteger(ctx, "inter_deferred", "d"),
                            Column.ofNullableInteger(ctx, "inter_deferred", "x")),
                        IndexWithColumns.ofNullableInteger(ctx, "inter_deferred", "i_inter_deferred_x_include_d", "x")),
                    DuplicatedIndexes.of(
                        IndexWithColumns.of(ctx, "inter_nnd", "i_inter_nnd_d_c",
                            Column.ofNullableInteger(ctx, "inter_nnd", "d"),
                            Column.ofNullableInteger(ctx, "inter_nnd", "c")),
                        IndexWithColumns.ofNullableInteger(ctx, "inter_nnd", "i_inter_nnd_c_include_d", "c")),
                    DuplicatedIndexes.of(
                        uniqueTs, IndexWithColumns.ofInteger(ctx, "\"t-multi\"", "idx_multi_unique_include", "id")),
                    DuplicatedIndexes.of(
                        uniqueTs, IndexWithColumns.ofInteger(ctx, "\"t-multi\"", "\"t-multi_pkey\"", "id")))
                .allMatch(d -> d.getTotalSize() >= 16_384L);

            assertThat(check)
                .executing(ctx, SkipTablesByNamePredicate.ofNames(ctx, "inter_deferred", "inter_nnd", "\"t-multi\""))
                .isEmpty();

            assertThat(check)
                .executing(ctx, SkipIndexesByNamePredicate.ofNames(ctx, "i_inter_deferred_d_x", "i_inter_nnd_d_c", "idx_unique_ts"))
                .isEmpty();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldWorkWithPartitionedTables(final String schemaName) {
        executeTestOnDatabase(schemaName, DatabasePopulator::withCyclicAndSelfReferencedForeignKeysInPartitionedTables, ctx ->
            assertThat(check)
                .executing(ctx)
                .hasSize(1)
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.of(ctx, "bad_self_ref_partitioned", "bad_self_ref_partitioned_name_id_uq",
                            Column.ofText(ctx, "bad_self_ref_partitioned", "name"),
                            Column.ofBigint(ctx, "bad_self_ref_partitioned", "id")),
                        IndexWithColumns.ofBigint(ctx, "bad_self_ref_partitioned", "bad_self_ref_partitioned_pkey", "id"))
                ));
    }
}
