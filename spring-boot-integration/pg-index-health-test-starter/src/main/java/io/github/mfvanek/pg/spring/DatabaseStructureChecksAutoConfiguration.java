/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring;

import io.github.mfvanek.pg.connection.PgConnection;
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
import io.github.mfvanek.pg.core.statistics.StatisticsMaintenanceOnHost;
import io.github.mfvanek.pg.core.statistics.StatisticsMaintenanceOnHostImpl;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Autoconfiguration for database checks.
 *
 * @author Ivan Vakhrushev
 * @since 0.13.2
 */
@SuppressWarnings({"checkstyle:ClassDataAbstractionCoupling", "checkstyle:ClassFanOutComplexity", "PMD.ExcessivePublicCount"})
@AutoConfiguration(after = DatabaseStructureHealthAutoConfiguration.class)
@ConditionalOnBean(PgConnection.class)
public class DatabaseStructureChecksAutoConfiguration {

    /**
     * Constructs a new instance of {@code DatabaseStructureChecksAutoConfiguration}.
     */
    public DatabaseStructureChecksAutoConfiguration() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Creates the {@link DuplicatedIndexesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link DuplicatedIndexesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(DuplicatedIndexesCheckOnHost.class)
    @ConditionalOnMissingBean
    public DuplicatedIndexesCheckOnHost duplicatedIndexesCheckOnHost(final PgConnection pgConnection) {
        return new DuplicatedIndexesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ForeignKeysNotCoveredWithIndexCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ForeignKeysNotCoveredWithIndexCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ForeignKeysNotCoveredWithIndexCheckOnHost.class)
    @ConditionalOnMissingBean
    public ForeignKeysNotCoveredWithIndexCheckOnHost foreignKeysNotCoveredWithIndexCheckOnHost(final PgConnection pgConnection) {
        return new ForeignKeysNotCoveredWithIndexCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link IndexesWithBloatCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link IndexesWithBloatCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(IndexesWithBloatCheckOnHost.class)
    @ConditionalOnMissingBean
    public IndexesWithBloatCheckOnHost indexesWithBloatCheckOnHost(final PgConnection pgConnection) {
        return new IndexesWithBloatCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link IndexesWithNullValuesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link IndexesWithNullValuesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(IndexesWithNullValuesCheckOnHost.class)
    @ConditionalOnMissingBean
    public IndexesWithNullValuesCheckOnHost indexesWithNullValuesCheckOnHost(final PgConnection pgConnection) {
        return new IndexesWithNullValuesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link IntersectedIndexesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link IntersectedIndexesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(IntersectedIndexesCheckOnHost.class)
    @ConditionalOnMissingBean
    public IntersectedIndexesCheckOnHost intersectedIndexesCheckOnHost(final PgConnection pgConnection) {
        return new IntersectedIndexesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link InvalidIndexesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link InvalidIndexesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(InvalidIndexesCheckOnHost.class)
    @ConditionalOnMissingBean
    public InvalidIndexesCheckOnHost invalidIndexesCheckOnHost(final PgConnection pgConnection) {
        return new InvalidIndexesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithBloatCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithBloatCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithBloatCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithBloatCheckOnHost tablesWithBloatCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithBloatCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithMissingIndexesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithMissingIndexesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithMissingIndexesCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithMissingIndexesCheckOnHost tablesWithMissingIndexesCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithMissingIndexesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithoutPrimaryKeyCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithoutPrimaryKeyCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithoutPrimaryKeyCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithoutPrimaryKeyCheckOnHost tablesWithoutPrimaryKeyCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithoutPrimaryKeyCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link UnusedIndexesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link UnusedIndexesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(UnusedIndexesCheckOnHost.class)
    @ConditionalOnMissingBean
    public UnusedIndexesCheckOnHost unusedIndexesCheckOnHost(final PgConnection pgConnection) {
        return new UnusedIndexesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithoutDescriptionCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithoutDescriptionCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithoutDescriptionCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithoutDescriptionCheckOnHost tablesWithoutDescriptionCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithoutDescriptionCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithoutDescriptionCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithoutDescriptionCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithoutDescriptionCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithoutDescriptionCheckOnHost columnsWithoutDescriptionCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithoutDescriptionCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithJsonTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithJsonTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithJsonTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithJsonTypeCheckOnHost columnsWithJsonTypeCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithJsonTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithSerialTypesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithSerialTypesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithSerialTypesCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithSerialTypesCheckOnHost columnsWithSerialTypesCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithSerialTypesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link FunctionsWithoutDescriptionCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link FunctionsWithoutDescriptionCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(FunctionsWithoutDescriptionCheckOnHost.class)
    @ConditionalOnMissingBean
    public FunctionsWithoutDescriptionCheckOnHost functionsWithoutDescriptionCheckOnHost(final PgConnection pgConnection) {
        return new FunctionsWithoutDescriptionCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link IndexesWithBooleanCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link IndexesWithBooleanCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(IndexesWithBooleanCheckOnHost.class)
    @ConditionalOnMissingBean
    public IndexesWithBooleanCheckOnHost indexesWithBooleanCheckOnHost(final PgConnection pgConnection) {
        return new IndexesWithBooleanCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link NotValidConstraintsCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link NotValidConstraintsCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(NotValidConstraintsCheckOnHost.class)
    @ConditionalOnMissingBean
    public NotValidConstraintsCheckOnHost notValidConstraintsCheckOnHost(final PgConnection pgConnection) {
        return new NotValidConstraintsCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link BtreeIndexesOnArrayColumnsCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link BtreeIndexesOnArrayColumnsCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(BtreeIndexesOnArrayColumnsCheckOnHost.class)
    @ConditionalOnMissingBean
    public BtreeIndexesOnArrayColumnsCheckOnHost btreeIndexesOnArrayColumnsCheckOnHost(final PgConnection pgConnection) {
        return new BtreeIndexesOnArrayColumnsCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link SequenceOverflowCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link SequenceOverflowCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(SequenceOverflowCheckOnHost.class)
    @ConditionalOnMissingBean
    public SequenceOverflowCheckOnHost sequenceOverflowCheckOnHost(final PgConnection pgConnection) {
        return new SequenceOverflowCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link PrimaryKeysWithSerialTypesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link PrimaryKeysWithSerialTypesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(PrimaryKeysWithSerialTypesCheckOnHost.class)
    @ConditionalOnMissingBean
    public PrimaryKeysWithSerialTypesCheckOnHost primaryKeysWithSerialTypesCheckOnHost(final PgConnection pgConnection) {
        return new PrimaryKeysWithSerialTypesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link DuplicatedForeignKeysCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link DuplicatedForeignKeysCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(DuplicatedForeignKeysCheckOnHost.class)
    @ConditionalOnMissingBean
    public DuplicatedForeignKeysCheckOnHost duplicatedForeignKeysCheckOnHost(final PgConnection pgConnection) {
        return new DuplicatedForeignKeysCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link IntersectedForeignKeysCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link IntersectedForeignKeysCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(IntersectedForeignKeysCheckOnHost.class)
    @ConditionalOnMissingBean
    public IntersectedForeignKeysCheckOnHost intersectedForeignKeysCheckOnHost(final PgConnection pgConnection) {
        return new IntersectedForeignKeysCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link PossibleObjectNameOverflowCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link PossibleObjectNameOverflowCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(PossibleObjectNameOverflowCheckOnHost.class)
    @ConditionalOnMissingBean
    public PossibleObjectNameOverflowCheckOnHost possibleObjectNameOverflowCheckOnHost(final PgConnection pgConnection) {
        return new PossibleObjectNameOverflowCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesNotLinkedToOthersCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesNotLinkedToOthersCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesNotLinkedToOthersCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesNotLinkedToOthersCheckOnHost tablesNotLinkedToOthersCheckOnHost(final PgConnection pgConnection) {
        return new TablesNotLinkedToOthersCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ForeignKeysWithUnmatchedColumnTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ForeignKeysWithUnmatchedColumnTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ForeignKeysWithUnmatchedColumnTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public ForeignKeysWithUnmatchedColumnTypeCheckOnHost foreignKeysWithUnmatchedColumnTypeCheckOnHost(final PgConnection pgConnection) {
        return new ForeignKeysWithUnmatchedColumnTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithZeroOrOneColumnCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithZeroOrOneColumnCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithZeroOrOneColumnCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithZeroOrOneColumnCheckOnHost tablesWithZeroOrOneColumnCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithZeroOrOneColumnCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ObjectsNotFollowingNamingConventionCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ObjectsNotFollowingNamingConventionCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ObjectsNotFollowingNamingConventionCheckOnHost.class)
    @ConditionalOnMissingBean
    public ObjectsNotFollowingNamingConventionCheckOnHost objectsNotFollowingNamingConventionCheckOnHost(final PgConnection pgConnection) {
        return new ObjectsNotFollowingNamingConventionCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsNotFollowingNamingConventionCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsNotFollowingNamingConventionCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsNotFollowingNamingConventionCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsNotFollowingNamingConventionCheckOnHost columnsNotFollowingNamingConventionCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsNotFollowingNamingConventionCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link PrimaryKeysWithVarcharCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link PrimaryKeysWithVarcharCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(PrimaryKeysWithVarcharCheckOnHost.class)
    @ConditionalOnMissingBean
    public PrimaryKeysWithVarcharCheckOnHost primaryKeysWithVarcharCheckOnHost(final PgConnection pgConnection) {
        return new PrimaryKeysWithVarcharCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithFixedLengthVarcharCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithFixedLengthVarcharCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithFixedLengthVarcharCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithFixedLengthVarcharCheckOnHost columnsWithFixedLengthVarcharCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithFixedLengthVarcharCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link IndexesWithUnnecessaryWhereClauseCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link IndexesWithUnnecessaryWhereClauseCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(IndexesWithUnnecessaryWhereClauseCheckOnHost.class)
    @ConditionalOnMissingBean
    public IndexesWithUnnecessaryWhereClauseCheckOnHost indexesWithUnnecessaryWhereClauseCheckOnHost(final PgConnection pgConnection) {
        return new IndexesWithUnnecessaryWhereClauseCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link PrimaryKeysThatMostLikelyNaturalKeysCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link PrimaryKeysThatMostLikelyNaturalKeysCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(PrimaryKeysThatMostLikelyNaturalKeysCheckOnHost.class)
    @ConditionalOnMissingBean
    public PrimaryKeysThatMostLikelyNaturalKeysCheckOnHost primaryKeysThatMostLikelyNaturalKeysCheckOnHost(final PgConnection pgConnection) {
        return new PrimaryKeysThatMostLikelyNaturalKeysCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithMoneyTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithMoneyTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithMoneyTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithMoneyTypeCheckOnHost columnsWithMoneyTypeCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithMoneyTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link IndexesWithTimestampInTheMiddleCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link IndexesWithTimestampInTheMiddleCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(IndexesWithTimestampInTheMiddleCheckOnHost.class)
    @ConditionalOnMissingBean
    public IndexesWithTimestampInTheMiddleCheckOnHost indexesWithTimestampInTheMiddleCheckOnHost(final PgConnection pgConnection) {
        return new IndexesWithTimestampInTheMiddleCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithTimestampOrTimetzTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithTimestampOrTimetzTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithTimestampOrTimetzTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithTimestampOrTimetzTypeCheckOnHost columnsWithTimestampOrTimetzTypeCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithTimestampOrTimetzTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWherePrimaryKeyColumnsNotFirstCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWherePrimaryKeyColumnsNotFirstCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWherePrimaryKeyColumnsNotFirstCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWherePrimaryKeyColumnsNotFirstCheckOnHost tablesWherePrimaryKeyColumnsNotFirstCheckOnHost(final PgConnection pgConnection) {
        return new TablesWherePrimaryKeyColumnsNotFirstCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost tablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost(final PgConnection pgConnection) {
        return new TablesWhereAllColumnsNullableExceptPrimaryKeyCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithCharTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithCharTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithCharTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithCharTypeCheckOnHost columnsWithCharTypeCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithCharTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithInheritanceCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithInheritanceCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithInheritanceCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithInheritanceCheckOnHost tablesWithInheritanceCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithInheritanceCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ForeignKeysWithNullValuesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ForeignKeysWithNullValuesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ForeignKeysWithNullValuesCheckOnHost.class)
    @ConditionalOnMissingBean
    public ForeignKeysWithNullValuesCheckOnHost foreignKeysWithNullValuesCheckOnHost(final PgConnection pgConnection) {
        return new ForeignKeysWithNullValuesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithNoDataCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithNoDataCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithNoDataCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithNoDataCheckOnHost tablesWithNoDataCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithNoDataCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link SelfReferencedForeignKeysCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link SelfReferencedForeignKeysCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(SelfReferencedForeignKeysCheckOnHost.class)
    @ConditionalOnMissingBean
    public SelfReferencedForeignKeysCheckOnHost selfReferencedForeignKeysCheckOnHost(final PgConnection pgConnection) {
        return new SelfReferencedForeignKeysCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithBlobTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithBlobTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithBlobTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithBlobTypeCheckOnHost columnsWithBlobTypeCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithBlobTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link TablesWithIncrementingColumnsCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link TablesWithIncrementingColumnsCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(TablesWithIncrementingColumnsCheckOnHost.class)
    @ConditionalOnMissingBean
    public TablesWithIncrementingColumnsCheckOnHost tablesWithIncrementingColumnsCheckOnHost(final PgConnection pgConnection) {
        return new TablesWithIncrementingColumnsCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithInconsistentTypesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithInconsistentTypesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithInconsistentTypesCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithInconsistentTypesCheckOnHost columnsWithInconsistentTypesCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithInconsistentTypesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link UnloggedTablesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link UnloggedTablesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(UnloggedTablesCheckOnHost.class)
    @ConditionalOnMissingBean
    public UnloggedTablesCheckOnHost unloggedTablesCheckOnHost(final PgConnection pgConnection) {
        return new UnloggedTablesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link UnloggedSequencesCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link UnloggedSequencesCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(UnloggedSequencesCheckOnHost.class)
    @ConditionalOnMissingBean
    public UnloggedSequencesCheckOnHost unloggedSequencesCheckOnHost(final PgConnection pgConnection) {
        return new UnloggedSequencesCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithEnumTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithEnumTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithEnumTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithEnumTypeCheckOnHost columnsWithEnumTypeCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithEnumTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link CyclicForeignKeysCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link CyclicForeignKeysCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(CyclicForeignKeysCheckOnHost.class)
    @ConditionalOnMissingBean
    public CyclicForeignKeysCheckOnHost cyclicForeignKeysCheckOnHost(final PgConnection pgConnection) {
        return new CyclicForeignKeysCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link PrimaryKeysWithIntegerTypeCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link PrimaryKeysWithIntegerTypeCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(PrimaryKeysWithIntegerTypeCheckOnHost.class)
    @ConditionalOnMissingBean
    public PrimaryKeysWithIntegerTypeCheckOnHost primaryKeysWithIntegerTypeCheckOnHost(final PgConnection pgConnection) {
        return new PrimaryKeysWithIntegerTypeCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link ColumnsWithNullableBooleanCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link ColumnsWithNullableBooleanCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(ColumnsWithNullableBooleanCheckOnHost.class)
    @ConditionalOnMissingBean
    public ColumnsWithNullableBooleanCheckOnHost columnsWithNullableBooleanCheckOnHost(final PgConnection pgConnection) {
        return new ColumnsWithNullableBooleanCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link PartitionedTablesWithoutPartitionsCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link PartitionedTablesWithoutPartitionsCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(PartitionedTablesWithoutPartitionsCheckOnHost.class)
    @ConditionalOnMissingBean
    public PartitionedTablesWithoutPartitionsCheckOnHost partitionedTablesWithoutPartitionsCheckOnHost(final PgConnection pgConnection) {
        return new PartitionedTablesWithoutPartitionsCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link UniqueIndexesWithNullableColumnsCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link UniqueIndexesWithNullableColumnsCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(UniqueIndexesWithNullableColumnsCheckOnHost.class)
    @ConditionalOnMissingBean
    public UniqueIndexesWithNullableColumnsCheckOnHost uniqueIndexesWithNullableColumnsCheckOnHost(final PgConnection pgConnection) {
        return new UniqueIndexesWithNullableColumnsCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link UniqueIndexesContainingAnotherUniqueKeyCheckOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link UniqueIndexesContainingAnotherUniqueKeyCheckOnHost} instance
     */
    @Bean
    @ConditionalOnClass(UniqueIndexesContainingAnotherUniqueKeyCheckOnHost.class)
    @ConditionalOnMissingBean
    public UniqueIndexesContainingAnotherUniqueKeyCheckOnHost uniqueIndexesContainingAnotherUniqueKeyCheckOnHost(final PgConnection pgConnection) {
        return new UniqueIndexesContainingAnotherUniqueKeyCheckOnHost(pgConnection);
    }

    /**
     * Creates the {@link StatisticsMaintenanceOnHost} bean.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     * @return a new {@link StatisticsMaintenanceOnHost} instance
     */
    @Bean
    @ConditionalOnClass(StatisticsMaintenanceOnHost.class)
    @ConditionalOnMissingBean
    public StatisticsMaintenanceOnHost statisticsMaintenanceOnHost(final PgConnection pgConnection) {
        return new StatisticsMaintenanceOnHostImpl(pgConnection);
    }
}
