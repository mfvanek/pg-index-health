## Breaking Changes — timeouts of queries and connections

### What changed

A host that accepts a connection but never answers no longer blocks the library forever.

| What                                                               | Before                          | After                                                                 |
|--------------------------------------------------------------------|---------------------------------|-----------------------------------------------------------------------|
| A query via `JdbcPgConnection`                                     | not limited                     | 120 seconds (`PgConnection.DEFAULT_QUERY_TIMEOUT`), as in `R2dbcPgConnection` |
| Connecting and logging in, pool of `JdbcPgConnectionFactory`       | not limited                     | 10 seconds, unless the URL sets `loginTimeout`                        |
| Waiting for data from the server, pool of `JdbcPgConnectionFactory` | not limited                    | 132 seconds, unless the URL sets `socketTimeout`                      |
| Connecting and logging in, pool of `R2dbcPgConnectionFactory`      | new in 0.61.0                   | 10 seconds for an attempt, up to two attempts                         |
| The query of `PrimaryHostDeterminerImpl`                           | not limited                     | 10 seconds                                                            |
| `HighAvailabilityPgConnectionFactory` when a host is unreachable   | failed with the error of the host, if the host was checked before the primary | skips the host with a warning in the log; the host stays in the cluster |

A query that exceeds the timeout fails with `PgSqlException` and SQLSTATE `57014` in both drivers.
If the host has stopped answering, a JDBC query fails 10 seconds after the timeout, and the JDBC connection is closed.
A shorter network timeout (e.g. `socketTimeout` in the URL) still applies.

If no host is the primary, `HighAvailabilityPgConnectionFactory` throws `NoSuchElementException`, and the errors of the hosts are suppressed in it.
This includes the case when all hosts are unreachable or the password is wrong: previously it was a `PgSqlException`.

### How to migrate

**Queries longer than 120 seconds.** The timeout applies to each query separately. Pass a longer one to your own query, up to 24 hours (`PgConnection.MAX_QUERY_TIMEOUT`):

```java
pgConnection.executeQuery(query, parameters, extractor, Duration.ofMinutes(5L));
```

`R2dbcPgConnectionFactory` limits a query on the server to 240 seconds. If your timeout is longer, also set a longer statement timeout: `new R2dbcPgConnectionFactory(Duration.ofMinutes(5L))`.
`JdbcPgConnectionFactory` limits waiting for data from the server to 132 seconds (the default timeout plus 10%). If your timeout is longer than 120 seconds,
also set `socketTimeout` (in seconds) in the URL, at least 10 seconds longer than your timeout: `jdbc:postgresql://host:5432/db?socketTimeout=310`.
Checks always use the default timeout.

**Slow logins, JDBC.** Add `loginTimeout` (in seconds) to the URL: `jdbc:postgresql://host:5432/db?loginTimeout=30`.

**Slow logins, R2DBC.** `connectTimeout` in the URL does not extend the limit of `R2dbcPgConnectionFactory`.
Create your own pool (`io.r2dbc:r2dbc-pool`) with a longer limit; closing the connection closes the pool:

```java
// connectionFactory connects to pgUrl with your credentials
ConnectionPool pool = new ConnectionPool(ConnectionPoolConfiguration.builder(connectionFactory)
    .initialSize(0)
    .maxSize(2)
    .maxCreateConnectionTime(Duration.ofSeconds(30L))
    .build());
PgConnection pgConnection = R2dbcPgConnection.ofOwned(pool, PgHostImpl.ofUrl(pgUrl));
```

The 10 seconds of `PrimaryHostDeterminerImpl` include logging in with R2DBC. If it takes longer,
`HighAvailabilityPgConnectionFactoryImpl` does not find the primary and throws `NoSuchElementException`.

**Your own `DataSource`.** The library limits only queries, not the time to get a connection.
Set `loginTimeout` in the URL and the maximum time to wait for a connection in the settings of your pool.
If a host accepts connections but does not answer, each login attempt also leaves a thread of the JDBC driver that waits for the host forever.
To end such threads, set `socketTimeout` in the URL. It limits queries as well: make it at least 10 seconds longer than your longest query timeout.

**Your own implementation of `PgConnection`.** Implement a single method that executes queries:

```java
<T> List<T> executeQuery(SqlQuery query, Map<String, ?> parameters, DbRowExtractor<T> extractor, Duration queryTimeout);
```

The overloads without a timeout call it with `PgConnection.DEFAULT_QUERY_TIMEOUT`.
If you mock `PgConnection` in tests, note that `PrimaryHostDeterminerImpl` calls this method.

**Error handling.** Catch `NoSuchElementException` and look at `getSuppressed()` to find out why the primary was not found.
