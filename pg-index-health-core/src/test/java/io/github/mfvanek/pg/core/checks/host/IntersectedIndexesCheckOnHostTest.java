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
import io.github.mfvanek.pg.model.column.PgColumnType;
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

class IntersectedIndexesCheckOnHostTest extends DatabaseAwareTestBase {

    private final DatabaseCheckOnHost<@NonNull DuplicatedIndexes> check = new IntersectedIndexesCheckOnHost(getPgConnection());

    @Test
    void shouldSatisfyContract() {
        assertThat(check)
            .hasType(DuplicatedIndexes.class)
            .hasDiagnostic(Diagnostic.INTERSECTED_INDEXES)
            .hasHost(getHost())
            .isStatic();
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void onDatabaseWithThem(final String schemaName) {
        executeTestOnDatabase(schemaName, dbp -> dbp.withReferences().withData().withDuplicatedIndex(), ctx -> {
            assertThat(check)
                .executing(ctx)
                .hasSize(2)
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("totalSize", "indexes.index.indexSizeInBytes")
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofVarchar(ctx, "accounts", "i_accounts_account_number_not_deleted", "account_number"),
                        IndexWithColumns.of(ctx, "accounts", "i_accounts_number_balance_not_deleted",
                            Column.ofVarchar(ctx, "accounts", "account_number"),
                            Column.ofNotNull(ctx, "accounts", "account_balance", PgColumnType.NUMERIC))
                    ),
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofVarchar(ctx, "clients", "i_clients_last_name", "last_name"),
                        IndexWithColumns.of(ctx, "clients", "i_clients_last_first",
                            Column.ofVarchar(ctx, "clients", "last_name"),
                            Column.ofVarchar(ctx, "clients", "first_name"))
                    ))
                .allMatch(d -> d.getTotalSize() >= 106_496L);

            assertThat(check)
                .executing(ctx, SkipTablesByNamePredicate.ofNames(ctx, "accounts", "clients"))
                .isEmpty();

            assertThat(check)
                .executing(ctx, SkipIndexesByNamePredicate.ofNames(ctx, "i_clients_last_first", "i_accounts_number_balance_not_deleted"))
                .isEmpty();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldTakeIntoAccountAccessMethodOpclassIncludeColumnsAndUniqueness(final String schemaName) {
        executeTestOnDatabase(schemaName, dbp -> dbp.withIndexesOfDifferentKinds().withData(), ctx -> {
            assertThat(check)
                .executing(ctx)
                .hasSize(2)
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("totalSize", "indexes.index.indexSizeInBytes")
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofVarchar(ctx, "accounts", "i_accounts_account_number_include_balance", "account_number"),
                        IndexWithColumns.ofVarchar(ctx, "accounts", "accounts_account_number_key", "account_number")),
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofNullable(ctx, "clients", "i_clients_lower_last_name", "lower(last_name::text)", PgColumnType.TEXT),
                        IndexWithColumns.of(ctx, "clients", "\"i_clients_lower_last_name,first_name\"",
                            Column.ofNullableText(ctx, "clients", "lower(last_name::text)"),
                            Column.ofVarchar(ctx, "clients", "first_name"))))
                .allMatch(d -> d.getTotalSize() >= 16_384L);

            assertThat(check)
                .executing(ctx, SkipIndexesByNamePredicate.ofNames(ctx, "accounts_account_number_key", "\"i_clients_lower_last_name,first_name\""))
                .isEmpty();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {PgContext.DEFAULT_SCHEMA_NAME, "custom"})
    void shouldWorkWithPartitionedTables(final String schemaName) {
        executeTestOnDatabase(schemaName, DatabasePopulator::withSerialAndForeignKeysInPartitionedTable, ctx ->
            assertThat(check)
                .executing(ctx)
                .hasSize(2)
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofBoolean(ctx, "t1", "idx_t1_deleted", "deleted"),
                        IndexWithColumns.of(ctx, "t1", "idx_t1_deleted_entity_id",
                            Column.ofBoolean(ctx, "t1", "deleted"),
                            Column.ofVarchar(ctx, "t1", "entity_id"))),
                    DuplicatedIndexes.of(
                        IndexWithColumns.ofBoolean(ctx, "t1", "idx_t1_deleted_duplicate", "deleted"),
                        IndexWithColumns.of(ctx, "t1", "idx_t1_deleted_entity_id",
                            Column.ofBoolean(ctx, "t1", "deleted"),
                            Column.ofVarchar(ctx, "t1", "entity_id")))
                ));
    }
}
