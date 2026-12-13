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

import io.github.mfvanek.pg.core.utils.QueryExecutors;

import java.util.Objects;
import java.util.function.Function;

/**
 * A list of standard diagnostics with corresponding SQL queries and query executors.
 *
 * @author Ivan Vakhrushev
 * @see QueryExecutor
 * @see QueryExecutors
 */
@SuppressWarnings("PMD.ExcessivePublicCount")
public enum Diagnostic implements CheckInfo {

    /**
     * Check for index bloat.
     */
    BLOATED_INDEXES(StandardCheckInfo::ofBloat),
    /**
     * Check for table bloat.
     */
    BLOATED_TABLES(StandardCheckInfo::ofBloat),
    /**
     * Check for duplicated (completely identical) indexes.
     */
    DUPLICATED_INDEXES,
    /**
     * Check for foreign keys without associated indexes.
     */
    FOREIGN_KEYS_WITHOUT_INDEX,
    /**
     * Check for indexes with null values.
     */
    INDEXES_WITH_NULL_VALUES,
    /**
     * Check for intersected (partially identical) indexes.
     */
    INTERSECTED_INDEXES,
    /**
     * Check for invalid (broken) indexes.
     */
    INVALID_INDEXES,
    /**
     * Check for tables with potentially missing indexes.
     */
    TABLES_WITH_MISSING_INDEXES(StandardCheckInfo::ofCluster),
    /**
     * Check for tables without a primary key.
     */
    TABLES_WITHOUT_PRIMARY_KEY,
    /**
     * Check for unused indexes.
     */
    UNUSED_INDEXES(StandardCheckInfo::ofCluster),
    /**
     * Check for tables without description.
     */
    TABLES_WITHOUT_DESCRIPTION,
    /**
     * Check for columns without description.
     */
    COLUMNS_WITHOUT_DESCRIPTION,
    /**
     * Check for columns with {@code json} type.
     */
    COLUMNS_WITH_JSON_TYPE,
    /**
     * Check for columns of serial types that are not primary keys.
     */
    COLUMNS_WITH_SERIAL_TYPES,
    /**
     * Check for procedures/functions without description.
     */
    FUNCTIONS_WITHOUT_DESCRIPTION,
    /**
     * Check for indexes that contain boolean values.
     */
    INDEXES_WITH_BOOLEAN,
    /**
     * Check for not valid constraints.
     */
    NOT_VALID_CONSTRAINTS,
    /**
     * Check for B-tree indexes on array columns.
     */
    BTREE_INDEXES_ON_ARRAY_COLUMNS,
    /**
     * Check for sequence overflow.
     */
    SEQUENCE_OVERFLOW(StandardCheckInfo::ofRemainingPercentage),
    /**
     * Check for primary key columns with serial types (smallserial/serial/bigserial).
     */
    PRIMARY_KEYS_WITH_SERIAL_TYPES,
    /**
     * Check for duplicated (completely identical) foreign keys.
     */
    DUPLICATED_FOREIGN_KEYS,
    /**
     * Check for intersected (partially identical) foreign keys.
     */
    INTERSECTED_FOREIGN_KEYS,
    /**
     * Check for objects whose names have a length of {@code max_identifier_length}.
     */
    POSSIBLE_OBJECT_NAME_OVERFLOW,
    /**
     * Check for tables that are not linked to other tables.
     */
    TABLES_NOT_LINKED_TO_OTHERS,
    /**
     * Check for foreign keys where the type of the constrained column does not match the type in the referenced table.
     */
    FOREIGN_KEYS_WITH_UNMATCHED_COLUMN_TYPE,
    /**
     * Check for tables with zero or one column.
     */
    TABLES_WITH_ZERO_OR_ONE_COLUMN,
    /**
     * Check for objects whose names do not follow the naming convention.
     */
    OBJECTS_NOT_FOLLOWING_NAMING_CONVENTION,
    /**
     * Check for columns whose names do not follow the naming convention.
     */
    COLUMNS_NOT_FOLLOWING_NAMING_CONVENTION,
    /**
     * Check for primary keys with columns of a fixed length {@code varchar} type.
     */
    PRIMARY_KEYS_WITH_VARCHAR,
    /**
     * Check for columns with a fixed length {@code varchar} type.
     */
    COLUMNS_WITH_FIXED_LENGTH_VARCHAR,
    /**
     * Check for indexes with unnecessary where-clause on a not null column.
     */
    INDEXES_WITH_UNNECESSARY_WHERE_CLAUSE,
    /**
     * Check for primary keys that are the most likely natural keys.
     */
    PRIMARY_KEYS_THAT_MOST_LIKELY_NATURAL_KEYS,
    /**
     * Check for columns with {@code money} type.
     */
    COLUMNS_WITH_MONEY_TYPE,
    /**
     * Check for indexes in which columns with the {@code timestamp} or {@code timestamptz} type are not the last.
     */
    INDEXES_WITH_TIMESTAMP_IN_THE_MIDDLE,
    /**
     * Check for columns with {@code timestamp} or {@code timetz} type.
     */
    COLUMNS_WITH_TIMESTAMP_OR_TIMETZ_TYPE,
    /**
     * Check for tables where the primary key column is not the first column in the table.
     */
    TABLES_WHERE_PRIMARY_KEY_COLUMNS_NOT_FIRST,
    /**
     * Check for tables that have all columns besides the primary key that are nullable.
     */
    TABLES_WHERE_ALL_COLUMNS_NULLABLE_EXCEPT_PK,
    /**
     * Check for columns of type {@code char}, {@code char(n)}, {@code character(n)} or {@code bpchar(n)}.
     */
    COLUMNS_WITH_CHAR_TYPE,
    /**
     * Check for tables with inheritance.
     */
    TABLES_WITH_INHERITANCE,
    /**
     * Check for composite (multi-column) foreign keys with nullable columns that are not defined with MATCH FULL.
     */
    FOREIGN_KEYS_WITH_NULL_VALUES,
    /**
     * Check for tables with no data.
     */
    TABLES_WITH_NO_DATA(StandardCheckInfo::ofRuntime),
    /**
     * Check for self-referenced foreign keys without {@code ON DELETE CASCADE} or {@code ON DELETE SET NULL}.
     */
    SELF_REFERENCED_FOREIGN_KEYS,
    /**
     * Check for columns with {@code oid} or {@code lo} blob type.
     */
    COLUMNS_WITH_BLOB_TYPE,
    /**
     * Check for tables with incrementing column names (e.g., {@code phone1}, {@code phone2}) indicating de-normalization.
     */
    TABLES_WITH_INCREMENTING_COLUMNS,
    /**
     * Check for columns that share the same name but have different data types across tables.
     */
    COLUMNS_WITH_INCONSISTENT_TYPES,
    /**
     * Check for unlogged tables.
     */
    UNLOGGED_TABLES,
    /**
     * Check for unlogged sequences.
     */
    UNLOGGED_SEQUENCES,
    /**
     * Check for columns with an enum type.
     */
    COLUMNS_WITH_ENUM_TYPE,
    /**
     * Check for cyclic foreign keys (cyclical relationships between tables).
     */
    CYCLIC_FOREIGN_KEYS,
    /**
     * Check for single-column primary keys of {@code smallint} or {@code integer} type with generated values.
     */
    PRIMARY_KEYS_WITH_INTEGER_TYPE,
    /**
     * Check for columns of the {@code boolean} type that allow {@code null} values.
     */
    COLUMNS_WITH_NULLABLE_BOOLEAN,
    /**
     * Check for partitioned tables that have no partitions.
     */
    PARTITIONED_TABLES_WITHOUT_PARTITIONS,
    /**
     * Check for unique indexes with nullable columns that do not prevent duplicates when a column contains {@code null}.
     */
    UNIQUE_INDEXES_WITH_NULLABLE_COLUMNS,
    /**
     * Check for unique indexes whose key columns contain all key columns of another unique index.
     */
    UNIQUE_INDEXES_CONTAINING_ANOTHER_UNIQUE_KEY;

    private final CheckInfo inner;

    /**
     * Constructs a new static diagnostic.
     * <p>
     * The inner {@link CheckInfo} is created as a static check based on the name of the enum constant.
     */
    Diagnostic() {
        this.inner = StandardCheckInfo.ofStatic(name());
    }

    /**
     * Constructs a new diagnostic with a factory for creating {@link CheckInfo}.
     * <p>
     * The inner {@link CheckInfo} is created by applying the provided factory to the name of the enum constant.
     *
     * @param checkInfoFactory a factory function that accepts a {@code String} (the name of the current object)
     *                         and produces a {@code CheckInfo} instance; must not be null
     */
    Diagnostic(final Function<String, CheckInfo> checkInfoFactory) {
        this.inner = Objects.requireNonNull(checkInfoFactory).apply(name());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return inner.getName();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ExecutionTopology getExecutionTopology() {
        return inner.getExecutionTopology();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getSqlQuery() {
        return inner.getSqlQuery();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public QueryExecutor getQueryExecutor() {
        return inner.getQueryExecutor();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isRuntime() {
        return inner.isRuntime();
    }
}
