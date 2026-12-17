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

class DuplicatedIndexesCheckOnHostTest extends DatabaseAwareTestBase {

    private final DatabaseCheckOnHost<@NonNull DuplicatedIndexes> check = new DuplicatedIndexesCheckOnHost(getJdbcPgConnection());

    @Test
    void shouldSatisfyContract() {
        assertThat(check)
            .hasType(DuplicatedIndexes.class)
            .hasDiagnostic(Diagnostic.DUPLICATED_INDEXES)
            .hasHost(getHost())
            .isStatic();
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void onDatabaseWithThem(final String schemaName) {
        executeTestOnDatabase(schemaName, dbp -> dbp.withReferences().withDuplicatedIndex(), ctx -> {
            assertThat(check)
                .executing(ctx)
                .hasSize(1)
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("totalSize", "indexes.index.indexSizeInBytes")
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofVarchar(ctx, "accounts", "i_accounts_account_number", "account_number"),
                        IndexWithColumns.ofVarchar(ctx, "accounts", "accounts_account_number_key", "account_number")))
                .allMatch(d -> d.getTotalSize() >= 16_384L);

            assertThat(check)
                .executing(ctx, SkipTablesByNamePredicate.ofNames(ctx, "accounts"))
                .isEmpty();

            assertThat(check)
                .executing(ctx, SkipIndexesByNamePredicate.ofNames(ctx, "accounts_account_number_key"))
                .isEmpty();

            assertThat(check)
                .executing(ctx, SkipIndexesByNamePredicate.ofNames(ctx, "i_accounts_account_number"))
                .isEmpty();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldKeepIndexThatIsNeededMore(final String schemaName) {
        executeTestOnDatabase(schemaName, DatabasePopulator::withIndexesOfDifferentKinds, ctx ->
            assertThat(check)
                .executing(ctx)
                .hasSize(4)
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("totalSize", "indexes.index.indexSizeInBytes")
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofInteger(ctx, "dup_fk", "i_dup_fk_id_b", "id"),
                        IndexWithColumns.ofInteger(ctx, "dup_fk", "i_dup_fk_id_a", "id")),
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofInteger(ctx, "dup_pk", "dup_pk_unique_id", "id"),
                        IndexWithColumns.ofInteger(ctx, "dup_pk", "dup_pk_pkey", "id")),
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofInteger(ctx, "dup_repl", "i_dup_repl_id_b", "id"),
                        IndexWithColumns.ofInteger(ctx, "dup_repl", "i_dup_repl_id_a", "id")),
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofNullableInteger(ctx, "dup_uq", "i_dup_uq_a_plain", "a"),
                        IndexWithColumns.ofNullableInteger(ctx, "dup_uq", "i_dup_uq_a_key", "a")))
                .allMatch(d -> d.getTotalSize() >= 16_384L));
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldWorkWithPartitionedTables(final String schemaName) {
        executeTestOnDatabase(schemaName, DatabasePopulator::withSerialAndForeignKeysInPartitionedTable, ctx ->
            assertThat(check)
                .executing(ctx)
                .hasSize(1)
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofBoolean(ctx, "t1", "idx_t1_deleted", "deleted"),
                        IndexWithColumns.ofBoolean(ctx, "t1", "idx_t1_deleted_duplicate", "deleted"))
                ));
    }
}
