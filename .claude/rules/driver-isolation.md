# Driver isolation

Applies to production code of `-model`, `-connection`, `-core`, `pg-index-health`, `-logger`, `-generator` and `-test-autoconfigure`.

## CLASSES_SHOULD_NOT_DEPEND_ON_DATABASE_DRIVERS

- No `java.sql..`, `javax.sql..`, `io.r2dbc..`, `reactor..` (and no `requires java.sql`); `-test-autoconfigure` also not `io.github.mfvanek.pg.connection.jdbc..`.
  Use `PgConnection.executeQuery(SqlQuery, Map, DbRowExtractor)`, `DbRow` and `PgSqlException` (with SQLSTATE).
- JDBC code lives in `-jdbc-connection` (`connection.jdbc*`), R2DBC code in `-r2dbc-connection` (`connection.r2dbc*`);
  URL parsing (`PgUrlParser`, `JdbcPgUrlParser`, `R2dbcPgUrlParser`) stays in `-connection`.
- Tests and test fixtures may use JDBC. `ArchitectureTest` imports production classes only (`DoNotIncludeTests` on the whole class),
  so a rule for test classes needs a separate test class.
- Dependencies go one way, from checks to connections: `-connection` tests use mocks of `PgConnection` (real-database scenarios live in
  `-jdbc-connection`); driver modules never depend on `-core` or its fixtures, even in tests (they have own base classes, e.g. `R2dbcAwareTestBase`);
  tests needing checks and a driver live in `-core` (e.g. `JdbcAndR2dbcEquivalenceTest`).
