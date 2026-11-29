# Check for partitioned tables without partitions

A partitioned table does not store any data itself: every row is routed to one of its partitions.
If a partitioned table has no partitions at all, any insert into it fails with the error

```
ERROR: no partition of relation "orders" found for row
```

This usually happens when a migration creates the parent table, but the partitions were supposed
to be created by an external process (pg_partman, a cron job, application code)
that didn't run or wasn't configured in this environment.
Such a problem is easy to miss: reads from an empty partitioned table work fine and just return no rows,
so the error shows up only on the first write.

With sub-partitioning, an intermediate partition is itself a partitioned table.
If it has no partitions of its own, inserts fail only for the part of the partition key range that this partition covers
(e.g. only for a particular quarter), which makes the problem even harder to notice.

See also https://www.postgresql.org/docs/current/ddl-partitioning.html

## SQL query

- [partitioned_tables_without_partitions.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/partitioned_tables_without_partitions.sql)

## Check type

- **runtime** (makes sense to run on a live database instance: partitions are often created dynamically, so the problem may appear long after the migrations are applied)
- **static** (can be performed in component/integration tests to verify the correctness of migrations)

## Support for partitioned tables

Supports partitioned tables.
The check is performed on every partitioned table, including intermediate levels of a multi-level partition hierarchy (sub-partitions).
Each level is checked independently: only the deepest empty partitioned table is reported,
its ancestors are not reported because each of them has a child.
A partition can be located in a different schema than its parent; each table is reported in its own schema.

## Reproduction script

```sql
create schema if not exists demo;

-- Partitioned table without any partitions: the check will report it
create table if not exists demo."EmptyPartitioned"
(
    id bigint not null generated always as identity,
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at)
) partition by range (created_at);

-- ERROR: no partition of relation "EmptyPartitioned" found for row
insert into demo."EmptyPartitioned" default values;

-- Multi-level hierarchy:
-- orders (p) -> orders_2026 (p) -> orders_2026_q1 (p) -> orders_2026_01 (r)
--                               -> orders_2026_q2 (p)  <- the check will report it
--            -> orders_2027 (p)                         <- the check will report it
create table if not exists demo.orders
(
    id bigint not null generated always as identity,
    created_at timestamptz not null,
    primary key (id, created_at)
) partition by range (created_at);

create table if not exists demo.orders_2026
    partition of demo.orders
    for values from ('2026-01-01') to ('2027-01-01')
    partition by range (created_at);

create table if not exists demo.orders_2026_q1
    partition of demo.orders_2026
    for values from ('2026-01-01') to ('2026-04-01')
    partition by range (created_at);

create table if not exists demo.orders_2026_01
    partition of demo.orders_2026_q1
    for values from ('2026-01-01') to ('2026-02-01');

create table if not exists demo.orders_2026_q2
    partition of demo.orders_2026
    for values from ('2026-04-01') to ('2026-07-01')
    partition by range (created_at);

create table if not exists demo.orders_2027
    partition of demo.orders
    for values from ('2027-01-01') to ('2028-01-01')
    partition by range (created_at);

-- Works: the row is routed to orders_2026_01
insert into demo.orders (created_at) values ('2026-01-15');

-- ERROR: no partition of relation "orders_2026_q2" found for row
insert into demo.orders (created_at) values ('2026-05-15');
```

## How to fix

Create the missing partitions:

```sql
create table if not exists demo."EmptyPartitioned_2026"
    partition of demo."EmptyPartitioned"
    for values from ('2026-01-01') to ('2027-01-01');

create table if not exists demo.orders_2026_04
    partition of demo.orders_2026_q2
    for values from ('2026-04-01') to ('2026-05-01');
```

or a default partition that accepts all rows that don't match any other partition:

```sql
create table if not exists demo."EmptyPartitioned_default"
    partition of demo."EmptyPartitioned" default;
```

Keep in mind that a default partition only hides the problem of missing partitions.
Moreover, when a new partition is created later, PostgreSQL has to scan the default partition
to make sure it contains no rows that belong to the new partition, and fails if it finds any.

If the partitions are supposed to be created automatically, check the process responsible for it:

- [pg_partman](https://github.com/pgpartman/pg_partman): the table must be registered via `partman.create_parent()`,
  and `partman.run_maintenance()` (or the background worker) must be scheduled and running in this environment;
- the cron job or the scheduler that creates partitions in advance;
- the application code or the migrations that should create the partitions.

If the partitioned table is not used anymore, drop it.
