/**
 * Defines the {@code io.github.mfvanek.pg.core} module, which contains database checks executed on a single PostgreSQL host.
 * <p>
 * The module provides host-level checks, result-set extractors that map query results to domain objects,
 * statistics management and utilities for reading and executing SQL queries.
 */
module io.github.mfvanek.pg.core {
    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires io.github.mfvanek.pg.connection;
    requires java.logging;
    requires java.sql;

    exports io.github.mfvanek.pg.core.checks.common;
    exports io.github.mfvanek.pg.core.checks.host;
    exports io.github.mfvanek.pg.core.checks.extractors;
    exports io.github.mfvanek.pg.core.statistics;

    exports io.github.mfvanek.pg.core.utils;
    exports io.github.mfvanek.pg.core.utils.exception;
}
