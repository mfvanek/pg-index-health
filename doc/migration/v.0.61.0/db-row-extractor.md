## Breaking Changes — `ResultSetExtractor` is replaced by the driver-agnostic `DbRowExtractor`

### What changed

Extractors no longer depend on JDBC. The interface `io.github.mfvanek.pg.core.checks.common.ResultSetExtractor`
(with `java.sql.ResultSet` in its signature) has been **removed** without a deprecation period.
It is replaced by two new interfaces in the `io.github.mfvanek.pg.connection.query` package (module `pg-index-health-connection`):

- `DbRowExtractor<T>` — maps a single row of a query result to a domain object: `T extractData(DbRow row)`;
- `DbRow` — a driver-agnostic view of the current row with methods
  `getString`, `getLong`, `getDouble`, `getBoolean`, `getStringArray` and `getObject(columnName, type)`.

The new class `io.github.mfvanek.pg.connection.jdbc.JdbcDbRow` (module `pg-index-health-jdbc-connection`) adapts a JDBC `ResultSet` to `DbRow`.

| Before                                                             | After                                                                   |
|--------------------------------------------------------------------|-------------------------------------------------------------------------|
| `ResultSetExtractor<T>`                                            | `DbRowExtractor<T>`                                                     |
| `T extractData(ResultSet resultSet) throws SQLException`           | `T extractData(DbRow row)` — no checked exceptions                      |
| `default T mapRow(ResultSet rs, int rowNum)` (Spring `RowMapper`)  | Removed; use `(rs, rowNum) -> extractor.extractData(JdbcDbRow.of(rs))` |
| `resultSet.getArray("columns").getArray()` cast to `String[]`      | `row.getStringArray("columns")`                                         |
| Reading a column by index, e.g. `rs.getString(1)`                  | Only by column name; give the column an alias in the query              |
| `AbstractCheckOnHost(Class, PgConnection, CheckInfo, ResultSetExtractor)` | `AbstractCheckOnHost(Class, PgConnection, CheckInfo, DbRowExtractor)` |

All standard extractors (`TableExtractor.of()`, `IndexWithColumnsExtractor.of()`, etc.) now return `DbRowExtractor<T>`.
Custom checks that pass a standard extractor to `AbstractCheckOnHost` need no changes.

### Behavior of `DbRow`

- `getString` and `getStringArray` throw `NullPointerException` when the value is SQL `NULL`.
- `getLong`, `getDouble` and `getBoolean` return `0`, `0.0` and `false` for SQL `NULL`, as JDBC does.
- `getObject` returns `null` for SQL `NULL`.
- With JDBC, any `SQLException` is rethrown as `PgSqlException`.
- A `DbRow` is valid only during the `extractData` call; do not keep a reference to it.

### How to migrate

A custom extractor:

```java
// before
public final class MyExtractor implements ResultSetExtractor<Table> {
    @Override
    public Table extractData(final ResultSet resultSet) throws SQLException {
        return Table.of(resultSet.getString("table_name"), resultSet.getLong("table_size"));
    }
}

// after
public final class MyExtractor implements DbRowExtractor<Table> {
    @Override
    public Table extractData(final DbRow row) {
        return Table.of(row.getString("table_name"), row.getLong("table_size"));
    }
}
```

A custom check that executes its query with Spring's `JdbcClient` (or `JdbcTemplate`):

```java
// before
return jdbcClient.sql(checkInfo.getSqlQuery())
    .param("schema_name_param", ctx.getSchemaName())
    .query(rowMapper::mapRow)
    .list();

// after
return jdbcClient.sql(checkInfo.getSqlQuery().getSql())
    .param("schema_name_param", ctx.getSchemaName())
    .query((rs, rowNum) -> rowMapper.extractData(JdbcDbRow.of(rs)))
    .list();
```
