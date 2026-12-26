# ![pg-index-health](https://github.com/mfvanek/pg-index-health/blob/master/logo.png "pg-index-health")

**pg-index-health** is an embeddable schema linter for PostgreSQL that detects common anti-patterns and promotes best practices.

[![Java CI](https://github.com/mfvanek/pg-index-health/actions/workflows/tests.yml/badge.svg)](https://github.com/mfvanek/pg-index-health/actions/workflows/tests.yml "Java CI")
[![Maven Central](https://img.shields.io/maven-central/v/io.github.mfvanek/pg-index-health.svg)](https://search.maven.org/artifact/io.github.mfvanek/pg-index-health/ "Maven Central")
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://github.com/mfvanek/pg-index-health/blob/master/LICENSE "Apache License 2.0")
[![javadoc](https://javadoc.io/badge2/io.github.mfvanek/pg-index-health/javadoc.svg)](https://javadoc.io/doc/io.github.mfvanek/pg-index-health "javadoc")
[![codecov](https://codecov.io/gh/mfvanek/pg-index-health/branch/master/graph/badge.svg)](https://codecov.io/gh/mfvanek/pg-index-health)

[![Bugs](https://sonarcloud.io/api/project_badges/measure?project=mfvanek_pg-index-health&metric=bugs)](https://sonarcloud.io/summary/new_code?id=mfvanek_pg-index-health)
[![Vulnerabilities](https://sonarcloud.io/api/project_badges/measure?project=mfvanek_pg-index-health&metric=vulnerabilities)](https://sonarcloud.io/summary/new_code?id=mfvanek_pg-index-health)
[![Code Smells](https://sonarcloud.io/api/project_badges/measure?project=mfvanek_pg-index-health&metric=code_smells)](https://sonarcloud.io/summary/new_code?id=mfvanek_pg-index-health)
[![Lines of Code](https://sonarcloud.io/api/project_badges/measure?project=mfvanek_pg-index-health&metric=ncloc)](https://sonarcloud.io/summary/new_code?id=mfvanek_pg-index-health)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=mfvanek_pg-index-health&metric=coverage)](https://sonarcloud.io/summary/new_code?id=mfvanek_pg-index-health)

[![Mutation testing badge](https://img.shields.io/endpoint?style=flat&url=https%3A%2F%2Fbadge-api.stryker-mutator.io%2Fgithub.com%2Fmfvanek%2Fpg-index-health%2Fmaster)](https://dashboard.stryker-mutator.io/reports/github.com/mfvanek/pg-index-health/master)

## What is this?

**pg-index-health** is a Java library designed to analyze PostgreSQL database schemas and help developers build efficient, reliable applications.

It scans database structures to identify common schema-level pitfalls that often go unnoticed until they cause problems in production.

By embedding **pg-index-health** into your CI/CD pipeline, you can proactively catch schema design flaws, enforce consistency, and adhere to PostgreSQL best practices before they impact performance or reliability.

## Available checks

A list of all available checks (rules/diagnostics) can be found [here](doc/available_checks.md).  
In code, you can get all checks through an instance of the [StandardChecksOnHost](pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/checks/host/StandardChecksOnHost.java) or [StandardChecksOnCluster](pg-index-health/src/main/java/io/github/mfvanek/pg/health/checks/cluster/StandardChecksOnCluster.java) class.

### User-defined (custom) checks

You can add your own database structure checks [as shown in the link](doc/custom_checks.md).

## Installation

Using Gradle:

```kotlin
implementation("io.github.mfvanek:pg-index-health:0.60.0")
```

Using Maven:

```xml
<dependency>
  <groupId>io.github.mfvanek</groupId>
  <artifactId>pg-index-health</artifactId>
  <version>0.60.0</version>
</dependency>
```

Starting with version 0.61.0, the checks do not depend on a database driver: they work through the `PgConnection` interface.
Add one of the connection artifacts below to connect to the database
(see the [migration guide](doc/migration/v.0.61.0/connection-module-split.md)).

### JDBC

* Add the `io.github.mfvanek:pg-index-health-jdbc-connection` artifact and the JDBC driver `org.postgresql:postgresql`.
  The Spring Boot starter brings the artifact transitively.
* `JdbcPgConnectionFactory` creates a connection with its own pool of up to two connections (Apache Commons DBCP2) from a URL.
  The second connection is opened only when the first one is busy, e.g. to look for the primary host during a long query.
  `JdbcPgConnection.of(...)` and `JdbcPgConnection.ofUrl(...)` wrap your own `javax.sql.DataSource`.
* Close connections created by the factory: `close()` closes their pools. A `DataSource` passed to `of(...)` or `ofUrl(...)` is never closed
  (see the [migration guide](doc/migration/v.0.61.0/closing-connections.md)).
* Each query is limited to 120 seconds by default, also with your own `DataSource`; to execute your own query longer,
  pass the timeout to `PgConnection.executeQuery(query, parameters, extractor, queryTimeout)`. Checks always use the default timeout.
  The timeout does not include the time to get a connection from your `DataSource`: limit it in its settings (e.g. `loginTimeout` in the URL).
  The factory limits connecting and logging in to 10 seconds unless the URL sets `loginTimeout`,
  and waiting for data from the server to 132 seconds unless the URL sets `socketTimeout`: set it for queries longer than 120 seconds
  (see the [migration guide](doc/migration/v.0.61.0/timeouts.md)).
* URLs to a single host (`jdbc:postgresql://host:5432/db`) and to several hosts (`jdbc:postgresql://host1:5432,host2:5432/db`) are supported.
  The port of a host is optional and defaults to `5432`; credentials (`user:password@`) in the URL are not supported, as in the JDBC driver.
* For a Testcontainers URL (`jdbc:tc:postgresql:...`), `JdbcPgConnection.ofUrl(...)` takes the real URL from the connection metadata.
* For a URL with several hosts (given or from the metadata), `JdbcPgConnection.ofUrl(...)` finds the primary host among them:
  it connects to the hosts one by one with the given user name and password; a host that cannot be connected to is skipped.
  A read-only primary (e.g. the former one after a failover) is used only if no other primary is found.
  The user name and password are required for such a URL, but the URL parameters `user` and `password` take precedence over them, as in the JDBC driver.
  The `DataSource` must connect to the primary host (e.g. with `targetServerType=primary`).

### R2DBC

* Add the `io.github.mfvanek:pg-index-health-r2dbc-connection` artifact and the R2DBC driver `org.postgresql:r2dbc-postgresql`
  (the driver is not brought transitively).
* `R2dbcPgConnectionFactory` creates a connection with its own pool of up to two connections (r2dbc-pool) from a URL; a `pool:` in the URL is replaced with it.
  Close connections created by the factory in the same way as for JDBC.
* Each query is limited to 120 seconds by default, including the time to connect; another timeout is passed in the same way as for JDBC.
* `R2dbcPgConnectionFactory` also sets `statementTimeout` to 240 seconds unless the URL sets it. For longer queries use `new R2dbcPgConnectionFactory(statementTimeout)`:
  the value must be from 1 millisecond to about 24.8 days (`Integer.MAX_VALUE` milliseconds, the limit of `statement_timeout` in PostgreSQL).
  The driver sends this option as a startup parameter:
  if a connection pooler rejects it (e.g. PgBouncer without `statement_timeout` in `ignore_startup_parameters`),
  disable it with `new R2dbcPgConnectionFactory(statementTimeout, false)`.
* When a query times out, it is cancelled on the server, and then the physical connection that executed it is closed instead of being returned to the pool,
  also with your own `io.r2dbc.spi.ConnectionFactory` passed to `R2dbcPgConnection.of(...)`. The query is not cancelled in these cases,
  so limit it with `statement_timeout`:
  * your factory shares one connection between queries (e.g. `SingleConnectionFactory` from Spring with `suppressClose`):
    the connection stays open, and the cancel request could hit a query of your application;
  * your factory wraps connections in a class that does not implement `io.r2dbc.spi.Wrapped`;
  * the library has no access to the classes of the driver (a warning is logged): in a modular application add `requires r2dbc.postgresql`
    to your `module-info.java`.
* URLs to a single host (`r2dbc:postgresql://host:5432/db`) and to several hosts (`r2dbc:postgresql:failover://host1:5432,host2:5432/db`)
  are supported, as well as the `r2dbcs:` and `r2dbc:pool:` forms; the port defaults to 5432.
  The legacy `r2dbc:postgres://` scheme is not supported.
* When the URL has no real host (`null`, blank or a Testcontainers URL `r2dbc:tc:postgresql:...`), `R2dbcPgConnection.ofUrl(...)` obtains the host
  from the database (`inet_server_addr()` and `inet_server_port()`): for a container it is the address inside the Docker network,
  for an IPv4-mapped address (`::ffff:172.17.0.2`) it is the IPv4 address, for a Unix-domain socket or `::1` it is `localhost`;
  other IPv6 server addresses are rejected with an `IllegalStateException`.
* For a `failover` URL with several hosts, `R2dbcPgConnection.ofUrl(...)` finds the primary host among them:
  it connects to the hosts one by one with the given user name and password; a host that cannot be connected to is skipped.
  A read-only primary is used only if no other primary is found.
  The user name and password are required for such a URL: the credentials `user:password@` of the URL are not used.
  The `ConnectionFactory` must connect to the primary host (e.g. with `targetServerType=primary`).
* Checks are blocking calls: do not run them on a non-blocking thread (e.g. a Netty event loop); use `Schedulers.boundedElastic()` instead.
* In a modular application that passes its own `ConnectionFactory`, declare `requires r2dbc.spi` in your `module-info.java`.

IPv6 addresses in URLs are not supported by either connection artifact.

## How to use

There are two main scenarios of using **pg-index-health** in your projects:
* unit\functional testing (see **standard test** in a section below) locally and in CI for compliance of the database structure with best practices;
* collecting indexes, tables and sequences health data and bloat monitoring in runtime on production.

All these cases are covered with examples in the [pg-index-health-demo](https://github.com/mfvanek/pg-index-health-demo) project.

## Integration with Spring Boot

There is a Spring Boot starter [pg-index-health-test-starter](spring-boot-integration%2Fpg-index-health-test-starter)
for unit/integration testing as well.  
More examples you can find in the [pg-index-health-demo](https://github.com/mfvanek/pg-index-health-demo) project.

### Starter installation

Using Gradle:

```kotlin
testImplementation("io.github.mfvanek:pg-index-health-test-starter:0.60.0")
```

Using Maven:

```xml
<dependency>
    <groupId>io.github.mfvanek</groupId>
    <artifactId>pg-index-health-test-starter</artifactId>
    <version>0.60.0</version>
    <scope>test</scope>
</dependency>
```

### R2DBC starter

For an application on R2DBC use [pg-index-health-r2dbc-test-starter](spring-boot-integration%2Fpg-index-health-r2dbc-test-starter) instead
(since 0.61.0). It needs no JDBC driver: it creates the `PgConnection` bean from the `io.r2dbc.spi.ConnectionFactory` bean
with the R2DBC driver `org.postgresql:r2dbc-postgresql` on the classpath.

```kotlin
testImplementation("io.github.mfvanek:pg-index-health-r2dbc-test-starter:0.61.0")
```

* The host is taken from the connection details of Spring Boot (the `R2dbcConnectionDetails` bean, e.g. created by `@ServiceConnection`;
  only for a `connectionFactory` bean created by Spring Boot), then from the `spring.r2dbc.url` property, and then from the database.
  Sources without a real host are skipped, e.g. a Testcontainers URL `r2dbc:tc:`.
  A host that the library does not support (an IPv6 address, a port below 1024) is skipped in the connection details, but fails the startup in the property.
  The connection details that Spring Boot creates from its own properties are skipped as well:
  the URL property is used as is, with its scheme and parameters.
  If you declare the `connectionFactory` bean yourself, the property must contain its URL (see `r2dbc-url-property-name` below);
  without the property the host is taken from the database.
  The JDBC starter does the same with `JdbcConnectionDetails`, the `dataSource` bean, the `spring.datasource.url` property and the connection metadata.
* For a URL with several hosts the primary host is found with the credentials from the `spring.r2dbc.username`
  and `spring.r2dbc.password` properties; the JDBC starter uses `spring.datasource.username` and `spring.datasource.password` for it
  (the property names are set with `pg.index.health.test.datasource-username-property-name` and `...datasource-password-property-name`).
  These properties are required for such a URL, even if the URL contains credentials.
  When the JDBC starter takes such a URL from the connection details, it uses their credentials instead of the properties.
* The starter is disabled when the URL property contains a URL of another database, also with `@ServiceConnection`.
* Properties: `pg.index.health.test.enabled`, `pg.index.health.test.connection-factory-bean-name` (default `connectionFactory`),
  `pg.index.health.test.r2dbc-url-property-name` (default `spring.r2dbc.url`),
  `pg.index.health.test.r2dbc-username-property-name` (default `spring.r2dbc.username`)
  and `pg.index.health.test.r2dbc-password-property-name` (default `spring.r2dbc.password`).
  Without a bean named `connectionFactory` and without this property, the unique (or `@Primary`) `ConnectionFactory` bean is used;
  the JDBC starter does the same for `DataSource`.
* Checks are blocking calls: call them from a test thread or move them to `Schedulers.boundedElastic()` in reactive code
  (see [the standard test](doc/standard_test.md#standard-test-with-r2dbc)).

### Standard test

Add a standard test to your project [as shown in the link](doc/standard_test.md). Ideally, all checks should pass and return an empty result.

### Spring Boot compatibility

| Spring Boot | Minimum JDK | pg-index-health-test-starter |
|-------------|-------------|------------------------------|
| 3.5.x       | 17          | 0.40.x — 0.41.x              |
| 4.0.x       | 17          | 0.50.x — 0.60.x                       |

#### Spring Boot 4 compatibility

* Starting from [0.30.2](https://github.com/mfvanek/pg-index-health/releases/tag/v.0.30.2)
  added support for [Spring Boot 4.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)
* Starting from [0.50.0](https://github.com/mfvanek/pg-index-health/releases/tag/v.0.50.0) the starter is built against Spring Boot 4.0 only; Spring Boot 3.x is no longer supported

## Supported PostgreSQL versions

[![PostgreSQL 15](https://img.shields.io/badge/PostgreSQL-15-green.svg)](https://www.postgresql.org/about/news/postgresql-15-released-2526/ "PostgreSQL 15")
[![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-green.svg)](https://www.postgresql.org/about/news/postgresql-16-released-2715/ "PostgreSQL 16")
[![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-green.svg)](https://www.postgresql.org/about/news/postgresql-17-released-2936/ "PostgreSQL 17")
[![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL-18-green.svg)](https://www.postgresql.org/about/news/postgresql-18-released-3142/ "PostgreSQL 18")
[![PostgreSQL 19](https://img.shields.io/badge/PostgreSQL-19-green.svg)](https://www.postgresql.org/about/news/postgresql-19-released-3449/ "PostgreSQL 19")

### Support for previous versions of PostgreSQL

Compatibility with previous PostgreSQL versions is no longer guaranteed.  
We focus only on the currently maintained versions of PostgreSQL.  
For more information please see [PostgreSQL Versioning Policy](https://www.postgresql.org/support/versioning/).

## Supported Java versions

Supports [Java 17](https://www.java.com/en/) and above.

## Articles and publications

### In English

* [pg-index-health – a static analysis tool for you PostgreSQL database](https://dev.to/mfvanek/pg-index-health-a-static-analysis-tool-for-you-postgresql-database-2no5)

### In Russian

* [pg-index-health – static analysis of the structure of PostgreSQL databases](https://habr.com/ru/articles/871546/)
* [Index health in PostgreSQL through the eyes of a Java developer](https://habr.com/ru/post/490824/)
* [DBA: finding useless indexes](https://habr.com/ru/companies/tensor/articles/488104/)
* [The series of articles "Static analysis of the database structure"](https://habr.com/ru/articles/800121/)

## Questions, issues, feature requests and contributions

* If you have any question or a problem with the library, please [file an issue](https://github.com/mfvanek/pg-index-health/issues).
* Contributions are always welcome! Please see [contributing guide](CONTRIBUTING.md) for more details.
* We utilize [Testcontainers](https://www.testcontainers.org/) for testing **pg-index-health**. 
So you need to have [Docker](https://www.docker.com/) installed on your machine.

## Similar solutions

- [PostgreSQL Wiki - Don't Do This](https://wiki.postgresql.org/wiki/Don%27t_Do_This) — a short list of common mistakes.
- [db_verifier](https://github.com/sdblist/db_verifier) — scripts to check the database structure for errors or non-recommended practices.
- [SchemaCrawler Linter](https://www.schemacrawler.com/lint.html) — a free database schema linter.
- [Squawk](https://github.com/sbdchd/squawk) — a linter for Postgres migrations.
- [pgrubic](https://github.com/bolajiwahab/pgrubic) — a PostgreSQL linter and formatter for schema migrations and design best practices.
- [schemalint](https://github.com/kristiandupont/schemalint) — a Postgres databases schema linter.
- [index-digest](https://github.com/macbre/index-digest) — a database linter for MySQL and MariaDB.
- [Azimutt](https://azimutt.app/features/analysis) — a linter for database.
