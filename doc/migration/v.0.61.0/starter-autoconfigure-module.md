## Breaking Changes — autoconfiguration of the checks moved to `pg-index-health-test-autoconfigure`

### What changed

The autoconfiguration that registers the beans of the standard checks no longer depends on JDBC
and has moved from `pg-index-health-test-starter` to a new artifact, `pg-index-health-test-autoconfigure`.
The new R2DBC starter `pg-index-health-r2dbc-test-starter` shares it with the JDBC starter.

| Before                                                                                    | After                                                                                       |
|-------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------|
| `io.github.mfvanek.pg.spring.DatabaseStructureChecksAutoConfiguration`                    | `io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration`        |
| Artifact `pg-index-health-test-starter`                                                   | Artifact `pg-index-health-test-autoconfigure` (`pg-index-health-test-starter` depends on it) |
| Listed in the `AutoConfiguration.imports` of `pg-index-health-test-starter`               | Listed in the `AutoConfiguration.imports` of `pg-index-health-test-autoconfigure`           |
| Active whenever a `PgConnection` bean exists                                              | Also requires `pg.index.health.test.enabled` to be `true` or absent                         |

The classes that remain in the JDBC starter moved to the `jdbc` package and got `Jdbc` in their names, like `r2dbc` and `R2dbc` of the R2DBC starter:

| Before                                                                                    | After                                                                                       |
|-------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------|
| `io.github.mfvanek.pg.spring.DatabaseStructureHealthAutoConfiguration`                    | `io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcAutoConfiguration`             |
| `io.github.mfvanek.pg.spring.DatabaseStructureHealthCondition`                            | `io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcCondition`                     |
| `io.github.mfvanek.pg.spring.DatabaseStructureHealthProperties`                           | `io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties`                    |
| `Automatic-Module-Name` of `pg-index-health-test-starter`: `io.github.mfvanek.pg.spring`  | `io.github.mfvanek.pg.spring.jdbc`                                                          |

The following stays the same:

- `pg-index-health-test-starter` brings the new artifact transitively: adding the starter is still enough;
- the names, types and set of the check beans.

### Migration

Most users of the starter need no changes. Update your code only if you reference these classes directly:

```properties
# Before
spring.autoconfigure.exclude=io.github.mfvanek.pg.spring.DatabaseStructureChecksAutoConfiguration
spring.autoconfigure.exclude=io.github.mfvanek.pg.spring.DatabaseStructureHealthAutoConfiguration

# After
spring.autoconfigure.exclude=io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration
spring.autoconfigure.exclude=io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcAutoConfiguration
```

```java
// Before
import io.github.mfvanek.pg.spring.DatabaseStructureChecksAutoConfiguration;
import io.github.mfvanek.pg.spring.DatabaseStructureHealthProperties;

// After
import io.github.mfvanek.pg.spring.autoconfigure.DatabaseStructureChecksAutoConfiguration;
import io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties;
```

A modular application that requires the JDBC starter by its automatic module name changes `requires io.github.mfvanek.pg.spring;`
to `requires io.github.mfvanek.pg.spring.jdbc;`.

The same applies to `@ImportAutoConfiguration`, `ApplicationContextRunner` configurations and `excludeName` attributes.

Be careful with string references (`spring.autoconfigure.exclude`, `excludeName`): Spring Boot silently ignores an exclusion
of a class that is not on the classpath, so the old name does not fail the startup — the check beans just reappear.
References by class (`exclude = DatabaseStructureChecksAutoConfiguration.class`) fail at compile time.

If your application declares its own `PgConnection` bean and sets `pg.index.health.test.enabled=false`,
the check beans are no longer created. Previously they were created regardless of this property.

`DatabaseStructureHealthJdbcProperties` has two new properties: `pg.index.health.test.datasource-username-property-name`
(default `spring.datasource.username`) and `pg.index.health.test.datasource-password-property-name` (default `spring.datasource.password`).
They name the properties with the credentials used to find the primary host of a datasource URL with several hosts.
Code that creates `DatabaseStructureHealthJdbcProperties` itself must pass both names to its constructor:

```java
// Before
new DatabaseStructureHealthProperties(true, "dataSource", "spring.datasource.url");

// After
new DatabaseStructureHealthJdbcProperties(true, "dataSource", "spring.datasource.url", "spring.datasource.username", "spring.datasource.password");
```

With `@ServiceConnection` the host of the `PgConnection` bean is now the host of the container, even if `spring.datasource.url` is set.
Previously it was the host from this property, and a placeholder in it that could not be resolved (e.g. `${DB_HOST}`) failed the startup.
Without `@ServiceConnection` (or another `JdbcConnectionDetails` bean of your own) and for a `DataSource` bean that you declare yourself,
the URL property is used as before,
including the one set with `pg.index.health.test.datasource-url-property-name`.
