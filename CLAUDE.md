# CLAUDE.md

**pg-index-health** is an embeddable Java library and schema linter for PostgreSQL: checks query `pg_catalog` for schema anti-patterns.
Multi-module Gradle project, Java 17 (CI on JDK 21), production modules are JPMS modules. Project rules per module are in `.claude/rules/`.

## Build

Tests need Docker (Testcontainers); PostgreSQL version from `TEST_PG_VERSION` (CI: 15–19), default in `PostgresVersionHolder`.
**Never run builds in the background without the user's permission, and never more than one build at a time** (no parallel builds, no loops over builds).

```bash
./gradlew build                                       # everything: tests, coverage, pitest, linters
./gradlew :pg-index-health-model:test                 # one module; test also runs Checkstyle, PMD, SpotBugs and JaCoCo verification
./gradlew test --tests "*IndexesCheckOnHostTest"      # one class (or *Test.method)
./gradlew pitest                                      # modules that apply the pg-index-health.pitest plugin
git submodule foreach --recursive git pull origin master  # update SQL queries
```

Nested modules need the full path, e.g. `:spring-boot-integration:pg-index-health-test-starter:test`.
Versions: dependencies in `gradle/libs.versions.toml`, project version in root `build.gradle.kts`; convention plugins in `buildSrc/`.

## Modules

- `pg-index-health-model` — domain classes; `pg-index-health-core` — host checks (`AbstractCheckOnHost`) and shared test fixtures in `src/testFixtures`;
  `pg-index-health` — cluster checks (`AbstractCheckOnCluster`).
- `pg-index-health-connection` — driver-agnostic API (`PgConnection`, `DbRow`, ...); `-jdbc-connection` and `-r2dbc-connection` — drivers.
- `-generator` (corrective SQL migrations from check results), `-testing` (Testcontainers wrappers), `-logger`, `-bom`.
- `jackson-integration/*` — Jackson 2 and Jackson 3 modules; `spring-boot-integration/*` — shared `-test-autoconfigure`, JDBC and R2DBC starters, demo apps.
- SQL queries: git submodule `pg-index-health-sql` at `pg-index-health-core/src/main/resources`, file `sql/<check_name>.sql`.

## Checks

Static checks need only the schema and run right after migrations; runtime checks need accumulated statistics or a live database and run on every host
(`HighAvailabilityPgConnection`). Any static check can also run at runtime. Each check has a `*CheckOnHost` and a `*CheckOnCluster` class.
The kind is set by the `Diagnostic` enum entry: no-arg constructor = static; `StandardCheckInfo::ofRuntime` / `::ofCluster` = runtime.
The SQL file is found by the lowercased enum name; its named parameters are bound from `QueryParameters.of(PgContext)`.

New check:
1. SQL — merge into `pg-index-health-sql`, then update the submodule.
2. Model (if needed) — see the model rule; add a serializer/deserializer to **both** Jackson modules and register it in each `PgIndexHealthModelModule`.
3. Fixtures — extend an existing `*Statement` and its `DatabasePopulator` method; add a new one only if nothing can be extended.
4. `XCheckOnHost` in `core/checks/host`: one constructor `(PgConnection)` calling `super(T.class, pgConnection, Diagnostic.X, SomeExtractor.of())` with a standard extractor.
5. `XCheckOnCluster` in `health/checks/cluster`: constructor `(HighAvailabilityPgConnection)` calling `super(haPgConnection, XCheckOnHost::new)`.
   Extend `pg-index-health-generator` if the check has a natural corrective migration (`CREATE INDEX`, `ALTER TABLE`).
6. Register in `Diagnostic`, `StandardChecksOnHost`, `StandardChecksOnCluster`, `CHECK_TYPES` of `StandardChecksRegistrar` (same order as `StandardChecksOnHost`;
   `beansCompleteness` test fails otherwise) and add the `check_name:count` line to `StandardHealthLoggerTest`.
7. Docs — `doc/eng/<check_name>.md` and `doc/rus/<check_name>.md` (see the documentation rule), a row in `doc/available_checks.md`, Javadoc with `@since`.
8. Breaking API changes go to `doc/migration/v.<current version>/`; docs of released versions are frozen.

## Quality gates

- 100% JaCoCo coverage (lines, branches, instructions) — add tests, never exclusions; 100% PiTest score in modules with the pitest plugin.
- Checkstyle (199-char lines, copyright header from any existing file), PMD, SpotBugs, Forbidden APIs, ErrorProne + NullAway, ArchUnit — zero warnings.
- **`//NOSONAR` is prohibited**, as are Sonar rule keys in `@SuppressWarnings` (`"java:S..."`): fix the cause; a false positive is marked in SonarCloud, not in the code.
- Never remove argument validation to silence a linter in tests; exclude the pattern for `*Test` instead (e.g. in `config/spotbugs/exclude.xml`).
- Production code is `@NullMarked` (via `package-info.java`) with JSpecify annotations; NullAway skips unmarked code and tests.
  A new production package must be exported in `module-info.java` and get a `package-info.java`.
- `@Nullable` on a method or field goes on its own line above the declaration, never between the modifiers and the type
  (only generic methods keep `<T> @Nullable T`); on a parameter it goes before `final`: `@Nullable final String url`.
- Private and package-private methods return `null` (with `@Nullable`), or `boolean` when only yes/no is needed, never `Optional`:
  it only adds code and objects. Existing public methods that return `Optional` stay as they are.

## Tests

- Ordered results: `containsExactly()`; domain objects: `usingRecursiveFieldByFieldElementComparator()`.
- Ignore size fields (`tableSizeInBytes`, `indexSizeInBytes`, `totalSize`) but assert them `> 1L` separately; when all expected sizes are 0, compare full objects.
- Cover partitioned tables and quoted identifiers (`"MyTable"`) where applicable.
- `DatabasePopulator` methods and statements never mix ordinary and partitioned tables; those touching partitioned tables have `Partitioned`/`Partition` in the name.
  A method depending on another one calls it inside (`return withDictTable().register(116, ...)`) and uses a higher `register` number.
- Test names: `onDatabaseWithThem` (results, ordinary tables), `onDatabaseWithoutThem` (empty), `shouldWorkWithPartitionedTables`
  (partitioned scenarios; in every check test class, also after merging).
- `*CheckOnClusterTest` mirrors `*CheckOnHostTest`: same tests, order, fixtures and assertions (it may have extra tests, never fewer).
- One `executeTestOnDatabase` per test, no loops; combine scenarios in one fixture that leaves no unrelated results.
  Write as little test code as possible, extend existing tests and fixtures.
- `foreign_keys_without_index`: a partial index covers an FK only if its predicate is only `fk_column IS NOT NULL` conditions joined by `AND`; invalid indexes never cover it.
- An extension installed into a schema (`create extension lo schema {schemaName}`) needs schema-qualified types; in tests use `ctx.enrichWithSchema("lo")`.

## Git

**Never commit unless the user explicitly asks.**
