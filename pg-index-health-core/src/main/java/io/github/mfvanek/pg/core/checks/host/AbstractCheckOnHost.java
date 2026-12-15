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
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.core.checks.common.CheckInfo;
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.common.ExecutionTopology;
import io.github.mfvanek.pg.core.checks.common.StandardCheckInfo;
import io.github.mfvanek.pg.core.utils.QueryParameters;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.dbobject.DbObject;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * An abstract implementation of the {@link DatabaseCheckOnHost} interface, providing
 * a framework for checks to be performed on a specific PostgreSQL host.
 * <p>
 * Subclasses are required to define the specific check logic in the {@link AbstractCheckOnHost#doCheck(PgContext)} method.
 *
 * @param <T> the type of the database object on which the check is performed
 * @author Ivan Vakhrushev
 * @see StandardCheckInfo
 * @since 0.6.0
 */
public abstract class AbstractCheckOnHost<T extends DbObject> implements DatabaseCheckOnHost<T> {

    /**
     * An original java type representing a database object.
     */
    protected final Class<T> type;
    /**
     * A connection to a specific host in the cluster.
     */
    protected final PgConnection pgConnection;
    /**
     * Represents the configuration and metadata for a specific diagnostic or
     * check to be performed on a PostgreSQL host.
     */
    protected final CheckInfo checkInfo;
    /**
     * The extractor that maps a single row of the query result to a domain object.
     */
    protected final DbRowExtractor<T> rowMapper;

    /**
     * Constructs a new instance of {@code AbstractCheckOnHost} with the specified parameters.
     *
     * @param type         the type of the entity being checked; must not be null
     * @param pgConnection the PostgreSQL connection associated with this check; must not be null
     * @param checkInfo    the diagnostic defining the check configuration; must not be null
     * @param rowMapper    the extractor used to map rows of the query result to domain objects; must not be null
     * @see StandardCheckInfo
     */
    protected AbstractCheckOnHost(final Class<T> type,
                                  final PgConnection pgConnection,
                                  final CheckInfo checkInfo,
                                  final DbRowExtractor<T> rowMapper) {
        this.type = Objects.requireNonNull(type, "type cannot be null");
        this.pgConnection = Objects.requireNonNull(pgConnection, "pgConnection cannot be null");
        this.checkInfo = Objects.requireNonNull(checkInfo, "checkInfo cannot be null");
        this.rowMapper = Objects.requireNonNull(rowMapper, "rowMapper cannot be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final Class<T> getType() {
        return type;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final PgHost getHost() {
        return pgConnection.getHost();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final List<T> check(final PgContext ctx, final Predicate<? super T> exclusionsFilter) {
        final List<T> afterExclusions = doCheck(ctx).stream()
            .filter(exclusionsFilter)
            .toList();
        return postProcessResults(afterExclusions);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return checkInfo.getName();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isRuntime() {
        return checkInfo.isRuntime();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ExecutionTopology getExecutionTopology() {
        return checkInfo.getExecutionTopology();
    }

    /**
     * Executes the check in the specified schema.
     * Subclasses may override this method to provide custom check logic.
     *
     * @param ctx       check's context with the specified schema; must not be null
     * @return list of deviations from the specified rule
     */
    protected List<T> doCheck(final PgContext ctx) {
        return executeQuery(ctx, rowMapper);
    }

    /**
     * Performs an additional post-processing pass over the results that remain after the exclusion predicate has been applied.
     * <p>
     * Most checks report each row independently, so the default implementation returns the list unchanged.
     * Checks whose deviation is a property of a <i>group</i> of rows (for example {@code COLUMNS_WITH_INCONSISTENT_TYPES},
     * where a column name is reported only because several tables declare it with conflicting types) must re-evaluate that
     * group invariant here: once the caller excludes some rows, the survivors may no longer violate the rule.
     *
     * @param afterExclusions the results remaining after applying the exclusion predicate; must not be null
     * @return the final list of deviations; never null
     * @since 0.41.1
     */
    protected List<T> postProcessResults(final List<T> afterExclusions) {
        return afterExclusions;
    }

    /**
     * Executes a query associated with a diagnostic and extracts the result.
     * Named parameters of the query are bound from the given context (see {@link QueryParameters}).
     *
     * @param ctx       check's context with the specified schema; must not be null
     * @param rse       the extractor used to map each row of the query result; must not be null
     * @return list of deviations from the specified rule
     */
    protected final List<T> executeQuery(final PgContext ctx,
                                         final DbRowExtractor<T> rse) {
        return pgConnection.executeQuery(checkInfo.getSqlQuery(), QueryParameters.of(ctx), rse);
    }
}
