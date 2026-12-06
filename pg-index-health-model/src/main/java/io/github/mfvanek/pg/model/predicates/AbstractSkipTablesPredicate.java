/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.predicates;

import io.github.mfvanek.pg.model.constraint.ConstraintNameAware;
import io.github.mfvanek.pg.model.constraint.ConstraintsAware;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.dbobject.DbObject;
import io.github.mfvanek.pg.model.table.TableNameAware;
import io.github.mfvanek.pg.model.validation.Validators;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Abstract base class for predicates that skip specific database tables.
 * <p>
 * This class provides a mechanism to test whether a {@link DbObject} represents
 * a table that should be skipped, based on a set of fully qualified table names.
 * Subclasses can define specific sets of table names to be skipped by providing
 * them at instantiation.
 * </p>
 *
 * @author Ivan Vakhrushev
 * @see Predicate
 * @since 0.13.3
 */
abstract class AbstractSkipTablesPredicate implements Predicate<DbObject> {

    /**
     * A set of fully qualified table names that should be skipped.
     */
    private final Set<String> fullyQualifiedTableNamesToSkip;

    /**
     * Constructs a new instance of {@code AbstractSkipTablesPredicate} with the given schema context
     * and a collection of raw table names to skip.
     * <p>
     * The provided table names are enriched with the schema from {@link PgContext}
     * to ensure that fully qualified names are used for comparison.
     * </p>
     *
     * @param ctx                 the schema context used to enrich table names
     * @param rawTableNamesToSkip the collection of raw table names to skip, without schema enrichment
     * @throws NullPointerException if {@code ctx} or {@code rawTableNamesToSkip} is null
     */
    AbstractSkipTablesPredicate(final PgContext ctx, final Collection<String> rawTableNamesToSkip) {
        this.fullyQualifiedTableNamesToSkip = prepareFullyQualifiedNamesToSkip(ctx, rawTableNamesToSkip);
    }

    /**
     * Evaluates this predicate on the given {@code DbObject}.
     * <p>
     * Returns {@code false} if the {@code DbObject} is a {@link TableNameAware} instance
     * with a table name that matches any of the fully qualified table names to skip.
     * For a {@link ConstraintsAware} instance (for example, a cycle of foreign keys that spans several tables)
     * the table of every constraint is checked, not only the first one.
     * Otherwise, returns {@code true}.
     * </p>
     *
     * @param dbObject the database object to test; must not be null
     * @return {@code false} if the {@code DbObject} matches a table name in the skip set, {@code true} otherwise
     */
    @Override
    public boolean test(final DbObject dbObject) {
        if (fullyQualifiedTableNamesToSkip.isEmpty()) {
            return true;
        }
        if (dbObject instanceof final ConstraintsAware cs) {
            for (final ConstraintNameAware c : cs.getConstraints()) {
                if (shouldSkip(c)) {
                    return false;
                }
            }
        }
        if (dbObject instanceof final TableNameAware t) {
            return !shouldSkip(t);
        }
        return true;
    }

    private boolean shouldSkip(final TableNameAware tableNameAware) {
        return fullyQualifiedTableNamesToSkip.contains(tableNameAware.getTableName().toLowerCase(Locale.ROOT));
    }

    /**
     * Prepares a set of fully qualified names to skip by enriching each raw name with schema information from the provided
     * PostgreSQL context and converting it to lowercase for case-insensitive matching.
     *
     * @param ctx            the PostgreSQL context used to enrich each raw name with schema information; must not be null
     * @param rawNamesToSkip the collection of raw names to skip; must not be null
     * @return an unmodifiable {@link Set} of fully qualified names to skip, in lowercase
     * @throws NullPointerException if {@code ctx} or {@code rawNamesToSkip} is null
     */
    static Set<String> prepareFullyQualifiedNamesToSkip(final PgContext ctx,
                                                        final Collection<String> rawNamesToSkip) {
        Objects.requireNonNull(ctx, "ctx cannot be null");
        return Objects.requireNonNull(rawNamesToSkip, "rawNamesToSkip cannot be null")
            .stream()
            .map(ctx::enrichWithSchema)
            .map(s -> s.toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Prepares a set of names to skip by converting each raw name to lowercase for case-insensitive matching.
     *
     * @param rawNamesToSkip the collection of raw names to skip; must not be null
     * @return an unmodifiable {@link Set} of names to skip, in lowercase
     * @throws NullPointerException if {@code ctx} or {@code rawNamesToSkip} is null
     */
    static Set<String> prepareNamesToSkip(final Collection<String> rawNamesToSkip) {
        return Objects.requireNonNull(rawNamesToSkip, "rawNamesToSkip cannot be null")
            .stream()
            .map(s -> s.toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Collects the given names to skip into a list, after validating that each of them is non-null and non-blank.
     * <p>
     * Duplicates are preserved here; they are eliminated later when the names are collected into a set.
     * </p>
     *
     * @param rawNameToSkip          the first raw name to skip; must not be null and non-blank
     * @param otherRawNamesToSkip    other raw names to skip; must not be null and must not contain null or blank elements
     * @param argumentName           the name of the first argument being checked
     * @param otherNamesArgumentName the name of the varargs argument being checked
     * @return a {@link List} with the first name followed by the other names
     * @throws IllegalArgumentException if any of the names is blank
     * @throws NullPointerException     if {@code rawNameToSkip}, {@code otherRawNamesToSkip} or any of its elements is null
     */
    static List<String> collectNamesToSkip(final String rawNameToSkip,
                                           final String[] otherRawNamesToSkip,
                                           final String argumentName,
                                           final String otherNamesArgumentName) {
        Validators.notBlank(rawNameToSkip, argumentName);
        Objects.requireNonNull(otherRawNamesToSkip, otherNamesArgumentName + " cannot be null");
        final List<String> namesToSkip = new ArrayList<>(otherRawNamesToSkip.length + 1);
        namesToSkip.add(rawNameToSkip);
        for (final String otherRawNameToSkip : otherRawNamesToSkip) {
            namesToSkip.add(Validators.notBlank(otherRawNameToSkip, otherNamesArgumentName + " element"));
        }
        return namesToSkip;
    }
}
