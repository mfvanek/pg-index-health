# Rules for check documentation

Applies to: `doc/eng/` and `doc/rus/`

## File naming and location (DOCUMENTATION_FILES_MUST_MATCH_CHECK_NAME)

Every check must have exactly two documentation files — one in English and one in Russian:

- `doc/eng/<check_name>.md`
- `doc/rus/<check_name>.md`

The file name must match the SQL file name (without the `.sql` extension) and the `Diagnostic` enum entry name (lowercased, underscores preserved).

Use `doc/eng/foreign_keys_with_null_values.md` and `doc/rus/foreign_keys_with_null_values.md` as templates.

## Required sections (DOCUMENTATION_MUST_HAVE_ALL_SECTIONS)

Both language versions must contain these sections in order:

1. Top-level heading — a human-readable description of what the check detects
2. Body — explanation of the problem and why it matters; it may be split into any number of `##` subsections
   (e.g. `## Why you should get rid of duplicated indexes`, `## Which indexes are checked`)
3. `## SQL query` / `## SQL запрос` — a single bullet linking to the SQL file on GitHub:
   `https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/<check_name>.sql`
4. `## Check type` / `## Тип проверки` — see below
5. `## Support for partitioned tables` / `## Поддержка секционированных таблиц` — whether and how
6. `## Reproduction script` / `## Скрипт для воспроизведения` — a fenced `sql` code block (may be left empty initially)
7. `## How to fix` / `## Как исправить` — actionable remediation advice

An extra section describing how the check works may be placed between sections 5 and 6
(precedent: `## How this check works` in `bloated_indexes.md` and `bloated_tables.md`).

The English and Russian files must have the same structure: the same sections in the same order.

## Determining the check type (DOCUMENTATION_CHECK_TYPE_MUST_BE_CORRECT)

The check type in the docs must agree with the check's `Diagnostic` enum entry:

- An entry created with a `StandardCheckInfo` factory (`ofRuntime`, `ofCluster`, `ofBloat`, `ofRemainingPercentage`) is a runtime check:
  the docs list **runtime** only.
- An entry created with the no-arg constructor is a static check: the docs list **static**,
  or both **runtime** and **static** when the problem usually appears only on a live database (see below).

### static

```
- **static** (can be performed on an empty database in component/integration tests)
```

Russian:
```
- **static** (может выполняться на пустой БД в компонентных\интеграционных тестах)
```

A check is **static** when its SQL query relies solely on schema structure stored in `pg_catalog` DDL tables
(`pg_class`, `pg_attribute`, `pg_constraint`, `pg_index`, `pg_namespace`, etc.) and produces correct results
on a freshly created, never-populated database — no VACUUM, ANALYZE, or data loading required.

### runtime

Checks that depend on statistics:

```
- **runtime** (requires accumulated statistics)
```

Russian:
```
- **runtime** (требует накопленной статистики)
```

A check depends on statistics when its SQL query uses values that are only accurate after data has been written
and statistics have been collected. The key signals:

- Uses `relpages` or `reltuples` from `pg_class` — these fields are updated by VACUUM and ANALYZE; on a fresh
  table they may be 0 even when data exists, or remain > 0 after rows are deleted until VACUUM runs.
- Joins against `pg_stat_*` views (`pg_stat_user_tables`, `pg_stat_user_indexes`, `pg_stat_all_indexes`, etc.)
- Results change after VACUUM or ANALYZE is executed
- The SQL comment mentions "accumulated statistics", "requires VACUUM", or references `pg_stat_*`

When in doubt: if the check behavior depends on whether VACUUM has been run, classify it as **runtime**.

Checks that do not use statistics but depend on the current state of a working database (e.g. `sequence_overflow`)
use a wording that explains it:

```
- **runtime** (makes sense to run on a working database instance)
```

Russian:
```
- **runtime** (имеет смысл запускать на работающем инстансе БД)
```

### runtime and static

A static check whose problem usually appears only on a live database (e.g. `invalid_indexes`, `not_valid_constraints`,
`partitioned_tables_without_partitions`) lists both values, **runtime** first. This is correct and must not be reported as a violation:

```
- **runtime** (makes sense to run on a live database instance after applying migrations)
- **static** (can be performed in component/integration tests when migrations include loading of initial data)
```

Russian:
```
- **runtime** (имеет смысл запускать на работающем инстансе БД после выполнения миграций)
- **static** (может выполняться в компонентных\интеграционных тестах при наличии миграций с проливкой начальных данных)
```

The explanation in parentheses may be adapted to the check. In `doc/available_checks.md` such checks are written as `**runtime**/static`.

The opposite is never allowed: a check that depends on statistics must not be labelled **static**.
