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
    id("pg-index-health.java-application")
    alias(libs.plugins.spring.boot.v4.gradle.plugin)
    alias(libs.plugins.spring.dependency.management)
}

ext["commons-lang3.version"] = libs.versions.commons.lang3.get()
ext["junit-jupiter.version"] = libs.versions.junit.get()

dependencies {
    implementation(platform(libs.testcontainers.bom))
    implementation("org.testcontainers:testcontainers-postgresql")
    implementation(libs.spring.boot.v4.starter.jdbc.main)
    implementation(libs.spring.boot.v4.starter.jackson2)
    implementation(project(":jackson-integration:pg-index-health-model-jackson2-module"))

    runtimeOnly(libs.jdbc.postgresql)

    testImplementation(libs.spring.boot.v4.starter.jdbc.test)
    testImplementation(libs.spring.boot.v4.testcontainers)
    testImplementation(project(":spring-boot-integration:pg-index-health-test-starter"))
}
