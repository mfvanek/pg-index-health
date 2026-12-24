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

description = "pg-index-health-test-starter is a Spring Boot Starter for pg-index-health-core library"

dependencies {
    api(project(":pg-index-health-model"))
    api(project(":pg-index-health-connection"))
    api(project(":pg-index-health-jdbc-connection"))
    api(project(":spring-boot-integration:pg-index-health-test-autoconfigure"))

    implementation(libs.spring.boot.v4.starter.root)
    // JdbcConnectionDetails is used only when the application has Spring Boot JDBC support
    compileOnly(libs.spring.boot.v4.jdbc)

    annotationProcessor(libs.spring.boot.v4.autoconfigure.processor)
    annotationProcessor(libs.spring.boot.v4.configuration.processor)

    testImplementation(testFixtures(project(":pg-index-health-model")))
    testImplementation(libs.spring.boot.v4.starter.test)
    testImplementation(libs.spring.boot.v4.jdbc)
    testImplementation(libs.arch.unit)

    testRuntimeOnly(libs.jdbc.postgresql)
}

tasks {
    jar {
        manifest {
            attributes("Automatic-Module-Name" to "io.github.mfvanek.pg.spring.jdbc")
        }
    }
}
