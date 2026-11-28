# Check for primary keys with generated values of the smallint/integer type

A single-column primary key whose values are generated automatically
(an identity column, `serial`/`smallserial`, or a default value taken from a sequence via `nextval`)
should use the `bigint` type instead of `smallint` or `integer`.

## Why an auto-generated primary key should be bigint

- The range of `integer` is limited to 2,147,483,647 values, and `smallint` to only 32,767.
  When the range is exhausted, inserts into the table stop working, and the application goes down.
- Migrating a large table to `bigint` requires a full table rewrite under an `ACCESS EXCLUSIVE` lock
  and changing the type of every column in the foreign keys that reference this table.
- The [sequence_overflow](sequence_overflow.md) check fires only when a sequence is already close to its limit,
  while this check detects the problem at design time, when the fix costs nothing.
- Due to [tuple alignment](https://www.postgresql.org/docs/current/storage-page-layout.html#STORAGE-TUPLE-LAYOUT),
  using `integer` instead of `bigint` often saves no space at all.

Primary keys without generated values (e.g. small dictionaries with manually assigned ids) are ignored.
Composite primary keys are ignored as well.

Primary keys of the `serial`/`smallserial` types are additionally reported by the
[primary_keys_with_serial_types](primary_keys_with_serial_types.md) check — it is a different problem.

See also [prefer-bigint-over-int](https://squawkhq.com/docs/prefer-bigint-over-int)
and [prefer-bigint-over-smallint](https://squawkhq.com/docs/prefer-bigint-over-smallint).

## SQL query

- [primary_keys_with_integer_type.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/primary_keys_with_integer_type.sql)

## Check type

- **static** (can be performed on an empty database in component/integration tests)

## Support for partitioned tables

Supports partitioned tables.
The check is performed on the partitioned table itself (the parent one). Individual sections (descendants) are ignored.

## Reproduction script

```sql
create schema if not exists demo;

-- Bad: integer identity primary key — the check will report it.
create table if not exists demo.bad_orders (
    id integer not null generated always as identity primary key,
    name text not null
);

-- Bad: smallserial primary key — the check will report it.
create table if not exists demo.bad_statuses (
    id smallserial not null primary key,
    name text not null
);

-- Bad: integer primary key with a default value from a separately created sequence — the check will report it.
create sequence if not exists demo.bad_payments_seq;
create table if not exists demo.bad_payments (
    id integer not null primary key default nextval('demo.bad_payments_seq'),
    amount numeric(19, 2) not null
);

-- Good: bigint identity primary key — the check will not report it.
create table if not exists demo.good_orders (
    id bigint not null generated always as identity primary key,
    name text not null
);

-- Good: a dictionary with manually assigned ids — the check will not report it.
create table if not exists demo.currencies (
    id smallint not null primary key,
    code char(3) not null
);

-- A partitioned table with an integer identity primary key.
-- The check will report only the parent table; partitions are ignored.
create table if not exists demo.bad_events (
    id integer not null generated always as identity primary key,
    payload text
) partition by hash (id);

create table if not exists demo.bad_events_p0
    partition of demo.bad_events for values with (modulus 2, remainder 0);
create table if not exists demo.bad_events_p1
    partition of demo.bad_events for values with (modulus 2, remainder 1);
```

## How to fix

For new tables, always declare auto-generated primary keys as `bigint`:

```sql
create table demo.good_orders (
    id bigint not null generated always as identity primary key,
    name text not null
);
```

For an existing table, change the column type to `bigint`.
Keep in mind that this rewrites the whole table and holds an `ACCESS EXCLUSIVE` lock for the duration,
so for large tables plan a maintenance window or use an online migration
(add a new `bigint` column, backfill it in batches, then swap the columns).

```sql
-- For an identity column, the type of the underlying sequence is changed automatically
alter table demo.bad_orders
    alter column id type bigint;

-- For a serial/smallserial column, the sequence is created with the column type (as integer/as smallint)
-- and has to be changed separately, otherwise it will still be limited by the old type
alter table demo.bad_statuses
    alter column id type bigint;
alter sequence demo.bad_statuses_id_seq as bigint;

-- A sequence created by create sequence without an explicit type is already bigint,
-- so changing the column type is enough
alter table demo.bad_payments
    alter column id type bigint;
```

The sequence name for a column can be determined via `pg_get_serial_sequence('demo.bad_statuses', 'id')`.

Do not forget to change the type of all foreign key columns that reference the migrated primary key.
