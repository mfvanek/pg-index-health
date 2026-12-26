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

description = "pg-index-health-r2dbc-connection is an R2DBC implementation of a connection to a high-availability PostgreSQL cluster."

dependencies {
    api(project(":pg-index-health-connection"))
    api(libs.r2dbc.spi)
    implementation(libs.r2dbc.pool)
    implementation(libs.reactor.core)
    compileOnly(libs.r2dbc.postgresql)

    testImplementation(project(":pg-index-health-testing"))
    testImplementation(testFixtures(project(":pg-index-health-model")))
    testImplementation(testFixtures(project(":pg-index-health-connection")))
    testImplementation("org.mockito:mockito-core")
    testImplementation(libs.equalsverifier)
    testImplementation(libs.awaitility)
    testImplementation(libs.r2dbc.postgresql)
}

pitest {
    // Tests on a PostgreSQL cluster (PostgreSqlClusterWrapper) are too slow and heavy for mutation testing
    excludedTestClasses.set(
        setOf(
            "io.github.mfvanek.pg.connection.r2dbc.HighAvailabilityPgConnectionWithR2dbcTest",
            "io.github.mfvanek.pg.connection.r2dbc.R2dbcPgConnectionOnClusterTest"
        )
    )
}
