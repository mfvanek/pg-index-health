# Rules for spring-boot-integration

Applies to: `spring-boot-integration/pg-index-health-test-starter/src/main/java/io/github/mfvanek/pg/spring/`,
`spring-boot-integration/pg-index-health-r2dbc-test-starter/src/main/java/io/github/mfvanek/pg/spring/r2dbc/`
and `spring-boot-integration/pg-index-health-test-autoconfigure/src/main/java/io/github/mfvanek/pg/spring/autoconfigure/`

## Module split (STARTERS_SHARE_DRIVER_AGNOSTIC_AUTOCONFIGURATION)

- `pg-index-health-test-autoconfigure` holds the driver-agnostic `DatabaseStructureChecksAutoConfiguration` (check beans) and lists it
  in its own `AutoConfiguration.imports`. It must not depend on JDBC, R2DBC or Reactor (checked by its `ArchitectureTest`).
  It refers to the starters' auto-configurations only by name (`afterName`), never by class; every starter that creates `PgConnection`
  must be listed there (the alphabetical pre-sort of auto-configurations does not guarantee the order), and each starter has a test that checks it.
- The rules below are checked by the `ArchitectureTest` of each module (`allowEmptyShould(true)` where the module has no `@Bean` methods).
- A starter (`pg-index-health-test-starter` for JDBC, `pg-index-health-r2dbc-test-starter` for R2DBC) creates the `PgConnection` bean
  and depends on `pg-index-health-test-autoconfigure` with `api`.
- The R2DBC starter must not depend on JDBC (`java.sql..`, `javax.sql..`, `io.github.mfvanek.pg.connection.jdbc..`; checked by its `ArchitectureTest`).
  Spring Boot R2DBC support (`spring-boot-r2dbc`) is `compileOnly`: classes that use it (`ConnectionDetailsUrlResolver`) are called
  only after `ClassUtils.isPresent(...)` with the class loader of the application context.

## Auto-configuration beans require a @Conditional annotation (AUTOCONFIGURED_BEANS_ARE_ANNOTATED_WITH_ANY_CONDITIONAL_ANNOTATION)

Every `@Bean` method declared inside a class annotated with `@AutoConfiguration` (or meta-annotated with it) must also carry `@ConditionalOnMissingBean`.

Reason: Spring must not create these beans if the application has already declared a bean of the same type. A missing `@Conditional` would silently override user-provided beans.

## Check beans are registered from a list (CHECK_BEANS_ARE_REGISTERED_BY_BEAN_REGISTRAR)

Beans of the standard checks are not `@Bean` methods: `DatabaseStructureChecksAutoConfiguration.StandardChecksRegistrar` (a `BeanRegistrar`)
registers one bean per class in `CHECK_TYPES`, named `uncapitalize(<simple class name>)` and typed as the concrete check class.
They intentionally have no `@ConditionalOnMissingBean` (see `doc/migration/v.0.61.0/starter-check-beans-registrar.md`); do not report that as a violation.
A new check is added as one line in `CHECK_TYPES`, in the same order as in `StandardChecksOnHost`.
The rules above still apply to the remaining `@Bean` methods.

## Check beans must use concrete return types (CHECK_BEANS_SHOULD_USE_CONCRETE_TYPES_AS_RETURN_TYPES)

`@Bean` methods must not declare `AbstractCheckOnHost` or `DatabaseCheckOnHost` as their return type. Always return the concrete implementation type.

Reason: returning the abstract type prevents Spring from resolving the specific check implementation and breaks auto-wiring in downstream tests.
