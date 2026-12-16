/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.health.logger;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@SuppressWarnings({"PMD.InstantiableUtilityClass", "PMD.TestClassWithoutTestCases"})
@AnalyzeClasses(packages = "io.github.mfvanek.pg.health.logger", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule CLASSES_SHOULD_NOT_DEPEND_ON_DATABASE_DRIVERS =
        noClasses().that().resideOutsideOfPackage("..fixtures..")
            .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "javax.sql..", "io.r2dbc..", "reactor..")
            .as("Classes must not depend on JDBC, R2DBC or Reactor: the database driver is hidden behind PgConnection");
}
