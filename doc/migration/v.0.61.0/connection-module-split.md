## Breaking Changes — the connection module is split into a driver-agnostic API and a JDBC implementation

### What changed

The `pg-index-health-jdbc-connection` artifact has been split into two artifacts:

| Artifact                          | JPMS module                            | Contents                                                                                           |
|-----------------------------------|----------------------------------------|----------------------------------------------------------------------------------------------------|
| `pg-index-health-connection`      | `io.github.mfvanek.pg.connection`      | Driver-agnostic API: `PgConnection`, `HighAvailabilityPgConnection`, `PgHost`, factories, `SqlQuery`, `DbRow`, `DbRowExtractor`, `PgSqlException` |
| `pg-index-health-jdbc-connection` | `io.github.mfvanek.pg.connection.jdbc` | JDBC implementation on top of `javax.sql.DataSource` and Apache Commons DBCP2                     |

The driver-agnostic classes keep their packages (`io.github.mfvanek.pg.connection`, `.connection.factory`, `.connection.host`,
`.connection.exception`, `.connection.query`), so their imports do not change.
The JDBC implementation moves to its own packages `io.github.mfvanek.pg.connection.jdbc` and `io.github.mfvanek.pg.connection.jdbc.factory`.

`pg-index-health-core`, `pg-index-health` and `pg-index-health-logger` now depend only on `pg-index-health-connection`:
they no longer bring JDBC and DBCP2 into the classpath.
`pg-index-health-jdbc-connection` depends on `pg-index-health-connection` transitively (`api`).
`pg-index-health-testing` and `pg-index-health-test-starter` still bring `pg-index-health-jdbc-connection`.

| Before                                                                        | After                                                                                  |
|-------------------------------------------------------------------------------|----------------------------------------------------------------------------------------|
| `io.github.mfvanek.pg.connection.PgConnectionImpl`                            | `io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection`                                |
| `io.github.mfvanek.pg.connection.factory.PgConnectionFactoryImpl`             | `io.github.mfvanek.pg.connection.jdbc.factory.JdbcPgConnectionFactory`                 |
| `PgConnectionFactory.dataSourceFor(pgUrl, userName, password)`                | Removed: create a `DataSource` yourself                                                |
| `new PgSqlException(SQLException cause)`                                      | `new PgSqlException(message, sqlState, cause)`                                         |
| JPMS: `requires io.github.mfvanek.pg.connection` gave access to JDBC classes   | `requires io.github.mfvanek.pg.connection.jdbc` (it requires the API module transitively) |

`PgSqlException` no longer depends on `java.sql`. It keeps the SQLSTATE error code reported by the database:
use `PgSqlException.getSqlState()` instead of `((SQLException) e.getCause()).getSQLState()`.
The JDBC implementation passes `SQLException.getSQLState()`; the code may be `null` if the driver did not report it.

`JdbcPgConnection.toString()` now returns `JdbcPgConnection{host=...}` instead of `PgConnectionImpl{host=...}`.
This text also appears in the message of `NoSuchElementException` thrown by `HighAvailabilityPgConnectionFactory`
when no primary host is found.

#### Test fixtures

The test fixtures of the connection modules are published as well. They have moved:

| Fixture                 | Before                                                                                | After                                                                                         |
|-------------------------|---------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------|
| `LogsCaptor`            | `testFixtures(pg-index-health-jdbc-connection)`, package `connection.fixtures.support` | `testFixtures(pg-index-health-connection)`, the same package                                  |
| `PostgresVersionReader` | `testFixtures(pg-index-health-jdbc-connection)`, package `connection.fixtures.support` | `testFixtures(pg-index-health-jdbc-connection)`, package `connection.jdbc.fixtures.support`   |

Both packages are prefixed with `io.github.mfvanek.pg.`.

### How to migrate

If you use only the driver-agnostic API (checks, `PgConnection`, `HighAvailabilityPgConnection`, `PgHost`),
you may replace the dependency on `pg-index-health-jdbc-connection` with `pg-index-health-connection`.
Keep `pg-index-health-jdbc-connection` if you create connections with JDBC.

If you depend only on `pg-index-health`, `pg-index-health-core` or `pg-index-health-logger` and create connections with
`JdbcPgConnection` or `JdbcPgConnectionFactory`, add `pg-index-health-jdbc-connection` explicitly:
these artifacts no longer bring it transitively. Users of `pg-index-health-test-starter` and `pg-index-health-testing` need no changes.

Gradle (with the BOM):

```kotlin
dependencies {
    implementation(platform("io.github.mfvanek:pg-index-health-bom:0.61.0"))
    implementation("io.github.mfvanek:pg-index-health")
    implementation("io.github.mfvanek:pg-index-health-jdbc-connection") // only if you create JDBC connections
}
```

Code that creates connections:

```java
// before
import io.github.mfvanek.pg.connection.PgConnectionImpl;
import io.github.mfvanek.pg.connection.factory.PgConnectionFactoryImpl;

final PgConnection pgConnection = PgConnectionImpl.ofUrl(dataSource, databaseUrl);
final PgConnectionFactory factory = new PgConnectionFactoryImpl();
final DataSource ds = factory.dataSourceFor(pgUrl, userName, password);

// after
import io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection;
import io.github.mfvanek.pg.connection.jdbc.factory.JdbcPgConnectionFactory;
import org.postgresql.ds.PGSimpleDataSource;

// userName and password are used only for a databaseUrl with several hosts: to find the primary host (null is allowed only for a single host)
final PgConnection pgConnection = JdbcPgConnection.ofUrl(dataSource, databaseUrl, userName, password);
final PgConnectionFactory factory = new JdbcPgConnectionFactory();
// PgConnectionFactory no longer creates data sources: use your own connection pool or the DataSource of the driver
final PGSimpleDataSource ds = new PGSimpleDataSource();
ds.setUrl(pgUrl);
ds.setUser(userName);
ds.setPassword(password);
```

`JdbcPgConnection.ofUrl(dataSource, databaseUrl)` is replaced with `JdbcPgConnection.ofUrl(dataSource, databaseUrl, userName, password)`.
Previously a `databaseUrl` with several hosts failed with `IllegalArgumentException: pgUrl couldn't contain multiple hosts`;
now the primary host is found among them with the given credentials, and the `dataSource` must connect to it.
Pass `null` for the credentials only when the URL has a single host: for several hosts they are required, even if the URL contains them.

Code that wraps its own `SQLException`:

```java
// before
throw new PgSqlException(e);

// after
throw new PgSqlException(e.getMessage(), e.getSQLState(), e);
```

A modular application (with `module-info.java`) that uses the JDBC implementation:

```java
module my.app {
    requires io.github.mfvanek.pg.health;
    requires io.github.mfvanek.pg.connection.jdbc;
}
```

If you configure logging by class name, use `io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection`
instead of `io.github.mfvanek.pg.connection.PgConnectionImpl`.
The same applies to the logger of the factory: use `io.github.mfvanek.pg.connection.jdbc.factory.JdbcPgConnectionFactory`
instead of `io.github.mfvanek.pg.connection.factory.PgConnectionFactoryImpl`.
