# Check for unique indexes whose key columns contain another unique key

If a table already has a unique key (a primary key, a unique constraint or a unique index) on some columns,
then any wider set of columns that includes them is unique as well.
For example, if `id` is the primary key, then the pair `(id, status)` is unique in any case.
So a unique index or a unique constraint on `(id, status)` or `(status, id)` adds no guarantee.

Usually such an index means one of two things:

- **The wrong set of columns was made unique.** This is a real integrity gap.
  For example, the author wanted an order number to be unique for each customer, but wrote `unique (id, order_number)`
  instead of `unique (customer_id, order_number)`. The constraint never fails, and duplicates are inserted freely.
- **The index is needed only for lookups,** and the unique flag was added "just in case".
  It misleads readers of the schema, who expect the index to enforce some business rule.
  A plain (non-unique) index serves the same queries.

The order of columns does not matter for this check: `(status, id)` contains the primary key `(id)` too.
The [intersected_indexes](intersected_indexes.md) check does not report pairs of unique indexes
in which the key columns of one index are a leading prefix of the key columns of the other: this check decides about them.

See details in the [official documentation](https://www.postgresql.org/docs/current/indexes-unique.html)
and in the [section about unique constraints](https://www.postgresql.org/docs/current/ddl-constraints.html#DDL-CONSTRAINTS-UNIQUE-CONSTRAINTS).

## Which indexes are checked

The check finds unique indexes and unique constraints whose key columns are a strict superset
of the key columns of the primary key or another unique index on the same table.

- Only key columns are compared. Columns from the `include` clause are not part of the uniqueness and are ignored.
- Indexes with the same set of key columns are not reported.
- Indexes with expressions or predicates (partial indexes) and invalid indexes are not checked.

The index is not reported when it adds something that the contained unique key does not give:

- it is referenced by a foreign key (a composite foreign key requires a unique index on exactly its columns);
- it is the replica identity of the table (logical replication needs it);
- it is declared as `nulls not distinct` (PostgreSQL 15+), and the contained one is not:
  it also prevents duplicates in rows with `null` values;
- it is immediate, and the contained one is deferrable:
  it checks uniqueness at once and can be used by `insert ... on conflict`, while a deferrable constraint cannot.

The check returns one row per pair: the redundant unique index and the unique key contained in it,
each with all its key columns in their original order.
If an index contains several unique keys, it is reported once for each of them.

## SQL query

- [unique_indexes_containing_another_unique_key.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/unique_indexes_containing_another_unique_key.sql)

## Check type

- **static** (can be performed on an empty database in component/integration tests)

## Support for partitioned tables

Supports partitioned tables.
The check is performed on the partitioned table itself (the parent one). Indexes on individual sections (descendants) are ignored.

## Reproduction script

```sql
create schema if not exists demo;

create table if not exists demo.orders
(
    id bigint not null generated always as identity primary key,
    customer_id bigint not null,
    order_number text not null,
    status text not null,
    constraint orders_id_order_number_key unique (id, order_number) -- the check will report it: id is already unique
);

-- the check will report it: the order of columns does not matter
create unique index if not exists orders_status_id_idx on demo.orders (status, id);

-- Both rows will be inserted: the author expected one order number per customer, but id makes every row unique
insert into demo.orders (customer_id, order_number, status) values (1, 'A-001', 'new');
insert into demo.orders (customer_id, order_number, status) values (1, 'A-001', 'new');

-- Returns 2 orders with the same number for the same customer
select * from demo.orders where customer_id = 1 and order_number = 'A-001';

-- For partitioned tables.
-- The check will report only the index on the parent table; indexes on partitions are ignored.
create table if not exists demo.payments_partitioned
(
    id bigint not null generated always as identity,
    status text not null,
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at)
) partition by range (created_at);

create table if not exists demo.payments_partitioned_default
    partition of demo.payments_partitioned default;

-- the check will report it: the primary key (id, created_at) is already unique
create unique index if not exists payments_partitioned_status_id_created_at_idx
    on demo.payments_partitioned (status, id, created_at);
```

## How to fix

Choose one of the options depending on why the index was created.

If the wrong set of columns was made unique, find the duplicates that have already been inserted,
remove them and recreate the constraint on the intended columns:

```sql
select customer_id, order_number, count(*)
from demo.orders
group by customer_id, order_number
having count(*) > 1;

-- after removing the duplicates
alter table demo.orders drop constraint orders_id_order_number_key;

alter table demo.orders add constraint orders_customer_id_order_number_key unique (customer_id, order_number);
```

If the index is needed only for lookups, replace it with a plain index.
Create the new index first, so that queries are not left without an index:

```sql
create index concurrently if not exists orders_status_id_plain_idx on demo.orders (status, id);

drop index concurrently if exists demo.orders_status_id_idx;

alter index demo.orders_status_id_plain_idx rename to orders_status_id_idx;
```

`create index concurrently` is not supported for partitioned tables.
For a large partitioned table, create the parent index with `on only`, create the indexes on the partitions concurrently
and attach them (see the [documentation](https://www.postgresql.org/docs/current/ddl-partitioning.html#DDL-PARTITIONING-DECLARATIVE-MAINTENANCE)).
For a small one, just recreate the index:

```sql
drop index if exists demo.payments_partitioned_status_id_created_at_idx;

create index if not exists payments_partitioned_status_id_created_at_idx
    on demo.payments_partitioned (status, id, created_at);
```

If the index is not used at all, just drop it (see [unused_indexes](unused_indexes.md)).
