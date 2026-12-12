/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.index.utils;

import io.github.mfvanek.pg.model.dbobject.DbObject;
import io.github.mfvanek.pg.model.table.TableNameAware;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Utility class for combining database objects into lists.
 * This class is not instantiable.
 */
public final class DuplicatedIndexesParser {

    private DuplicatedIndexesParser() {
        throw new UnsupportedOperationException();
    }

    /**
     * Combines given database objects into list.
     *
     * @param firstObject  first database object; must not be null
     * @param secondObject second database object; must not be null
     * @param otherObjects other database objects
     * @param <T>          the type of the list elements
     * @return combined list of database objects
     */
    @SafeVarargs
    public static <T extends TableNameAware & DbObject> List<T> combine(final T firstObject,
                                                                        final T secondObject,
                                                                        final T... otherObjects) {
        Objects.requireNonNull(firstObject, "firstObject cannot be null");
        Objects.requireNonNull(secondObject, "secondObject cannot be null");
        if (Stream.of(otherObjects).anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("otherObjects cannot contain nulls");
        }
        final Stream<T> basePart = Stream.of(firstObject, secondObject);
        return Stream.concat(basePart, Stream.of(otherObjects))
            .toList();
    }
}
