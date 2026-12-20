/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

plugins {
    id("pg-index-health.java-library")
    id("pg-index-health.pitest")
    id("pg-index-health.mandatory-javadoc")
}

description = "pg-index-health-test-autoconfigure is a driver-agnostic Spring Boot autoconfiguration of pg-index-health checks"

dependencies {
    api(project(":pg-index-health-connection"))
    api(project(":pg-index-health-core"))

    implementation(libs.spring.boot.v4.autoconfigure)

    annotationProcessor(libs.spring.boot.v4.autoconfigure.processor)

    testImplementation(libs.spring.boot.v4.starter.test)
    testImplementation(libs.arch.unit)
}

tasks {
    jar {
        manifest {
            attributes("Automatic-Module-Name" to "io.github.mfvanek.pg.spring.autoconfigure")
        }
    }
}
