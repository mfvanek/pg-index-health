# Check for columns of the boolean type that allow null values

A column of the `boolean` type that is not declared as `not null` can hold three values: `true`, `false` and `null`.
In most cases such a three-state flag is an oversight: the author just forgot to add `not null` (and a default value).

## Why a nullable boolean is a problem

- Conditions like `where not is_active` or `where is_active = false` silently skip rows where the column is `null`,
  because comparing with `null` gives `null`, not `true`.
  To get all "inactive" rows you have to write `where is_active is not true`, which is easy to forget.
- Aggregates and filters such as `count(*) filter (where ...)` may give unexpected results for the same reason:
  `count(*) filter (where is_active) + count(*) filter (where not is_active)` is not equal to `count(*)`.
- In applications such a column is mapped to a nullable wrapper type (e.g. `Boolean` in Java),
  which can lead to a `NullPointerException` on auto-unboxing.
- The meaning of `null` is not defined anywhere: it may mean "unknown", "not set yet" or "not applicable".
  Different parts of the application can interpret it differently.

If a third state is really needed, use an explicit status column (e.g. `text` with a `check` constraint, or a dictionary table)
instead of `null`.

## SQL query

- [columns_with_nullable_boolean.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/columns_with_nullable_boolean.sql)

## Check type

- **static** (can be performed on an empty database in component/integration tests)

## Support for partitioned tables

Supports partitioned tables.
The check is performed on the partitioned table itself (the parent one). Individual sections (descendants) are ignored.

## Reproduction script

```sql
create schema if not exists demo;

create table if not exists demo."bad-users"
(
    id bigint not null generated always as identity primary key,
    "is-active" boolean, -- nullable, the check will report it
    is_blocked boolean null, -- nullable, the check will report it
    is_admin boolean not null default false -- good, the check will not report it
);

insert into demo."bad-users" ("is-active", is_blocked) values (true, false);
insert into demo."bad-users" ("is-active", is_blocked) values (false, null);
insert into demo."bad-users" ("is-active", is_blocked) values (null, null);

-- Returns only 1 row instead of 2: the row with null is silently skipped
select * from demo."bad-users" where not "is-active";

-- Returns 2 rows as expected
select * from demo."bad-users" where "is-active" is not true;

-- For partitioned tables.
-- The check will report only the parent table; partitions are ignored.
create table if not exists demo."bad-users-partitioned"
(
    id bigint not null generated always as identity,
    "is-active" boolean, -- nullable, the check will report it
    is_admin boolean not null default false, -- good, the check will not report it
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at)
) partition by range (created_at);

create table if not exists demo."bad-users-partitioned_default"
    partition of demo."bad-users-partitioned" default;
```

## How to fix

For new tables, declare boolean columns as `not null`, usually with a default value:

```sql
create table demo.good_users
(
    id bigint not null generated always as identity primary key,
    is_active boolean not null default true
);
```

For an existing table, first replace the existing `null` values, then add a default value and the `not null` constraint:

```sql
update demo."bad-users" set "is-active" = false where "is-active" is null;

alter table demo."bad-users"
    alter column "is-active" set default false,
    alter column "is-active" set not null;
```

Keep in mind that `set not null` scans the whole table under an `ACCESS EXCLUSIVE` lock.
For large tables, add a `check` constraint as `not valid` first and validate it separately
(validation holds only a `SHARE UPDATE EXCLUSIVE` lock).
After that, `set not null` uses the validated constraint and skips the table scan:

```sql
alter table demo."bad-users"
    add constraint "bad-users_is-active_not_null" check ("is-active" is not null) not valid;

alter table demo."bad-users"
    validate constraint "bad-users_is-active_not_null";

alter table demo."bad-users"
    alter column "is-active" set not null;

alter table demo."bad-users"
    drop constraint "bad-users_is-active_not_null";
```

If a third state is really needed, replace the boolean column with an explicit status column.
Do not forget to make the necessary changes in the application working with the database.
