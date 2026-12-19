/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.r2dbc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Demo application with PostgreSQL R2DBC connection factory.
 */
@SpringBootApplication
public class PostgresR2dbcDemoApplication {

    /**
     * Constructs a new instance of {@code PostgresR2dbcDemoApplication}.
     */
    public PostgresR2dbcDemoApplication() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Starts the demo application.
     *
     * @param args the command line arguments
     */
    public static void main(final String[] args) {
        SpringApplication.run(PostgresR2dbcDemoApplication.class, args);
    }
}
