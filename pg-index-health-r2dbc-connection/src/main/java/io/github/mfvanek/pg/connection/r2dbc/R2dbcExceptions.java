/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.r2dbc;

import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.r2dbc.spi.R2dbcException;

final class R2dbcExceptions {

    private R2dbcExceptions() {
        throw new UnsupportedOperationException();
    }

    static PgSqlException wrap(final R2dbcException cause) {
        return new PgSqlException(cause.getMessage(), cause.getSqlState(), cause);
    }
}
