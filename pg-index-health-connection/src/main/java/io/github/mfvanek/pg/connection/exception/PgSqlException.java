/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.exception;

import org.jspecify.annotations.Nullable;

import java.io.Serial;
import java.util.Objects;

/**
 * Custom unchecked exception for SQL errors.
 * <p>
 * It does not depend on a particular database driver: driver adapters wrap their own exceptions into it
 * and pass the SQLSTATE error code reported by the database.
 *
 * @author Ivan Vakhrushev
 * @since 0.5.0
 */
public class PgSqlException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = -8308707155303546709L;

    /**
     * The SQLSTATE error code reported by the database or null if it is unknown.
     */
    @Nullable
    private final String sqlState;

    /**
     * Constructs a new instance of {@code PgSqlException}.
     *
     * @param message  the detail message; may be null
     * @param sqlState the SQLSTATE error code reported by the database; may be null
     * @param cause    the driver-specific exception that caused this exception; must not be null
     * @since 0.61.0
     */
    public PgSqlException(@Nullable final String message, @Nullable final String sqlState, final Throwable cause) {
        super(message, Objects.requireNonNull(cause, "cause cannot be null"));
        this.sqlState = sqlState;
    }

    /**
     * Retrieves the SQLSTATE error code reported by the database.
     *
     * @return the SQLSTATE error code or null if it is unknown
     * @since 0.61.0
     */
    @Nullable
    public String getSqlState() {
        return sqlState;
    }
}
