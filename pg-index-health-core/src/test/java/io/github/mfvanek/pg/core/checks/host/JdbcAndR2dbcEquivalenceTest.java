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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.r2dbc.factory.R2dbcPgConnectionFactory;
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.fixtures.support.DatabasePopulator;
import io.github.mfvanek.pg.core.fixtures.support.StatisticsAwareTestBase;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.dbobject.DbObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that all standard checks return the same results through JDBC and through R2DBC on the same database.
 */
class JdbcAndR2dbcEquivalenceTest extends StatisticsAwareTestBase {

    private static final String SCHEMA_NAME = "custom";
    private static final PgConnection R2DBC_CONNECTION = createR2dbcPgConnection();

    @Test
    void staticChecksOnOrdinaryTables() {
        executeTestOnDatabase(SCHEMA_NAME, JdbcAndR2dbcEquivalenceTest::withOrdinaryTables, ctx -> {
            // The tables contain data: without vacuum analyze, autovacuum between the JDBC and R2DBC runs could change sizes and statistics
            collectStatistics(SCHEMA_NAME);
            assertSameResultsThroughBothDrivers(ctx, 45);
        });
    }

    @Test
    void shouldWorkWithPartitionedTables() {
        executeTestOnDatabase(SCHEMA_NAME, JdbcAndR2dbcEquivalenceTest::withPartitionedTables, ctx -> assertSameResultsThroughBothDrivers(ctx, 40));
    }

    @Test
    void runtimeChecksWithStatistics() {
        executeTestOnDatabase(SCHEMA_NAME, dbp -> dbp.withReferences().withData().withDuplicatedIndex(), ctx -> {
            tryToFindAccountByClientId(SCHEMA_NAME);
            assertSameResultsThroughBothDrivers(ctx, 10);
        });
    }

    private static DatabasePopulator withOrdinaryTables(final DatabasePopulator dbp) {
        return dbp
            .withReferences()
            .withData()
            .withInvalidIndex()
            .withDuplicatedIndex()
            .withIndexesOfDifferentKinds()
            .withNotCoveringIndexesForForeignKey()
            .withTableWithoutPrimaryKey()
            .withBooleanAndNullValuesInIndexes()
            .withMaterializedView()
            .withForeignKeyOnNullableColumn()
            .withJsonType()
            .withSerialType()
            .withSerialColumns()
            .withFunctions()
            .withNotValidConstraints()
            .withBtreeIndexesOnArrayColumn()
            .withSequenceOverflow()
            .withIdentityPrimaryKey()
            .withDuplicatedForeignKeys()
            .withIntersectedForeignKeys()
            .withEmptyTable()
            .withBadlyNamedObjects()
            .withVarcharInsteadOfUuid()
            .withUnnecessaryWhereClause()
            .withNaturalKeysAndTimestampInTheMiddle()
            .withMoneyColumn()
            .withTableWhereAllColumnsNullable()
            .withInheritance()
            .withCompositeForeignKey()
            .withBlobTypeColumns()
            .withInconsistentTypes()
            .withUnloggedTable()
            .withUnloggedSequence()
            .withEnumColumns()
            .withCyclicAndSelfReferencedForeignKeys();
    }

    private static DatabasePopulator withPartitionedTables(final DatabasePopulator dbp) {
        return dbp
            .withPartitionedTableWithoutComments()
            .withNullableIndexesInPartitionedTable()
            .withSerialAndForeignKeysInPartitionedTable()
            .withBadlyNamedPartitionedTable()
            .withVarcharInPartitionedTable()
            .withEmptyPartitionedTables()
            .withInconsistentTypesInPartitionedTable()
            .withCyclicAndSelfReferencedForeignKeysInPartitionedTables();
    }

    private static void assertSameResultsThroughBothDrivers(final PgContext ctx, final int minChecksWithResults) {
        final List<DatabaseCheckOnHost<? extends DbObject>> jdbcChecks = new StandardChecksOnHost().apply(getJdbcPgConnection());
        final List<DatabaseCheckOnHost<? extends DbObject>> r2dbcChecks = new StandardChecksOnHost().apply(R2DBC_CONNECTION);
        assertThat(r2dbcChecks)
            .hasSameSizeAs(jdbcChecks);
        int checksWithResults = 0;
        // An intentional exception to the "no loops in tests" rule: this is a test of the driver adapter, not of a check.
        // It compares every standard check on the same database, so a new check is covered without changing this test.
        for (int i = 0; i < jdbcChecks.size(); ++i) {
            final DatabaseCheckOnHost<? extends DbObject> jdbcCheck = jdbcChecks.get(i);
            final List<DbObject> expected = List.copyOf(jdbcCheck.check(ctx));
            final List<DbObject> actual = List.copyOf(r2dbcChecks.get(i).check(ctx));
            assertThat(actual)
                .as(jdbcCheck.getName())
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactlyElementsOf(expected);
            if (!expected.isEmpty()) {
                ++checksWithResults;
            }
        }
        assertThat(checksWithResults)
            .as("number of checks with results")
            .isGreaterThanOrEqualTo(minChecksWithResults);
    }

    private static PgConnection createR2dbcPgConnection() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        return new R2dbcPgConnectionFactory().forUrl(getR2dbcUrl(), credentials.getUserName(), credentials.getPassword());
    }
}
