/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.h2;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Demo application with H2 datasource and without PostgreSQL.
 */
@SpringBootApplication
public class H2DemoApplication {

    /**
     * Constructs a new instance of {@code H2DemoApplication}.
     */
    public H2DemoApplication() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Starts the demo application.
     *
     * @param args the command line arguments
     */
    public static void main(final String[] args) {
        SpringApplication.run(H2DemoApplication.class, args);
    }
}
