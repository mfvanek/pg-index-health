# Rules for driver isolation

Applies to: `pg-index-health-model`, `pg-index-health-connection`, `pg-index-health-core`, `pg-index-health`,
`pg-index-health-logger`, `pg-index-health-generator`, `spring-boot-integration/pg-index-health-test-autoconfigure`
(production code in `src/main/java/`; the autoconfigure module also must not depend on `io.github.mfvanek.pg.connection.jdbc..`)

## No driver API outside driver modules (CLASSES_SHOULD_NOT_DEPEND_ON_DATABASE_DRIVERS)

Classes of these modules must not depend on `java.sql..`, `javax.sql..`, `io.r2dbc..` or `reactor..`.
The database driver is hidden behind `PgConnection`: queries are executed with `PgConnection.executeQuery(SqlQuery, Map, DbRowExtractor)`,
rows are read through `DbRow`, driver errors are wrapped into `PgSqlException` (with the SQLSTATE code).

- Their `module-info.java` must not contain `requires java.sql`.
- JDBC code belongs to `pg-index-health-jdbc-connection` (packages `io.github.mfvanek.pg.connection.jdbc*`).
- R2DBC code belongs to `pg-index-health-r2dbc-connection` (packages `io.github.mfvanek.pg.connection.r2dbc*`).
- URL parsing is driver-agnostic string handling and stays in `pg-index-health-connection` (`PgUrlParser` with `JdbcPgUrlParser` and `R2dbcPgUrlParser`).
- Test code and test fixtures (`..fixtures..` packages) may use JDBC: the test infrastructure stays on JDBC.

The rule is checked by `ArchitectureTest` in each of these modules (imported with `ImportOption.DoNotIncludeTests`).
The import option is set on the whole `ArchitectureTest` class, so the other ArchUnit rules of these modules
also check production classes only; a rule that must cover test classes needs a separate test class.

Tests of `pg-index-health-connection` must not depend on `pg-index-health-testing` or `pg-index-health-jdbc-connection`
(that would create a dependency loop): they use mocks of `PgConnection`. Scenarios that need a real database
live in `pg-index-health-jdbc-connection` (e.g. `HighAvailabilityPgConnectionWithJdbcTest`).

Driver modules must not depend on `pg-index-health-core` or its test fixtures, even in tests: dependencies between modules go one way,
from checks to connections. Tests of a driver module use their own base class with a container (e.g. `R2dbcAwareTestBase`).
Tests that need both checks and a driver live in `pg-index-health-core`: the JDBC/R2DBC equivalence test
`JdbcAndR2dbcEquivalenceTest` (all `StandardChecksOnHost` checks through both drivers) uses `testImplementation(r2dbc-connection)` there.
