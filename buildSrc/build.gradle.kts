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
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
    mavenCentral()
    mavenLocal()
}

dependencies {
    implementation("com.vanniktech.maven.publish:com.vanniktech.maven.publish.gradle.plugin:0.37.0")
    implementation("com.github.spotbugs.snom:spotbugs-gradle-plugin:6.5.15")
    implementation("org.sonarqube:org.sonarqube.gradle.plugin:7.6.0.18749")
    implementation("net.ltgt.gradle:gradle-errorprone-plugin:5.2.0")
    implementation("info.solidsoft.gradle.pitest:gradle-pitest-plugin:1.19.0")
    implementation("org.gradle:test-retry-gradle-plugin:1.6.6")
    implementation(libs.forbiddenapis)
    implementation(libs.detekt)
    val kotlinVersion = "2.4.10" // should be aligned with detekt
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinVersion")
    implementation("org.jetbrains.kotlin:kotlin-allopen:$kotlinVersion")
}
