/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.query;

import io.github.mfvanek.pg.model.validation.Validators;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * An immutable SQL query with named parameters (e.g. {@code :schema_name_param}), parsed once on creation.
 * <p>
 * The query is driver-agnostic: a driver adapter renders it with its own bind markers (see {@link BindMarkers})
 * and binds the values of parameters in order of their occurrence (see {@link #resolveParameterValues(Map)}).
 * Every occurrence of a parameter gets its own bind marker, even if the name is repeated.
 * Two queries are equal when their original texts are equal.
 * <p>
 * Named parameters inside string literals, quoted identifiers, comments and array slices are not recognized;
 * a type cast ({@code ::}) is not a parameter either.
 * Dollar-quoted strings ({@code $$...$$}) are not supported: named parameters are recognized inside them, so use ordinary quotes.
 * <p>
 * The rest of the text is passed to the driver as is. The JDBC driver treats a question mark as a bind marker,
 * so PostgreSQL operators with it ({@code ?}, {@code ?|}, {@code ?&}, {@code @?}) work only with R2DBC,
 * and their escaped form ({@code ??}) works only with JDBC. Functions such as {@code jsonb_exists(data, 'key')} work with both drivers.
 *
 * @author Ivan Vakhrushev
 * @since 0.61.0
 */
public final class SqlQuery {

    private final String sql;
    private final List<String> textSegments;
    private final List<String> parameterNames;

    private SqlQuery(final String sql) {
        this.sql = Validators.notBlank(sql, "sql");
        final NamedParametersParser.ParsedQuery parsedQuery = NamedParametersParser.parse(this.sql);
        this.textSegments = parsedQuery.textSegments();
        this.parameterNames = parsedQuery.parameterNames();
    }

    /**
     * Retrieves the original text of the query with named parameters.
     *
     * @return the original SQL query
     */
    public String getSql() {
        return sql;
    }

    /**
     * Retrieves the names of parameters in order of their occurrence in the query.
     * A name occurs in the list as many times as the parameter occurs in the query.
     *
     * @return an unmodifiable list of parameter names; never null
     */
    public List<String> getParameterNames() {
        return parameterNames;
    }

    /**
     * Renders the query for a driver: every occurrence of a named parameter is replaced with a bind marker of the given style.
     *
     * @param markers the style of bind markers; must not be null
     * @return the SQL query with positional bind markers
     */
    public String render(final BindMarkers markers) {
        Objects.requireNonNull(markers, "markers cannot be null");
        final StringBuilder result = new StringBuilder(sql.length());
        result.append(textSegments.get(0));
        for (int i = 0; i < parameterNames.size(); ++i) {
            result.append(markers.markerFor(i + 1))
                .append(textSegments.get(i + 1));
        }
        return result.toString();
    }

    /**
     * Resolves the values to bind to the rendered query, in order of parameter occurrence.
     * Values for names the query does not use are ignored.
     *
     * @param parameters the values of named parameters; must not be null
     * @return an unmodifiable list of values, one per parameter occurrence; never null
     * @throws IllegalArgumentException if the query uses a parameter that is not specified
     * @throws NullPointerException     if a value of a used parameter is null
     */
    public List<Object> resolveParameterValues(final Map<String, ?> parameters) {
        Objects.requireNonNull(parameters, "parameters cannot be null");
        final List<Object> values = new ArrayList<>(parameterNames.size());
        for (final String name : parameterNames) {
            if (!parameters.containsKey(name)) {
                throw new IllegalArgumentException("Parameter '" + name + "' is not specified");
            }
            values.add(Objects.requireNonNull(parameters.get(name), () -> "Value of parameter '" + name + "' cannot be null"));
        }
        return List.copyOf(values);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof final SqlQuery that)) {
            return false;
        }

        return Objects.equals(sql, that.sql);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Objects.hashCode(sql);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return SqlQuery.class.getSimpleName() + '{' +
            "sql='" + sql + '\'' +
            ", parameterNames=" + parameterNames +
            '}';
    }

    /**
     * Creates a {@code SqlQuery} from the given SQL text with named parameters.
     *
     * @param sql the SQL query; must not be null or blank
     * @return {@code SqlQuery} instance
     */
    public static SqlQuery of(final String sql) {
        return new SqlQuery(sql);
    }
}
