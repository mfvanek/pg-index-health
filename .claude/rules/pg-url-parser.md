# PgUrlParser usage

Applies to production code that works with connection URLs (`-connection`, `-jdbc-connection`, `-r2dbc-connection`, the starters). Checked in code review.

## ONE_PG_URL_PARSER_PER_CLASS

- A class picks a `PgUrlParser` (`PgUrlParser.forUrl(...)`) at most once — in the constructor or factory method — and stores the derived results
  in fields (e.g. `PgHostImpl.pgUrlMasked`, `ConnectionCredentials.maskedConnectionUrls`), never the parser; no lookups in `toString()`, getters, logging.
- Derived fields are not identity fields: exclude them from `equals`/`hashCode` and list them in `withIgnoredFields(...)`.
- URLs that must share a format: pick the parser by one URL, check the others with `supports` (see `PgConnectionValidators.connectionUrlsNotEmptyAndValid`).
- `JdbcPgUrlParser`/`R2dbcPgUrlParser` (static utilities for a known format) do not count, but do not mix them with `forUrl` for the same URL in one class.
