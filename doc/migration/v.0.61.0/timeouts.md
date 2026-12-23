## Breaking Changes — timeouts of queries and connections

### What changed

A host that accepts a connection but never answers no longer blocks the library forever.

| What                                                               | Before                          | After                                                                 |
|--------------------------------------------------------------------|---------------------------------|-----------------------------------------------------------------------|
| A query via `JdbcPgConnection`                                     | not limited                     | 120 seconds (`PgConnection.DEFAULT_QUERY_TIMEOUT`), as in `R2dbcPgConnection` |
| Connecting and logging in, pool of `JdbcPgConnectionFactory`       | not limited                     | 10 seconds, unless the URL sets `loginTimeout`                        |
| Connecting and logging in, pool of `R2dbcPgConnectionFactory`      | new in 0.61.0                   | 10 seconds                                                            |
| The query of `PrimaryHostDeterminerImpl`                           | not limited                     | 10 seconds                                                            |
| `HighAvailabilityPgConnectionFactory` when a host is unreachable   | failed with the error of the host, if the host was checked before the primary | skips the host with a warning in the log; the host stays in the cluster |

A JDBC query that exceeds the timeout fails with `PgSqlException` and SQLSTATE `57014`.
If the host has stopped answering, the query fails 10 seconds after the timeout, and the JDBC connection is closed.
A shorter network timeout (e.g. `socketTimeout` in the URL) still applies.

If no host is the primary, `HighAvailabilityPgConnectionFactory` throws `NoSuchElementException`, and the errors of the hosts are suppressed in it.
This includes the case when all hosts are unreachable or the password is wrong: previously it was a `PgSqlException`.

### How to migrate

**Queries longer than 120 seconds.** The timeout applies to each query separately. Pass a longer one to your own query:

```java
pgConnection.executeQuery(query, parameters, extractor, Duration.ofMinutes(5L));
```

`R2dbcPgConnectionFactory` limits a query on the server to 240 seconds. If your timeout is longer, also set a longer statement timeout: `new R2dbcPgConnectionFactory(Duration.ofMinutes(5L))`.
Checks always use the default timeout.

**Slow logins.** Add `loginTimeout` (in seconds) to the JDBC URL: `jdbc:postgresql://host:5432/db?loginTimeout=30`.
For a URL with several hosts passed to `JdbcPgConnectionFactory.dataSourceFor(...)`, `loginTimeout` covers all hosts together,
so set `connectTimeout` less than `loginTimeout`; otherwise an unreachable host takes the whole time.

**Your own `DataSource`.** The library limits only queries, not the time to get a connection.
Set `loginTimeout` in the URL and the maximum time to wait for a connection in the settings of your pool.

**Your own implementation of `PgConnection`.** Implement a single method that executes queries:

```java
<T> List<T> executeQuery(SqlQuery query, Map<String, ?> parameters, DbRowExtractor<T> extractor, Duration queryTimeout);
```

The overloads without a timeout call it with `PgConnection.DEFAULT_QUERY_TIMEOUT`.
If you mock `PgConnection` in tests, note that `PrimaryHostDeterminerImpl` calls this method.

**Error handling.** Catch `NoSuchElementException` and look at `getSuppressed()` to find out why the primary was not found.
