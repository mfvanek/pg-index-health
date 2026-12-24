## Breaking Changes — `PgUrlParser` is an interface; JDBC and R2DBC URLs have their own utility classes

### What changed

`io.github.mfvanek.pg.connection.host.PgUrlParser` was a final utility class that understood only JDBC URLs.
It is now a sealed interface for URLs of any supported driver, and each driver has a utility class with static methods in the same package:

| Class              | Accepted URLs                                                                                                    | Static methods |
|--------------------|------------------------------------------------------------------------------------------------------------------|----------------|
| `JdbcPgUrlParser`  | `jdbc:postgresql://host1:port1,host2:port2/db?params`                                                            | `supports`, `buildCommonUrlToPrimary`, `maskCredentials` |
| `R2dbcPgUrlParser` | `r2dbc:postgresql://host:port/db`, `r2dbc:postgresql:failover://host1:port1,host2:port2/db`, the same with `r2dbcs:` and `pool:` | `supports`, `buildCommonUrlToPrimary`, `maskCredentials`, `withoutConnectionPool` |

Use the utility class when the kind of URL is known, and `PgUrlParser.forUrl(pgUrl)` otherwise:
it returns the parser that supports the given URL. The interface cannot be implemented outside the library.
The legacy `r2dbc:postgres://` scheme is not supported.

| Before                                                          | After                                                                              |
|-----------------------------------------------------------------|------------------------------------------------------------------------------------|
| `PgUrlParser.URL_HEADER`                                        | `JdbcPgUrlParser.URL_HEADER`                                                       |
| `PgUrlParser.TESTCONTAINERS_PG_URL_PREFIX`                      | `JdbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX`                                     |
| `PgUrlParser.extractNameWithPortAndUrlForEachHost(pgUrl)`       | `PgUrlParser.forUrl(pgUrl).extractNameWithPortAndUrlForEachHost(pgUrl)`            |
| `PgUrlParser.buildCommonUrlToPrimary(String, String)`           | `JdbcPgUrlParser.buildCommonUrlToPrimary(String, String, String...)`               |
| `PgUrlParser.buildCommonUrlToPrimary(String, String, Map)`      | `JdbcPgUrlParser.buildCommonUrlToPrimary(Set.of(firstUrl, secondUrl), Map)`        |
| `PgUrlParser.buildCommonUrlToPrimary(Set)`                      | `JdbcPgUrlParser.buildCommonUrlToPrimary(Set)`                                     |
| `PgUrlParser.buildCommonUrlToPrimary(Set, Map)`                 | `JdbcPgUrlParser.buildCommonUrlToPrimary(Set, Map)`                                |

New public methods of the interface: `supports`, `extractHostNames`, `isReplicaUrl` (previously package-private), `maskCredentials`
and `withPrimaryTargetServerType` (sets `targetServerType=primary` in a URL).

### Behavior changes for JDBC URLs

The results for URLs with hosts, ports and a database name stay the same, including the default parameters of the common URL
(`targetServerType=primary`, `hostRecheckSeconds=2`, `connectTimeout=1`, `socketTimeout=600`).
Other URLs were often parsed incorrectly. Now the hosts end at the first `/` or `?` after the prefix, and invalid URLs
are rejected with `IllegalArgumentException` instead of producing a wrong result or an unexpected exception.
A host without a port gets the default port `5432` in all methods (as in pgjdbc); previously `extractHostNames` and `PgHostImpl.ofUrl` failed on it.

| URL                                                     | Before                                                            | After                                                         |
|---------------------------------------------------------|-------------------------------------------------------------------|---------------------------------------------------------------|
| A parameter contains `/`: `.../db?sslrootcert=/a/b`     | hosts were taken up to the last `/`, so the parsing failed        | the URL is parsed correctly                                   |
| Parameters without a database: `jdbc:postgresql://h1:5432?ssl=true` | `NumberFormatException` from `extractHostNames` and `PgHostImpl.ofUrl` | the host `h1:5432` is extracted                    |
| No hosts: `jdbc:postgresql://`, `jdbc:postgresql:///db` | an empty list of hosts                                            | `pgUrl must contain at least one host`                        |
| An empty host: `jdbc:postgresql://h1:5432,,h2:5432/db`  | skipped by `extractHostNames`, a URL without a host from `extractNameWithPortAndUrlForEachHost` | `pgUrl cannot contain an empty host` |
| A host without a port: `jdbc:postgresql://h1/db`        | `ArrayIndexOutOfBoundsException` or `NumberFormatException` from `extractHostNames` and `PgHostImpl.ofUrl`; a URL without a port from `extractNameWithPortAndUrlForEachHost` | the default port is used: the host `h1:5432` and the URL `jdbc:postgresql://h1:5432/db` |
| A host with an invalid port: `jdbc:postgresql://h1:abc/db` | `NumberFormatException` from `extractHostNames` and `PgHostImpl.ofUrl` | `pgUrl contains an invalid host: the expected format is host:port` (the host is not printed) |
| Credentials: `jdbc:postgresql://user:pw@h1:5432/db`     | `NumberFormatException` from `extractHostNames`; the credentials became a part of the host in `extractNameWithPortAndUrlForEachHost` | `pgUrl cannot contain credentials` (pgjdbc does not support them either) |
| No database: `jdbc:postgresql://h1:5432,h2:5432`        | per-host URLs `jdbc:postgresql://h1:5432/h1:5432,h2:5432`         | per-host URLs `jdbc:postgresql://h1:5432`                     |
| `buildCommonUrlToPrimary` with URLs without a database  | the last host became the database name                            | `pgUrls contains a connection string without a database name: ...` |
| `buildCommonUrlToPrimary` with an empty set             | `NoSuchElementException`                                          | `pgUrls cannot be empty`                                      |
| `buildCommonUrlToPrimary` with a non-JDBC URL           | a wrong URL                                                       | `pgUrl has invalid format`                                    |

pgjdbc requires a `/` after the hosts, so per-host URLs of a URL without a database still cannot be used to connect.
`JdbcPgConnectionFactory` rejects such a URL, a URL with more than one `/` before the parameters and a URL with a `%` that is not a part of an escape sequence
(write `%25` instead) with `IllegalArgumentException`: previously the first query failed, and the whole URL, including a password, got into the log and the exception.
As in pgjdbc, `#` in a JDBC URL is a part of the database name (`/db#x` is kept in the common URL);
in an R2DBC URL it starts a fragment, which is ignored, as r2dbc-spi does.
IPv6 addresses (`[::1]:5432`) are not supported by either parser.

### Other changes

- `PgHostImpl.ofUrl(...)`, `ConnectionCredentials` and `HighAvailabilityPgConnectionFactory.ofUrl(...)` accept R2DBC URLs as well;
  to connect via R2DBC, use `R2dbcPgConnectionFactory` from `pg-index-health-r2dbc-connection`.
- `PgUrlValidators.pgUrlNotBlankAndValid(...)` is removed: use `PgUrlValidators.jdbcUrlNotBlankAndValid(...)` or
  `PgUrlValidators.r2dbcUrlNotBlankAndValid(...)` when the format of a URL is known, and `PgUrlParser.forUrl(...)` otherwise.
- `JdbcPgConnectionFactory` and `JdbcPgConnection.ofUrl(...)` still accept only JDBC URLs:
  an R2DBC URL fails with `IllegalArgumentException("pgUrl has invalid format")`.
- `extractNameWithPortAndUrlForEachHost(...)` keeps the credentials of an R2DBC URL (`user:password@`) in the URL of each host,
  so that it can be used to connect like the original URL.
- `PgHostImpl.toString()` masks the user name and password given before the host (`r2dbc:postgresql://*****@host:5432/db`).
  Values of the `password` and `sslpassword` URL parameters are masked too (`?password=*****`).
  `PgHostImpl.getPgUrl()` returns the URL unchanged.

### Migration

Update your code only if you call `PgUrlParser` directly:

```java
// Before
import io.github.mfvanek.pg.connection.host.PgUrlParser;

final String url = PgUrlParser.buildCommonUrlToPrimary(firstUrl, secondUrl);
final boolean jdbc = pgUrl.startsWith(PgUrlParser.URL_HEADER);

// After
import io.github.mfvanek.pg.connection.host.JdbcPgUrlParser;

final String url = JdbcPgUrlParser.buildCommonUrlToPrimary(firstUrl, secondUrl);
final boolean jdbc = JdbcPgUrlParser.supports(pgUrl);
```
