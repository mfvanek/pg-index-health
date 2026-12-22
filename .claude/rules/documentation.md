# Check documentation

Applies to: `doc/eng/` and `doc/rus/`. Templates: `doc/{eng,rus}/foreign_keys_with_null_values.md`.

## DOCUMENTATION_FILES_MUST_MATCH_CHECK_NAME

Each check has `doc/eng/<check_name>.md` and `doc/rus/<check_name>.md`; the name equals the SQL file name and the lowercased `Diagnostic` entry.

## DOCUMENTATION_MUST_HAVE_ALL_SECTIONS

Both languages, same sections in the same order:
1. Heading — what the check detects.
2. Body — the problem and why it matters (any `##` subsections).
3. `## SQL query` / `## SQL запрос` — one bullet `https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/<check_name>.sql`.
4. `## Check type` / `## Тип проверки`.
5. `## Support for partitioned tables` / `## Поддержка секционированных таблиц`.
6. `## Reproduction script` / `## Скрипт для воспроизведения` — a `sql` code block (may be empty).
7. `## How to fix` / `## Как исправить`.

An optional section on how the check works may go between 5 and 6 (e.g. `## How this check works` in `bloated_indexes.md`).

## DOCUMENTATION_CHECK_TYPE_MUST_BE_CORRECT

The type must match the `Diagnostic` entry: a `StandardCheckInfo` factory (`ofRuntime`, `ofCluster`) — **runtime** only;
the no-arg constructor — **static**, or **runtime** and **static** (runtime first) when the problem usually appears only on a live database
(e.g. `invalid_indexes`, `not_valid_constraints`); that is not a violation. A check that depends on statistics is never **static**.

A check depends on statistics if its SQL uses `relpages`/`reltuples`, joins `pg_stat_*` views or its result changes after VACUUM/ANALYZE;
a check that relies only on `pg_catalog` DDL tables (`pg_class`, `pg_attribute`, `pg_constraint`, `pg_index`, ...) is static. When in doubt — runtime.

Wording (the text in parentheses may be adapted):
- `- **static** (can be performed on an empty database in component/integration tests)` /
  `- **static** (может выполняться на пустой БД в компонентных\интеграционных тестах)`
- statistics: `- **runtime** (requires accumulated statistics)` / `- **runtime** (требует накопленной статистики)`
- live state without statistics (e.g. `sequence_overflow`): `- **runtime** (makes sense to run on a working database instance)` /
  `- **runtime** (имеет смысл запускать на работающем инстансе БД)`
- both:
  `- **runtime** (makes sense to run on a live database instance after applying migrations)` +
  `- **static** (can be performed in component/integration tests when migrations include loading of initial data)` /
  `- **runtime** (имеет смысл запускать на работающем инстансе БД после выполнения миграций)` +
  `- **static** (может выполняться в компонентных\интеграционных тестах при наличии миграций с проливкой начальных данных)`;
  in `doc/available_checks.md` written as `**runtime**/static`.
