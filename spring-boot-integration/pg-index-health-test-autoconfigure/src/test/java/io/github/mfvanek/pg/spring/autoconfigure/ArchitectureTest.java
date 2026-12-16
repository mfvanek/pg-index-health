/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.autoconfigure;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.host.AbstractCheckOnHost;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@SuppressWarnings({"PMD.InstantiableUtilityClass", "PMD.TestClassWithoutTestCases"})
@AnalyzeClasses(packages = "io.github.mfvanek.pg.spring.autoconfigure", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule CLASSES_SHOULD_NOT_DEPEND_ON_DATABASE_DRIVERS =
        noClasses()
            .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "javax.sql..", "io.r2dbc..", "reactor..", "io.github.mfvanek.pg.connection.jdbc..")
            .as("Shared autoconfiguration must not depend on JDBC, R2DBC or Reactor: it is used by both JDBC and R2DBC starters");

    // The module has no @Bean methods yet (check beans are registered by StandardChecksRegistrar), so empty rules are allowed
    @ArchTest
    static final ArchRule AUTOCONFIGURED_BEANS_ARE_ANNOTATED_WITH_ANY_CONDITIONAL_ANNOTATION =
        methods().that().areAnnotatedWith(Bean.class)
            .and().areDeclaredInClassesThat().areMetaAnnotatedWith(AutoConfiguration.class)
            .should().beAnnotatedWith(ConditionalOnMissingBean.class)
            .as("Auto-configuration beans should be annotated with any @Conditional annotation")
            .because("Spring Framework should not create those beans if an application already declared beans of the same type")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule CHECK_BEANS_SHOULD_USE_CONCRETE_TYPES_AS_RETURN_TYPES =
        methods().that().areAnnotatedWith(Bean.class)
            .should().notHaveRawReturnType(AbstractCheckOnHost.class)
            .andShould().notHaveRawReturnType(DatabaseCheckOnHost.class)
            .allowEmptyShould(true);
}
