/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core;

import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.core.checks.host.AbstractCheckOnHost;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@SuppressWarnings({"PMD.InstantiableUtilityClass", "PMD.TestClassWithoutTestCases"})
@AnalyzeClasses(packages = "io.github.mfvanek.pg.core", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule ALL_EXTRACTORS_SHOULD_BE_FINAL =
        classes().that().areNotInterfaces().and().implement(DbRowExtractor.class)
            .should().haveOnlyFinalFields()
            .andShould().haveOnlyPrivateConstructors()
            .andShould().haveModifier(JavaModifier.FINAL)
            .as("DbRowExtractor implementations must be final, immutable, and use static factory methods instead of public constructors");

    @ArchTest
    static final ArchRule CHECK_ON_HOST_CLASSES_SHOULD_RESIDE_IN_CORRECT_PACKAGE =
        classes().that().areNotInterfaces()
            .and().doNotHaveModifier(JavaModifier.ABSTRACT)
            .and().areAssignableTo(AbstractCheckOnHost.class)
            .should().resideInAPackage("..checks.host")
            .as("All concrete host-level check classes should reside in the checks.host package");

    @ArchTest
    static final ArchRule CLASSES_SHOULD_NOT_DEPEND_ON_DATABASE_DRIVERS =
        noClasses().that().resideOutsideOfPackage("..fixtures..")
            .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "javax.sql..", "io.r2dbc..", "reactor..")
            .as("Classes must not depend on JDBC, R2DBC or Reactor: the database driver is hidden behind PgConnection");
}
