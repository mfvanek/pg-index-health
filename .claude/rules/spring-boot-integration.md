# spring-boot-integration

Applies to production code of `-test-autoconfigure`, `-test-starter` and `-r2dbc-test-starter`. Checked by each module's `ArchitectureTest`.

## STARTERS_SHARE_DRIVER_AGNOSTIC_AUTOCONFIGURATION

- `-test-autoconfigure` holds `DatabaseStructureChecksAutoConfiguration` (check beans, own `AutoConfiguration.imports`) and has no JDBC, R2DBC or Reactor.
  It refers to the starters' auto-configurations only by name (`afterName`); every starter creating `PgConnection` is listed there and has a test for it.
- A starter creates the `PgConnection` bean and depends on `-test-autoconfigure` with `api`.
- The R2DBC starter has no JDBC (`java.sql..`, `javax.sql..`, `connection.jdbc..`).
- `spring-boot-jdbc` and `spring-boot-r2dbc` are `compileOnly` in their starters, classes using them (`ConnectionDetailsUrlResolver` in each starter)
  are called only when Spring Boot itself created the `dataSource`/`connectionFactory` bean (`isCreatedBySpringBoot(...)` checks the package
  of its factory method): then they are on the classpath, and the connection details describe this bean and not the application's own one.

## AUTOCONFIGURED_BEANS_ARE_ANNOTATED_WITH_ANY_CONDITIONAL_ANNOTATION

Every `@Bean` method of an `@AutoConfiguration` class has `@ConditionalOnMissingBean`, so user beans are not overridden.

## CHECK_BEANS_ARE_REGISTERED_BY_BEAN_REGISTRAR

Check beans come from `StandardChecksRegistrar` (one bean per class in `CHECK_TYPES`, named `uncapitalize(<simple name>)`, concrete type),
intentionally without `@ConditionalOnMissingBean` — not a violation (see `doc/migration/v.0.61.0/starter-check-beans-registrar.md`).
A new check is one line in `CHECK_TYPES`, in the order of `StandardChecksOnHost`.

## CHECK_BEANS_SHOULD_USE_CONCRETE_TYPES_AS_RETURN_TYPES

`@Bean` methods never return `AbstractCheckOnHost` or `DatabaseCheckOnHost`, only the concrete type.
