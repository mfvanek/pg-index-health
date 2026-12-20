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

description = "pg-index-health-r2dbc-test-starter is a Spring Boot Starter for pg-index-health-core library with R2DBC"

dependencies {
    api(project(":pg-index-health-model"))
    api(project(":pg-index-health-connection"))
    api(project(":pg-index-health-r2dbc-connection"))
    api(project(":spring-boot-integration:pg-index-health-test-autoconfigure"))

    implementation(libs.spring.boot.v4.starter.root)
    // R2dbcConnectionDetails is used only when the application has Spring Boot R2DBC support
    compileOnly(libs.spring.boot.v4.r2dbc)

    annotationProcessor(libs.spring.boot.v4.autoconfigure.processor)
    annotationProcessor(libs.spring.boot.v4.configuration.processor)

    testImplementation(testFixtures(project(":pg-index-health-model")))
    testImplementation(libs.spring.boot.v4.starter.test)
    testImplementation(libs.spring.boot.v4.r2dbc)
    testImplementation(libs.arch.unit)

    testRuntimeOnly(libs.r2dbc.postgresql)
}

tasks {
    jar {
        manifest {
            attributes("Automatic-Module-Name" to "io.github.mfvanek.pg.spring.r2dbc")
        }
    }
}
