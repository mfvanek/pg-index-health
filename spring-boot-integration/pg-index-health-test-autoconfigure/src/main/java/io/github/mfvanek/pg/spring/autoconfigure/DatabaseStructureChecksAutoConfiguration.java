/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.autoconfigure;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.BtreeIndexesOnArrayColumnsCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsNotFollowingNamingConventionCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithBlobTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithCharTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithEnumTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithFixedLengthVarcharCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithInconsistentTypesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithJsonTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithMoneyTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithNullableBooleanCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithSerialTypesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithTimestampOrTimetzTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ColumnsWithoutDescriptionCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.CyclicForeignKeysCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.DuplicatedForeignKeysCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.DuplicatedIndexesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ForeignKeysNotCoveredWithIndexCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ForeignKeysWithNullValuesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ForeignKeysWithUnmatchedColumnTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.FunctionsWithoutDescriptionCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.IndexesWithBloatCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.IndexesWithBooleanCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.IndexesWithNullValuesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.IndexesWithTimestampInTheMiddleCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.IndexesWithUnnecessaryWhereClauseCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.IntersectedForeignKeysCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.IntersectedIndexesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.InvalidIndexesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.NotValidConstraintsCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.ObjectsNotFollowingNamingConventionCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.PartitionedTablesWithoutPartitionsCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.PossibleObjectNameOverflowCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.PrimaryKeysThatMostLikelyNaturalKeysCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.PrimaryKeysWithIntegerTypeCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.PrimaryKeysWithSerialTypesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.PrimaryKeysWithVarcharCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.SelfReferencedForeignKeysCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.SequenceOverflowCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesNotLinkedToOthersCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWherePrimaryKeyColumnsNotFirstCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithBloatCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithIncrementingColumnsCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithInheritanceCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithMissingIndexesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithNoDataCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithZeroOrOneColumnCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithoutDescriptionCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.TablesWithoutPrimaryKeyCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.UniqueIndexesContainingAnotherUniqueKeyCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.UniqueIndexesWithNullableColumnsCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.UnloggedSequencesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.UnloggedTablesCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.UnusedIndexesCheckOnHost;
import io.github.mfvanek.pg.model.dbobject.DbObject;
import org.springframework.beans.factory.BeanRegistrar;
import org.springframework.beans.factory.BeanRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Autoconfiguration for database checks.
 * <p>
 * Beans of the standard checks are registered programmatically by a {@link BeanRegistrar}.
 * Each check bean is named after its class (e.g. {@code duplicatedIndexesCheckOnHost}) and has the concrete check type.
 * <p>
 * This autoconfiguration does not depend on a database driver: it runs after the autoconfiguration of a starter
 * that creates the {@link PgConnection} bean and is active only when such a bean exists
 * and the {@code pg.index.health.test.enabled} property is {@code true} or absent.
 *
 * @author Ivan Vakhrushev
 * @since 0.13.2
 */
@SuppressWarnings("PMD.InstantiableUtilityClass") // Spring instantiates the configuration class
@AutoConfiguration(afterName = {
    "io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcAutoConfiguration",
    "io.github.mfvanek.pg.spring.r2dbc.DatabaseStructureHealthR2dbcAutoConfiguration"
})
@ConditionalOnProperty(name = "pg.index.health.test.enabled", matchIfMissing = true, havingValue = "true")
@ConditionalOnBean(PgConnection.class)
@Import(DatabaseStructureChecksAutoConfiguration.StandardChecksRegistrar.class)
public class DatabaseStructureChecksAutoConfiguration {

    /**
     * Constructs a new instance of {@code DatabaseStructureChecksAutoConfiguration}.
     */
    public DatabaseStructureChecksAutoConfiguration() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Registers a bean for each standard check.
     * The order of check types is the same as in {@code StandardChecksOnHost}.
     */
    static final class StandardChecksRegistrar implements BeanRegistrar {

        private static final List<Class<? extends DatabaseCheckOnHost<? extends DbObject>>> CHECK_TYPES = List.of(
            TablesWithBloatCheckOnHost.class,
            TablesWithMissingIndexesCheckOnHost.class,
            TablesWithoutPrimaryKeyCheckOnHost.class,
            DuplicatedIndexesCheckOnHost.class,
            ForeignKeysNotCoveredWithIndexCheckOnHost.class,
            IndexesWithBloatCheckOnHost.class,
            IndexesWithNullValuesCheckOnHost.class,
            IntersectedIndexesCheckOnHost.class,
            InvalidIndexesCheckOnHost.class,
            UnusedIndexesCheckOnHost.class,
            TablesWithoutDescriptionCheckOnHost.class,
            ColumnsWithoutDescriptionCheckOnHost.class,
            ColumnsWithJsonTypeCheckOnHost.class,
            ColumnsWithSerialTypesCheckOnHost.class,
            FunctionsWithoutDescriptionCheckOnHost.class,
            IndexesWithBooleanCheckOnHost.class,
            NotValidConstraintsCheckOnHost.class,
            BtreeIndexesOnArrayColumnsCheckOnHost.class,
            SequenceOverflowCheckOnHost.class,
            PrimaryKeysWithSerialTypesCheckOnHost.class,
            DuplicatedForeignKeysCheckOnHost.class,
            IntersectedForeignKeysCheckOnHost.class,
            PossibleObjectNameOverflowCheckOnHost.class,
            TablesNotLinkedToOthersCheckOnHost.class,
            ForeignKeysWithUnmatchedColumnTypeCheckOnHost.class,
            TablesWithZeroOrOneColumnCheckOnHost.class,
            ObjectsNotFollowingNamingConventionCheckOnHost.class,
            ColumnsNotFollowingNamingConventionCheckOnHost.class,
            PrimaryKeysWithVarcharCheckOnHost.class,
            ColumnsWithFixedLengthVarcharCheckOnHost.class,
            IndexesWithUnnecessaryWhereClauseCheckOnHost.class,
            PrimaryKeysThatMostLikelyNaturalKeysCheckOnHost.class,
            ColumnsWithMoneyTypeCheckOnHost.class,
            IndexesWithTimestampInTheMiddleCheckOnHost.class,
            ColumnsWithTimestampOrTimetzTypeCheckOnHost.class,
            TablesWherePrimaryKeyColumnsNotFirstCheckOnHost.class,
            TablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost.class,
            ColumnsWithCharTypeCheckOnHost.class,
            TablesWithInheritanceCheckOnHost.class,
            ForeignKeysWithNullValuesCheckOnHost.class,
            TablesWithNoDataCheckOnHost.class,
            SelfReferencedForeignKeysCheckOnHost.class,
            ColumnsWithBlobTypeCheckOnHost.class,
            TablesWithIncrementingColumnsCheckOnHost.class,
            ColumnsWithInconsistentTypesCheckOnHost.class,
            UnloggedTablesCheckOnHost.class,
            UnloggedSequencesCheckOnHost.class,
            ColumnsWithEnumTypeCheckOnHost.class,
            CyclicForeignKeysCheckOnHost.class,
            PrimaryKeysWithIntegerTypeCheckOnHost.class,
            ColumnsWithNullableBooleanCheckOnHost.class,
            PartitionedTablesWithoutPartitionsCheckOnHost.class,
            UniqueIndexesWithNullableColumnsCheckOnHost.class,
            UniqueIndexesContainingAnotherUniqueKeyCheckOnHost.class
        );

        @Override
        public void register(final BeanRegistry registry, final Environment env) {
            CHECK_TYPES.forEach(type -> registry.registerBean(StringUtils.uncapitalize(type.getSimpleName()), type));
        }
    }
}
