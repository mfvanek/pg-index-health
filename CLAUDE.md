# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this project is

**pg-index-health** is an embeddable Java library and schema linter for PostgreSQL.
It detects common anti-patterns in database schemas (missing indexes, bloat, bad column types, naming issues, etc.) by querying `pg_catalog`.
It ships as a multi-module Gradle project with Spring Boot integration, a set of demo applications, and support for both Jackson 2 and Jackson 3 on Spring Boot 4.

The library targets **Java 17** (CI builds with JDK 21). Production modules are JPMS modules (`module-info.java`).

## Build and test commands

Docker must be running — tests use Testcontainers (PostgreSQL in Docker).
The PostgreSQL version is taken from the `TEST_PG_VERSION` environment variable (CI matrix: 15–19); without it the default from `PostgresVersionHolder` is used.

**Running builds and tests in the background:**
- **Never run tests or builds in the background without the user's explicit permission.** Ask first.
- **Never run more than one build at a time** — no parallel builds and no loops chaining several builds
  (e.g. over `TEST_PG_VERSION` values). Builds with Testcontainers are too resource-heavy.

```bash
# Full build (unit tests + coverage verification + mutation tests + all quality checks)
./gradlew build

# Run tests (also runs Checkstyle, PMD and SpotBugs, then JaCoCo coverage verification)
./gradlew test

# Run tests in one module
./gradlew :pg-index-health-model:test

# Run a specific test class or method
./gradlew test --tests "*IndexesCheckOnHostTest"
./gradlew test --tests "*IndexesCheckOnHostTest.someMethod"

# Mutation tests (only in modules that apply the pitest convention plugin, see below)
./gradlew pitest

# Verify Javadoc compiles
./gradlew javadoc

# Run individual quality checks without a full build
./gradlew checkstyleMain
./gradlew pmdMain
./gradlew spotbugsMain

# Update the SQL submodule after upstream SQL changes
git submodule foreach --recursive git pull origin master
```

## Module structure

| Module | Role |
|---|---|
| `pg-index-health-model` | Domain classes (indexes, tables, columns, constraints, predicates, etc.). Null-annotated with JSpecify. |
| `pg-index-health-core` | Host-level checks — each extends `AbstractCheckOnHost`. Queries `pg_catalog` through `PgConnection` (no JDBC). Its `src/testFixtures` holds the shared check test fixtures (`DatabasePopulator`, `*Statement` classes, test base classes). |
| `pg-index-health` | Cluster-level checks — each extends `AbstractCheckOnCluster`. Aggregates host checks. |
| `pg-index-health-connection` | Driver-agnostic connection API (`PgConnection`, `HighAvailabilityPgConnection`, `PgHost`, `SqlQuery`, `DbRow`, `DbRowExtractor`, `PgSqlException`). No `java.sql`. |
| `pg-index-health-jdbc-connection` | JDBC implementation in `connection.jdbc*` packages (`JdbcPgConnection`, `JdbcPgConnectionFactory` wrapping Apache DBCP2, `JdbcDbRow`). Used by `pg-index-health-testing` and the starter. |
| `pg-index-health-r2dbc-connection` | R2DBC implementation in `connection.r2dbc*` packages (`R2dbcPgConnection` blocking on Reactor, `R2dbcPgConnectionFactory` wrapping r2dbc-pool, `R2dbcDbRow`). The `r2dbc-postgresql` driver is supplied by the user. |
| `pg-index-health-generator` | Generates corrective SQL migrations from check results. Extend when a new check type has a natural corrective SQL migration (e.g., `CREATE INDEX`, `ALTER TABLE`). |
| `pg-index-health-testing` | Testcontainers wrappers for a single PostgreSQL container and an HA cluster (`PostgreSqlContainerWrapper`, `PostgreSqlClusterWrapper`). |
| `pg-index-health-logger` | Collects all check results and logs them as `check_name:count` lines (`StandardHealthLogger`). |
| `pg-index-health-bom` | Bill of Materials for downstream dependency management. |
| `jackson-integration/pg-index-health-model-jackson2-module` | Jackson 2 serializers/deserializers (Spring Boot 4 via `spring-boot-jackson2`, deprecated upstream). |
| `jackson-integration/pg-index-health-model-jackson3-module` | Jackson 3 serializers/deserializers (Spring Boot 4 default). |
| `spring-boot-integration/pg-index-health-test-autoconfigure` | Driver-agnostic auto-configuration shared by the starters (`DatabaseStructureChecksAutoConfiguration` with `StandardChecksRegistrar`, package `io.github.mfvanek.pg.spring.autoconfigure`). No JDBC. |
| `spring-boot-integration/pg-index-health-test-starter` | JDBC Spring Boot starter (`DatabaseStructureHealthAutoConfiguration` creates `PgConnection` from a `DataSource`); depends on `pg-index-health-test-autoconfigure`. |
| `spring-boot-integration/pg-index-health-r2dbc-test-starter` | R2DBC Spring Boot starter, package `io.github.mfvanek.pg.spring.r2dbc` (`DatabaseStructureHealthR2dbcAutoConfiguration` creates `PgConnection` from a `ConnectionFactory`); depends on `pg-index-health-test-autoconfigure`. No JDBC; `spring-boot-r2dbc` is `compileOnly`. |
| `spring-boot-integration/*-demo-app` | Demo applications (Java and Kotlin) that use the starters (`postgres-r2dbc-*` use the R2DBC starter without JDBC); not published, excluded from coverage aggregation. |

SQL queries live in a **git submodule** — the `pg-index-health-sql` repository mounted at `pg-index-health-core/src/main/resources`
(queries are in its `sql/` folder, one `<check_name>.sql` per check). Clone with `--recursive`.

## Architecture

All database schema checks (also referred to as diagnostics) are divided into two groups:
- Runtime checks (require statistics or a live database).
- Static checks (do not require statistics).

Runtime checks are meaningful only when executed on a live database instance in production.
These checks require accumulated statistics and aggregate this data from all hosts in the cluster.

Static checks do not require accumulated statistics and can be executed on the primary host immediately after applying migrations.
Any static check can also be executed at runtime.

To obtain statistics for runtime checks we need to execute sql-queries on all hosts in the cluster.
For these purposes we have `HighAvailabilityPgConnection`.

All checks have two classes with -CheckOnHost and -CheckOnCluster endings.

The kind of check is defined by its `Diagnostic` enum entry: the no-arg constructor creates a **static** check (`StandardCheckInfo.ofStatic`);
runtime checks pass a factory — `StandardCheckInfo::ofRuntime` or `::ofCluster` (executed on every host).
The SQL file is located by the lowercased enum name; it keeps its named parameters (`:schema_name_param`, etc.),
which `PgConnection.executeQuery` binds from `QueryParameters.of(PgContext)`.

## Implementing a new check (required steps)

1. **Add SQL** — write the query in the `pg-index-health-sql` repo; merge it, then update the submodule here.
2. **Extend the domain model** (if needed) in `pg-index-health-model`. New domain classes follow `.claude/rules/pg-index-health-model.md`:
   `final`, private constructor + static factory methods (`of(...)`), JSpecify null annotations, `Comparable`.
   Add a Jackson serializer/deserializer in **both** `jackson2` and `jackson3` modules and register them in each module's `PgIndexHealthModelModule`.
3. **Test fixtures** — prefer extending an existing `*Statement` class in
   `pg-index-health-core/src/testFixtures/java/io/github/mfvanek/pg/core/fixtures/support/statements/` (and the `DatabasePopulator` method that registers it)
   over adding new ones; reuse objects that existing statements already create. Add a new statement only when nothing existing can be extended.
4. **Host-level check** — create a class named `*CheckOnHost` extending `AbstractCheckOnHost<T>` in `pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/checks/host/`.
   Its only constructor takes a `PgConnection` and calls `super(T.class, pgConnection, Diagnostic.X, SomeExtractor.of())`
   with one of the standard extractors in `pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/checks/extractors/`.
5. **Cluster-level check** — create a class named `*CheckOnCluster` extending `AbstractCheckOnCluster<T>` in `pg-index-health/src/main/java/io/github/mfvanek/pg/health/checks/cluster/`.
   Its constructor takes a `HighAvailabilityPgConnection` and calls `super(haPgConnection, XCheckOnHost::new)`.
6. **Register** — add a new entry to the `Diagnostic` enum in `pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/checks/common/Diagnostic.java`
   (with the right `StandardCheckInfo` factory, see Architecture), then add the check class to `CHECK_TYPES` in
   `DatabaseStructureChecksAutoConfiguration.StandardChecksRegistrar` in `pg-index-health-test-autoconfigure` (one line, same order as in `StandardChecksOnHost`). Also register the new check in `StandardChecksOnHost`
   (`pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/checks/host/StandardChecksOnHost.java`) and `StandardChecksOnCluster`
   (`pg-index-health/src/main/java/io/github/mfvanek/pg/health/checks/cluster/StandardChecksOnCluster.java`),
   and add the expected `check_name:count` line to `StandardHealthLoggerTest` in `pg-index-health-logger`.
7. **Per-check doc** — create `doc/eng/<check_name>.md` **and** `doc/rus/<check_name>.md` with a reproduction SQL script and recommended fix
   (see `.claude/rules/documentation.md`). Use `doc/eng/foreign_keys_with_null_values.md` / `doc/rus/foreign_keys_with_null_values.md` as templates.
8. **Document** — add Javadoc (with `@since`, see `.claude/rules/javadoc.md`) to new classes, add a row to the table in `doc/available_checks.md`
   (columns: №, Description, Type, Supports partitioning, SQL query link).
9. **Breaking API changes** — describe them in `doc/migration/v.<current version>/`. Migration docs of already released versions are frozen.

## Code quality requirements

The build enforces:
- **100% coverage** (JaCoCo) — zero missed classes, methods and lines, 100% instruction and branch coverage — no exceptions; add tests rather than exclusions.
- **100% mutation score** (PiTest) in the modules that apply the `pg-index-health.pitest` plugin: `pg-index-health-model`, `pg-index-health-generator`,
  `pg-index-health-connection`, `pg-index-health-jdbc-connection`, `pg-index-health-r2dbc-connection`, both Jackson modules, `pg-index-health-test-autoconfigure`, `pg-index-health-test-starter` and `pg-index-health-r2dbc-test-starter`. Every conditional there must be meaningfully tested.
- **Checkstyle** (`config/checkstyle/checkstyle.xml`) — 199-char line limit; every Java file must start with the project copyright header
  (copy it from any existing file, e.g. `settings.gradle.kts` uses the same text).
- **PMD** (`config/pmd/pmd.xml`) and **SpotBugs** (`config/spotbugs/exclude.xml`), zero warnings allowed.
- **Forbidden APIs** (`config/forbidden-apis/forbidden-apis.txt`).
- **ErrorProne + NullAway** at compile time (see Null safety).
- **ArchUnit** — each core module has an `ArchitectureTest`; the rules are described in `.claude/rules/`.

Never remove an argument validation (e.g. `Objects.requireNonNull`) from production code to silence a linter warning in a test.
Suppress the pattern for tests instead (e.g. the `<Class name="~.*Test"/>` match in `config/spotbugs/exclude.xml`).

## Test conventions

- Use `containsExactly()` (AssertJ) to assert ordered results.
- Use `usingRecursiveFieldByFieldElementComparator()` for domain object comparison.
- Ignore size fields (`tableSizeInBytes`, `indexSizeInBytes`, `totalSize`) in comparisons, but assert they are `> 1L` separately.
  When every expected size is `0` (e.g. partitioned tables), compare the full objects instead — the factories default sizes to `0`.
- Test both ordinary tables/indexes and **partitioned** tables where applicable.
- Test with **quoted identifiers** (e.g., `"MyTable"`).
- Check test fixtures (`DatabasePopulator`, `*Statement` classes, `DatabaseAwareTestBase`, `StatisticsAwareTestBase`) live in
  `pg-index-health-core/src/testFixtures/`; Testcontainers wrappers live in `pg-index-health-testing`.
- `DatabasePopulator` methods (and the statements they register) for ordinary tables and for partitioned tables MUST be separate:
  never mix ordinary and partitioned tables in one method or statement. Every method/statement that creates or changes partitioned tables
  or their partitions must have `Partitioned` or `Partition` in its name (e.g. `withDuplicatedAndIntersectedForeignKeysInPartitionedTable`);
  methods without it must touch only ordinary tables.
  Regular-table scenarios belong in regular-table tests (e.g. `onDatabaseWithThem`), partitioned ones in `shouldWorkWithPartitionedTables`.
- When a `DatabasePopulator` method depends on objects created by another method, it MUST call that method inside
  (e.g. `withSerialAndForeignKeysInPartitionedTable()` does `return withDictTable().register(116, ...)`) instead of relying on callers to invoke both.
  Statements are executed sorted by their `register` order number, so the dependent statement must also use a higher number than the one it depends on.
- Name host-level test classes `*CheckOnHostTest` and cluster-level test classes `*CheckOnClusterTest`.
- Every check test class has a test named `shouldWorkWithPartitionedTables`; when merging partitioned scenarios, the merged test keeps this name.
- A test whose fixture yields reported results is named `onDatabaseWithThem`; a test asserting an empty result is named `onDatabaseWithoutThem`.
- Keep `*CheckOnHostTest` and `*CheckOnClusterTest` for the same check as close as possible: every test in the host class must exist in the cluster class
  with the same name, in the same order, and with the same fixtures and assertions. The cluster class may contain additional tests (e.g. cluster-only behavior),
  but never fewer. When adding or changing a test in one class, mirror it in the other.
- Each test method must contain exactly one `executeTestOnDatabase` call and no loops. To cover several scenarios in one test,
  build a single fixture that contains all of them (e.g. extra tables/indexes) and assert the combined result.
- Write as little test code as possible: prefer extending an existing test and fixture over adding new ones,
  and make a fixture cover all relevant objects so assertions don't carry unrelated leftover results.
- `foreign_keys_without_index`: a partial index covers a foreign key only if its predicate consists solely of `fk_column IS NOT NULL`
  conditions joined by `AND` (on any subset of the FK columns); any other predicate does not cover it. Invalid indexes never cover it.
- PostgreSQL extensions can be installed into a specific schema: `create extension if not exists lo schema {schemaName};`. When installed that way, all usages of the extension's types must be schema-qualified (e.g., `{schemaName}.lo`). In tests, use `ctx.enrichWithSchema("lo")` to produce the qualified name from a `PgContext`.

## Common pitfalls

- **Both Jackson modules** — adding a serializer/deserializer to `jackson2` but forgetting `jackson3` (or vice versa), or forgetting to register it
  in `PgIndexHealthModelModule`, compiles fine but breaks users of that Jackson version (both target Spring Boot 4).
- **`@ConditionalOnMissingBean` required** — every `@Bean` method in the Spring Boot auto-configuration must carry this annotation; omitting it silently overrides user-provided beans.
  Check beans are the deliberate exception: they are registered by `StandardChecksRegistrar` (a `BeanRegistrar`) from `CHECK_TYPES` without this condition.
- **Partitioned table tests** — if a check is relevant to partitioned tables, test it explicitly; JaCoCo enforces 100% branch coverage so a missing path fails the build.
- **Diagnostic enum + starter** — forgetting either the `Diagnostic` entry or the `CHECK_TYPES` line in `pg-index-health-test-autoconfigure` leaves the check invisible to the auto-configured integration
  (`DatabaseStructureChecksAutoConfigurationTest.beansCompleteness` compares the bean count with `Diagnostic.values()`).
- **New packages** — a new package in a production module must be exported in that module's `module-info.java` (and get a `package-info.java` with `@NullMarked`).

## Null safety

All production classes must be `@NullMarked` (usually via package-level `package-info.java`) and use JSpecify annotations
(`org.jspecify.annotations.Nullable` / `org.jspecify.annotations.NonNull`). NullAway runs in `OnlyNullMarked` mode, so code outside
a `@NullMarked` scope is silently not checked. NullAway is disabled for test and test-fixture sources.

## Key configuration files

| Path | Purpose |
|---|---|
| `gradle/libs.versions.toml` | All dependency versions |
| `build.gradle.kts` | Project version (`version` in `allprojects`) and Gradle wrapper version |
| `buildSrc/src/main/kotlin/` | Convention plugins applied to each module (`pg-index-health.java-library`, `.pitest`, `.mandatory-javadoc`, etc.) |
| `config/checkstyle/checkstyle.xml` | Checkstyle rules |
| `config/pmd/pmd.xml` | PMD rules |
| `config/spotbugs/exclude.xml` | SpotBugs exclusions |
| `config/forbidden-apis/forbidden-apis.txt` | Forbidden API calls |
| `config/detekt/` | Detekt rules for the Kotlin demo apps |
| `doc/available_checks.md` | Catalog of all checks with descriptions |
| `doc/custom_checks.md` | Guide for writing custom user-defined checks |
| `doc/standard_test.md` | The standard test users add to their projects |
| `doc/migration/` | Migration guides per release |

## Git workflow

**Never create a git commit unless the user explicitly asks.** Make all file edits freely, but wait for an explicit instruction (e.g. "commit", "commit the changes") before running any `git commit` command.
