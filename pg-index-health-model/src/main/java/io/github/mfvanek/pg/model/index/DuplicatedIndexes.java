/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.index;

import io.github.mfvanek.pg.model.dbobject.DbObject;
import io.github.mfvanek.pg.model.dbobject.PgObjectType;
import io.github.mfvanek.pg.model.index.utils.DuplicatedIndexesParser;
import io.github.mfvanek.pg.model.table.TableNameAware;
import io.github.mfvanek.pg.model.validation.Validators;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * An immutable representation of duplicated (or intersected) indexes in a database.
 * <p>
 * The order of indexes is significant and is kept as given: the first index is the one that can be dropped,
 * and the following indexes make it redundant. That is why indexes are passed as a {@code List}.
 * </p>
 *
 * @author Ivan Vakhrushev
 * @see TableNameAware
 * @see IndexWithColumns
 */
public final class DuplicatedIndexes implements DbObject, TableNameAware, IndexesAware, Comparable<DuplicatedIndexes> {

    /**
     * The field name for the list of duplicated indexes.
     */
    public static final String INDEXES_FIELD = "indexes";
    /**
     * The field name for the total size of duplicated indexes in bytes.
     */
    public static final String TOTAL_SIZE_FIELD = "totalSize";

    private final List<IndexWithColumns> indexes;
    private final long totalSize;
    private final String name;

    private DuplicatedIndexes(final List<IndexWithColumns> indexes) {
        final List<IndexWithColumns> defensiveCopy = List.copyOf(Objects.requireNonNull(indexes, INDEXES_FIELD + " cannot be null"));
        Validators.validateThatTableIsTheSame(defensiveCopy);
        this.indexes = defensiveCopy;
        this.totalSize = defensiveCopy.stream()
            .mapToLong(IndexWithColumns::getIndexSizeInBytes)
            .sum();
        this.name = defensiveCopy.stream()
            .map(IndexWithColumns::getIndexName)
            .collect(Collectors.joining(","));
    }

    /**
     * {@inheritDoc}
     * <p>
     * Names of all duplicated indexes in the given order, separated by commas.
     * </p>
     */
    @Override
    public String getName() {
        return name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PgObjectType getObjectType() {
        return PgObjectType.INDEX;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getTableName() {
        return indexes.get(0).getTableName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The first index is the one that can be dropped.
     * </p>
     */
    @Override
    public List<IndexWithColumns> getIndexes() {
        return indexes;
    }

    /**
     * Retrieves the total size in bytes of all duplicated indexes.
     *
     * @return size in bytes
     */
    public long getTotalSize() {
        return totalSize;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof final DuplicatedIndexes that)) {
            return false;
        }

        return Objects.equals(indexes, that.indexes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Objects.hashCode(indexes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int compareTo(final DuplicatedIndexes other) {
        Objects.requireNonNull(other, "other cannot be null");
        final String thisTableName = getTableName();
        final String otherTableName = other.getTableName();
        if (!thisTableName.equals(otherTableName)) {
            return thisTableName.compareTo(otherTableName);
        }
        return getName().compareTo(other.getName());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return DuplicatedIndexes.class.getSimpleName() + '{' +
            TABLE_NAME_FIELD + "='" + getTableName() + '\'' +
            ", " + TOTAL_SIZE_FIELD + '=' + totalSize +
            ", " + INDEXES_FIELD + '=' + indexes +
            '}';
    }

    /**
     * Constructs a {@code DuplicatedIndexes} object from a given list of indexes.
     * The first index is the one that can be dropped.
     *
     * @param duplicatedIndexes list of duplicated indexes; must not be null and must contain at least two items
     * @return {@code DuplicatedIndexes}
     */
    public static DuplicatedIndexes of(final List<IndexWithColumns> duplicatedIndexes) {
        return new DuplicatedIndexes(duplicatedIndexes);
    }

    /**
     * Constructs a {@code DuplicatedIndexes} object from given indexes.
     * The first index is the one that can be dropped.
     *
     * @param firstIndex   the first index; must not be null
     * @param secondIndex  the second index; must not be null
     * @param otherIndexes other indexes
     * @return {@code DuplicatedIndexes}
     */
    public static DuplicatedIndexes of(final IndexWithColumns firstIndex,
                                       final IndexWithColumns secondIndex,
                                       final IndexWithColumns... otherIndexes) {
        return new DuplicatedIndexes(DuplicatedIndexesParser.combine(firstIndex, secondIndex, otherIndexes));
    }
}
