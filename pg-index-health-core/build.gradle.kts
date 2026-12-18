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
    id("pg-index-health.mandatory-javadoc")
    id("pg-index-health.mandatory-test-fixtures-javadoc")
}

description = "pg-index-health-core is an embeddable schema linter for PostgreSQL that detects common anti-patterns and promotes best practices on a specific host."

// The SQL queries come from the pg-index-health-sql git submodule, which also brings along
// repository files (CLAUDE.md, CONTRIBUTING.md, LICENSE, README.md, .github/, etc.).
// Only the SQL files are needed at runtime, so keep everything else out of the JAR.
tasks.processResources {
    include("sql/**")
}

dependencies {
    api(project(":pg-index-health-model"))
    api(project(":pg-index-health-connection"))

    testImplementation(project(":pg-index-health-testing"))
    testImplementation(testFixtures(project(":pg-index-health-model")))
    testImplementation(testFixtures(project(":pg-index-health-connection")))
    testImplementation(testFixtures(project(":pg-index-health-jdbc-connection")))
    testImplementation(project(":pg-index-health-jdbc-connection"))
    testImplementation(project(":pg-index-health-r2dbc-connection"))
    testImplementation("org.mockito:mockito-core")
    testImplementation(libs.slf4j.simple)
    testImplementation(libs.slf4j.jul)
    testImplementation(libs.arch.unit)

    testRuntimeOnly(libs.jdbc.postgresql)
    testRuntimeOnly(libs.r2dbc.postgresql)

    testFixturesImplementation(libs.jspecify)
    testFixturesImplementation(libs.apache.commons.lang3)
    testFixturesImplementation(libs.jdbc.postgresql)
    testFixturesImplementation(project(":pg-index-health-testing"))
    testFixturesImplementation(project(":pg-index-health-jdbc-connection"))
    testFixturesImplementation(platform(libs.junit.bom))
    testFixturesImplementation("org.junit.platform:junit-platform-launcher")
    testFixturesImplementation(libs.slf4j.jul)
}
