## Breaking Changes — closing connections

### What changed

`PgConnection` extends `AutoCloseable`, and a connection closes the pool it owns.
Previously the pools created by the factories were never closed: each closed `HighAvailabilityPgConnection` left open sessions on the server.

| How the connection is created                                             | What `close()` does                             |
|---------------------------------------------------------------------------|-------------------------------------------------|
| `JdbcPgConnectionFactory.forUrl(...)`, `R2dbcPgConnectionFactory.forUrl(...)` | closes the pool created by the factory          |
| `JdbcPgConnection.ofOwned(...)`, `R2dbcPgConnection.ofOwned(...)`         | closes the given pool                           |
| `of(...)`, `ofUrl(...)` of both classes, the Spring Boot starters         | nothing: the pool belongs to you                |
| `HighAvailabilityPgConnectionFactory`, `HighAvailabilityPgConnectionImpl.of(...)` | closes the connections to all hosts of the cluster |

If one of the connections cannot be closed, `HighAvailabilityPgConnection.close()` logs a warning and closes the others.

The background thread that looks for the current primary is a daemon thread named `pg-index-health-primary-updater`:
a `HighAvailabilityPgConnection` that is not closed no longer prevents the JVM from exiting.

`JdbcPgConnectionFactory` (formerly `PgConnectionFactoryImpl`) is `final`.

### How to migrate

**Connections created by a factory.** Close them:

```java
try (PgConnection pgConnection = new JdbcPgConnectionFactory().forUrl(pgUrl, userName, password)) {
    // ...
}
```

A connection passed to `HighAvailabilityPgConnectionImpl.of(...)` is closed together with the cluster connection.
If it was created by a factory or with `ofOwned(...)`, do not use it afterwards.

**Your own pool.** Nothing changes with `of(...)` and `ofUrl(...)`. To close the pool together with the connection, use `ofOwned(...)`:

```java
final PgConnection pgConnection = JdbcPgConnection.ofOwned(new HikariDataSource(config), host);
```

**Your own implementation of `PgConnection`.** Add `void close()`. If it does not own any resources, leave the method empty.

**Your own subclass of a factory.** Implement `PgConnectionFactory` instead and create the connection with `of(...)` or `ofOwned(...)`.

**Static analysis.** Analyzers may report `PgConnection` variables that are not closed. This is safe to ignore for connections created with `of(...)` and `ofUrl(...)`.
