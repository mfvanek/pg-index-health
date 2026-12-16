## User-defined (custom) checks

You can add your own database structure checks.
To do this, you need to create a class that inherits from the [AbstractCheckOnHost](../pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/checks/host/AbstractCheckOnHost.java) class:

```java
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.core.checks.common.StandardCheckInfo;
import io.github.mfvanek.pg.core.checks.extractors.ColumnExtractor;
import io.github.mfvanek.pg.core.checks.host.AbstractCheckOnHost;
import io.github.mfvanek.pg.model.column.Column;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class AllDateTimeColumnsShouldEndWithAtCheckOnHost extends AbstractCheckOnHost<Column> {

    public AllDateTimeColumnsShouldEndWithAtCheckOnHost(final PgConnection pgConnection) {
        super(Column.class, pgConnection,
            StandardCheckInfo.ofStatic("ALL_DATETIME_COLUMNS_SHOULD_END_WITH_AT", """
                select
                    t.oid::regclass::text as table_name,
                    col.attnotnull as column_not_null,
                    col.atttypid::regtype::text as column_type,
                    quote_ident(col.attname) as column_name
                from
                    pg_catalog.pg_class t
                    inner join pg_catalog.pg_namespace nsp on nsp.oid = t.relnamespace
                    inner join pg_catalog.pg_attribute col on col.attrelid = t.oid
                where
                    t.relkind in ('r', 'p') and
                    not t.relispartition and
                    col.attnum > 0 and /* to filter out system columns */
                    not col.attisdropped and
                    col.atttypid in ('timestamp without time zone'::regtype, 'timestamp with time zone'::regtype) and
                    right(col.attname, length('_at')) != '_at' and /* should end with _at */
                    nsp.nspname = :schema_name_param::text
                order by table_name, column_name;"""),
            ColumnExtractor.of());
    }
}
```

- Come up with a unique name for the new check.
- Write the SQL query with named parameters (`:name`); do not replace them with `?` placeholders.
  The library binds the following parameters automatically from the `PgContext` of the check:
  `:schema_name_param`, `:bloat_percentage_threshold` and `:remaining_percentage_threshold`.
  A query may use any subset of them.
- Pass a `DbRowExtractor` as the fourth constructor argument to convert query results to domain objects.
  You can use one of the [standard extractors](../pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/checks/extractors).

### Using your own query parameters

To bind parameters of your own, override the `doCheck` method and execute the query through `PgConnection`:

```java
@Override
protected List<Column> doCheck(final PgContext ctx) {
    return pgConnection.executeQuery(checkInfo.getSqlQuery(),
        Map.of("schema_name_param", ctx.getSchemaName(), "suffix_param", "_at"),
        rowMapper);
}
```

`PgConnection.executeQuery` binds every occurrence of a named parameter, ignores the values the query does not use
and throws `IllegalArgumentException` if a used parameter is missing.

More examples you can find in the [pg-index-health-demo](https://github.com/mfvanek/pg-index-health-demo) project.

### Using the Spring Framework for query execution

In custom checks, you can even use [JdbcClient](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jdbc/core/simple/JdbcClient.html)
to perform parameterized queries:

```java
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.jdbc.JdbcDbRow;
import io.github.mfvanek.pg.core.checks.common.StandardCheckInfo;
import io.github.mfvanek.pg.core.checks.extractors.TableWithColumnsExtractor;
import io.github.mfvanek.pg.core.checks.host.AbstractCheckOnHost;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.table.TableWithColumns;
import org.jspecify.annotations.NullMarked;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Objects;

@NullMarked
public class AllPrimaryKeysMustBeNamedAsIdCheckOnHost extends AbstractCheckOnHost<TableWithColumns> {

    private final JdbcClient jdbcClient;

    public AllPrimaryKeysMustBeNamedAsIdCheckOnHost(final PgConnection pgConnection, final JdbcClient jdbcClient) {
        super(TableWithColumns.class, pgConnection,
            StandardCheckInfo.ofStatic("ALL_PRIMARY_KEYS_MUST_BE_NAMED_AS_ID", """
                select
                    pc.oid::regclass::text as table_name,
                    pg_table_size(pc.oid) as table_size,
                    array_agg(quote_ident(col.attname) || ',' || col.attnotnull::text || ',' || col.atttypid::regtype::text order by col.attnum) as columns
                from
                    pg_catalog.pg_constraint c
                    inner join pg_catalog.pg_class pc on pc.oid = c.conrelid
                    inner join pg_catalog.pg_namespace nsp on nsp.oid = pc.relnamespace
                    inner join pg_catalog.pg_attribute col on col.attrelid = pc.oid and col.attnum = any(c.conkey)
                where
                    c.contype = 'p' and /* only primary keys */
                    not pc.relispartition and
                    nsp.nspname = :schema_name_param::text
                group by pc.relname, pc.oid, c.conkey
                having bool_and(col.attname <> 'id') /* the primary key is not named 'id' */
                order by table_name;"""),
            TableWithColumnsExtractor.of());
        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient cannot be null");
    }

    @Override
    protected List<TableWithColumns> doCheck(final PgContext ctx) {
        return jdbcClient.sql(checkInfo.getSqlQuery().getSql())
            .param("schema_name_param", ctx.getSchemaName())
            .query((rs, rowNum) -> rowMapper.extractData(JdbcDbRow.of(rs)))
            .list();
    }
}
```

`checkInfo.getSqlQuery().getSql()` returns the original text of the query with named parameters, which `JdbcClient` binds by itself.

Standard extractors read rows through the driver-agnostic `DbRow` interface:
use `JdbcDbRow.of(resultSet)` to adapt the JDBC `ResultSet` provided by `JdbcClient`.
