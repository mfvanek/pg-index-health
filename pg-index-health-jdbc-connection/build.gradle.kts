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

description = "pg-index-health-jdbc-connection is a JDBC implementation of a connection to a high-availability PostgreSQL cluster."

dependencies {
    api(project(":pg-index-health-connection"))
    implementation(libs.apache.commons.dbcp2)

    testImplementation(project(":pg-index-health-testing"))
    testImplementation(testFixtures(project(":pg-index-health-model")))
    testImplementation(testFixtures(project(":pg-index-health-connection")))
    testImplementation("org.mockito:mockito-core")
    testImplementation(libs.equalsverifier)
    testImplementation(libs.awaitility)

    testRuntimeOnly(libs.jdbc.postgresql)

    testFixturesImplementation(libs.jspecify)
}

pitest {
    // Tests on a PostgreSQL cluster (PostgreSqlClusterWrapper) are too slow and heavy for mutation testing
    excludedTestClasses.set(
        setOf(
            "io.github.mfvanek.pg.connection.jdbc.JdbcPgConnectionOnClusterTest"
        )
    )
}
