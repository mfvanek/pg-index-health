# Rules for PgUrlParser usage

Applies to: production code in `src/main/java/` of all modules that work with connection URLs
(`pg-index-health-connection`, `pg-index-health-jdbc-connection`, `pg-index-health-r2dbc-connection`, the starters)

## One parser per class (ONE_PG_URL_PARSER_PER_CLASS)

A class must obtain a `PgUrlParser` (`PgUrlParser.forUrl(...)` or any other way of picking a parser) at most once.
Choose the parser once — in the constructor or the static factory method — and compute there everything that needs it.
Never look the parser up again in another method (`toString()`, getters, logging, validation).

- Keep the computed results in fields instead of the parser, e.g. the URL with masked credentials:
  `PgHostImpl` stores `pgUrlMasked`, `ConnectionCredentials` stores `maskedConnectionUrls` (computed by `maskCredentials` in the constructor).
- Such derived fields are not identity fields: exclude them from `equals`/`hashCode` and list them in `withIgnoredFields(...)` of `EqualsVerifier`.
- When all URLs of a class must have the same format, the parser is chosen by one URL and the others are checked with `supports`
  (see `PgConnectionValidators.connectionUrlsNotEmptyAndValid`), not by another `forUrl` call per URL.
- The static utility classes `JdbcPgUrlParser` and `R2dbcPgUrlParser` are used when the URL format is known in advance;
  they do not count as picking a parser, but do not mix them with `PgUrlParser.forUrl` for the same URL in one class.

This rule is not checked by ArchUnit; it is verified in code review.
