/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.host;

import java.util.Map;
import java.util.Set;

/**
 * An implementation of {@link PgUrlParser} for PostgreSQL JDBC connection URLs.
 *
 * @author Ivan Vakhrushev
 * @see JdbcPgUrlParser
 * @since 0.61.0
 */
final class JdbcPgUrlParserImpl extends AbstractPgUrlParser {

    /**
     * The only instance of the parser.
     */
    static final JdbcPgUrlParserImpl INSTANCE = new JdbcPgUrlParserImpl();

    private JdbcPgUrlParserImpl() {
        super(
            Set.of(JdbcPgUrlParser.URL_HEADER),
            Set.of("targetServerType=primary", "targetServerType=master"),
            Set.of("targetServerType=slave", "targetServerType=secondary"),
            Map.ofEntries(
                Map.entry("targetServerType", "primary"),
                Map.entry("hostRecheckSeconds", "2"),
                Map.entry("connectTimeout", "1"),
                Map.entry("socketTimeout", "600")
            )
        );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    String toSingleHostPrefix(final String prefix) {
        return prefix;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    String toCommonUrlPrefix(final String prefix) {
        return prefix;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    boolean allowsMultipleHosts(final String prefix) {
        return true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The PostgreSQL JDBC driver does not support credentials in the URL: it would treat them as a part of the host name.
     */
    @Override
    boolean allowsCredentials() {
        return false;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The PostgreSQL JDBC driver treats {@code #} as a part of the database name: {@code /db#x} connects to the database {@code db#x}.
     */
    @Override
    String fragmentStart() {
        return "";
    }
}
