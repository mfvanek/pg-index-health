# Check for unique indexes with nullable columns that do not prevent duplicates

A unique index (or a unique constraint, which is always backed by a unique index) guarantees uniqueness
only for rows in which all key columns are not `null`.
In PostgreSQL `null` is not equal to another `null`, so by default rows with `null` in any key column
are considered distinct, and any number of them can be inserted.

A typical example is soft deletion:

```sql
alter table demo.users add constraint users_email_deleted_at_key unique (email, deleted_at);
```

The author expects only one active user per email.
But all active users have `deleted_at = null`, so the constraint allows two active users with the same email.
The constraint does not protect anything exactly where protection is needed.

The same applies to a unique index on a single nullable column: it allows any number of rows with `null`.
Sometimes this is intended (an optional value that must be unique when present), but in this case
it is better to state the intent explicitly with a partial index (see [How to fix](#how-to-fix)).

See details in the [official documentation](https://www.postgresql.org/docs/current/indexes-unique.html)
and in the [section about unique constraints](https://www.postgresql.org/docs/current/ddl-constraints.html#DDL-CONSTRAINTS-UNIQUE-CONSTRAINTS).

## Which indexes are checked

The check finds unique indexes and unique constraints that have at least one nullable key column.

- Primary keys are ignored: their columns are always `not null`.
- Indexes declared with `nulls not distinct` (PostgreSQL 15+) are ignored.
- Only key columns are taken into account. Columns from the `include` clause are not part of the uniqueness and are ignored.
- Expressions (e.g. `lower(email)`) are not checked.
- In a partial index, a nullable column referenced in the predicate is ignored,
  since such a predicate usually excludes `null` values (e.g. `where external_id is not null`).

All key columns of the reported index are returned in their original order along with their nullability,
so you can see which of them allow `null`.

## SQL query

- [unique_indexes_with_nullable_columns.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/unique_indexes_with_nullable_columns.sql)

## Check type

- **static** (can be performed on an empty database in component/integration tests)

## Support for partitioned tables

Supports partitioned tables.
The check is performed on the partitioned table itself (the parent one). Indexes on individual sections (descendants) are ignored.

## Reproduction script

```sql
create schema if not exists demo;

create table if not exists demo.users
(
    id bigint not null generated always as identity primary key,
    email text not null,
    external_id text, -- nullable
    deleted_at timestamptz, -- nullable
    constraint users_email_deleted_at_key unique (email, deleted_at) -- the check will report it
);

-- the check will report it: any number of rows with external_id = null are allowed
create unique index if not exists users_external_id_idx on demo.users (external_id);

-- Both rows will be inserted: null is not equal to null, so the constraint does not see a duplicate
insert into demo.users (email) values ('john@example.com');
insert into demo.users (email) values ('john@example.com');

-- Returns 2 active users with the same email
select * from demo.users where email = 'john@example.com' and deleted_at is null;

-- For partitioned tables.
-- The check will report only the index on the parent table; indexes on partitions are ignored.
create table if not exists demo.orders_partitioned
(
    id bigint not null generated always as identity,
    order_number text, -- nullable
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at),
    constraint orders_partitioned_order_number_created_at_key unique (order_number, created_at) -- the check will report it
) partition by range (created_at);

create table if not exists demo.orders_partitioned_default
    partition of demo.orders_partitioned default;
```

## How to fix

Choose one of the options depending on the meaning of the nullable column.

If the column must always have a value, declare it as `not null`:

```sql
update demo.orders_partitioned set order_number = 'unknown-' || id where order_number is null;

alter table demo.orders_partitioned alter column order_number set not null;
```

Keep in mind that `set not null` scans the whole table under an `ACCESS EXCLUSIVE` lock.
For large tables, add a `check` constraint as `not valid` first and validate it separately
(see [columns_with_nullable_boolean](columns_with_nullable_boolean.md#how-to-fix) for details).

If `null` values must be treated as equal, declare the index with `nulls not distinct` (PostgreSQL 15+):

```sql
alter table demo.users drop constraint users_email_deleted_at_key;

alter table demo.users
    add constraint users_email_deleted_at_key unique nulls not distinct (email, deleted_at);
```

If uniqueness is required only for some rows, use a partial unique index.
For soft deletion, it usually means "the email is unique among active users":

```sql
alter table demo.users drop constraint users_email_deleted_at_key;

create unique index if not exists users_email_active_idx on demo.users (email) where deleted_at is null;
```

For an optional value that must be unique when present, exclude `null` values explicitly.
Such an index makes the intent clear and also takes up less disk space because it does not store `null` values:

```sql
drop index if exists demo.users_external_id_idx;

create unique index if not exists users_external_id_idx on demo.users (external_id) where external_id is not null;
```

Before creating a stricter index on an existing table, find and remove the duplicates that have already been inserted.
