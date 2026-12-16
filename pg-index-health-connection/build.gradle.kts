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
    id("pg-index-health.mandatory-test-fixtures-javadoc")
}

description = "pg-index-health-connection is a driver-agnostic abstraction of a connection to a high-availability PostgreSQL cluster."

dependencies {
    api(project(":pg-index-health-model"))

    testImplementation(testFixtures(project(":pg-index-health-model")))
    testImplementation("org.mockito:mockito-core")
    testImplementation(libs.equalsverifier)
    testImplementation(libs.awaitility)
    testImplementation(libs.arch.unit)

    testFixturesImplementation(libs.jspecify)
}
