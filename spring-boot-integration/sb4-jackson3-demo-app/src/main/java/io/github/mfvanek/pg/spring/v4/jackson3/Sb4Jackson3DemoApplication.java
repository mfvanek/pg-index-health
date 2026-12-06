/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.v4.jackson3;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Demo application with PostgreSQL datasource and Jackson 3.
 */
@SpringBootApplication
public class Sb4Jackson3DemoApplication {

    /**
     * Constructs a new instance of {@code Sb4Jackson3DemoApplication}.
     */
    public Sb4Jackson3DemoApplication() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Starts the demo application.
     *
     * @param args the command line arguments
     */
    public static void main(final String[] args) {
        SpringApplication.run(Sb4Jackson3DemoApplication.class, args);
    }
}
