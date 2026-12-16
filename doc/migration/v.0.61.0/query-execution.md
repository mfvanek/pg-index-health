## Breaking Changes — queries are executed by `PgConnection` and keep named parameters

### What changed

Checks no longer execute JDBC statements themselves: the connection executes queries and hides the nature of the driver.
SQL queries now keep their named parameters (e.g. `:schema_name_param`) until execution;
the driver adapter replaces them with its own bind markers and binds the values.

New types in the `io.github.mfvanek.pg.connection.query` package (module `pg-index-health-jdbc-connection`):

- `SqlQuery` — an immutable SQL query with named parameters, parsed once: `SqlQuery.of(sql)`, `getSql()`, `getParameterNames()`;
- `BindMarkers` — the style of positional bind markers used by a driver (`?` for JDBC, `$1` for PostgreSQL itself).

New method `PgConnection.executeQuery(SqlQuery, Map<String, ?>, DbRowExtractor<T>)` and its overload without parameters.

New class `io.github.mfvanek.pg.core.utils.QueryParameters` with the names of the parameters
available to the queries of checks and `QueryParameters.of(PgContext)` to build their values.

| Before                                                                      | After                                                                                     |
|-----------------------------------------------------------------------------|-------------------------------------------------------------------------------------------|
| `PgConnection.getDataSource()`                                              | Removed; use `PgConnection.executeQuery(...)` or keep a reference to your own `DataSource` |
| `io.github.mfvanek.pg.core.utils.NamedParametersParser.parse(sql)`          | Removed; pass the SQL with named parameters as is                                         |
| `io.github.mfvanek.pg.core.utils.QueryExecutors`                            | Removed; use `PgConnection.executeQuery(...)`                                             |
| `io.github.mfvanek.pg.core.checks.common.QueryExecutor`                     | Removed                                                                                   |
| `CheckInfo.getQueryExecutor()`                                              | Removed                                                                                   |
| `String CheckInfo.getSqlQuery()` with `?` placeholders                      | `SqlQuery CheckInfo.getSqlQuery()` with named parameters; the text is `getSqlQuery().getSql()` |
| `new StandardCheckInfo(name, topology, sql, queryExecutor, runtime)`        | `new StandardCheckInfo(name, topology, sql, runtime)`                                     |
| `StandardCheckInfo(name, sql, queryExecutor, runtime)` (protected)          | `StandardCheckInfo(name, sql, runtime)`                                                   |
| `StandardCheckInfo.ofStatic(name, sqlWithQuestionMarks)`                    | `StandardCheckInfo.ofStatic(name, sqlWithNamedParameters)`                                |
| `SqlQueryReader.getQueryFromFile(...)` returned the SQL with `?`            | Returns the SQL with named parameters                                                     |
| `PrimaryHostDeterminerImpl` used `PgConnection.getDataSource()`             | Uses `PgConnection.executeQuery(...)`                                                     |

Modules `pg-index-health-core`, `pg-index-health` and `pg-index-health-logger` no longer require the `java.sql` module.

### Parameters available to the queries of checks

| Parameter                         | Value                                     |
|-----------------------------------|-------------------------------------------|
| `:schema_name_param`              | `PgContext.getSchemaName()`               |
| `:bloat_percentage_threshold`     | `PgContext.getBloatPercentageThreshold()` |
| `:remaining_percentage_threshold` | `PgContext.getRemainingPercentageThreshold()` |

Every check receives all of them; a query may use any subset.
A parameter used by the query but not specified causes `IllegalArgumentException`.

Named parameters are not recognized inside string literals, quoted identifiers, comments and array slices;
a type cast (`::text`) is not a parameter. A bare `?` is not a bind marker anymore: it is passed to the database as is,
so PostgreSQL operators such as `jsonb ? 'key'` keep working.

### How to migrate

A custom check with its own SQL query:

```java
// before
StandardCheckInfo.ofStatic("MY_CHECK", NamedParametersParser.parse("""
    select ... where nsp.nspname = :schema_name_param::text"""))

// after
StandardCheckInfo.ofStatic("MY_CHECK", """
    select ... where nsp.nspname = :schema_name_param::text""")
```

If the query was written with `?` placeholders, replace them with named parameters:
`nsp.nspname = ?::text` becomes `nsp.nspname = :schema_name_param::text`.

A custom check that executes its query with Spring's `JdbcClient` (or `NamedParameterJdbcTemplate`) passes the original text of the query:

```java
// before
return jdbcClient.sql(checkInfo.getSqlQuery())
    ...

// after
return jdbcClient.sql(checkInfo.getSqlQuery().getSql())
    ...
```

Code that executed queries with `QueryExecutors` or through `PgConnection.getDataSource()`:

```java
// before
final List<String> names = QueryExecutors.executeQueryWithSchema(pgConnection, ctx, sqlWithQuestionMarks,
    rs -> rs.getString("table_name"));

// after
final List<String> names = pgConnection.executeQuery(SqlQuery.of(sqlWithNamedParameters),
    Map.of("schema_name_param", ctx.getSchemaName()),
    row -> row.getString("table_name"));
```
