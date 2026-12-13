## Breaking Changes — `DuplicatedIndexes` holds a pair of indexes with columns

### What changed

The `duplicated_indexes` and `intersected_indexes` checks now return one row per pair of indexes,
and `DuplicatedIndexes` keeps the indexes in the order given by the query:

- the first index is the one that can be dropped, the second one is the index that makes it redundant;
- each index carries its key columns (`IndexWithColumns`);
- a group of three or more identical indexes is returned as several pairs (3 indexes → 3 objects) instead of one object;
- indexes are no longer sorted by name, so `getIndexes()` and `getName()` follow the pair order.
  `equals`, `hashCode` and `compareTo` take the order into account.

API changes:

| Removed                                                    | Replacement                                                                       |
|------------------------------------------------------------|-----------------------------------------------------------------------------------|
| `DuplicatedIndexes.of(Collection<Index>)`                  | `DuplicatedIndexes.of(List<IndexWithColumns>)`                                    |
| `DuplicatedIndexes.of(Index, Index, Index...)`             | `DuplicatedIndexes.of(IndexWithColumns, IndexWithColumns, IndexWithColumns...)`   |
| `DuplicatedIndexes.getIndexNames()`                        | `getIndexes()` and `IndexWithColumns.getIndexName()`, or `getName()`              |
| `DuplicatedIndexes.of(String, String)`                     | none: the packed string format is no longer returned by the SQL queries           |
| `DuplicatedIndexesParser.parseAsIndexNameAndSize(String)`  | none: the packed string format is no longer returned by the SQL queries           |

`DuplicatedIndexes.getIndexes()` now returns `List<IndexWithColumns>` instead of `List<Index>`.
Use `IndexWithColumns.toIndex()` if you need an `Index`.
`IndexesAware.getIndexes()` now returns `List<? extends IndexNameAware>`, so implementations may return any index type
(both `Index` and `IndexWithColumns` are `IndexNameAware`).

New method: `IndexWithColumnsExtractor.withPrefix(String)` reads `<prefix>_index_name`, `<prefix>_index_size` and `<prefix>_index_columns`.

The JSON form of `DuplicatedIndexes` (Jackson 2 and Jackson 3 modules) changed: each element of `indexes`
is now serialized as `IndexWithColumns`:

```json
{"tableName":"t","totalSize":303,"indexes":[
  {"index":{"tableName":"t","indexName":"i2","indexSizeInBytes":202},"columns":[{"tableName":"t","columnName":"c1","notNull":true,"columnType":"bigint"}]},
  {"index":{"tableName":"t","indexName":"i1","indexSizeInBytes":101},"columns":[{"tableName":"t","columnName":"c1","notNull":true,"columnType":"bigint"}]}
]}
```

JSON written by previous versions cannot be read anymore.

The result set columns of the SQL queries changed too. If you read them directly, use
`table_name`, `index_name`, `index_size`, `columns`, `<prefix>_index_name`, `<prefix>_index_size`, `<prefix>_index_columns`,
where the prefix is `duplicate` for `duplicated_indexes` and `intersected` for `intersected_indexes`.

### Migration

```java
// Before
DuplicatedIndexes.of(
    Index.of(ctx, "clients", "i_clients_last_first"),
    Index.of(ctx, "clients", "i_clients_last_name"));

// After: the redundant index goes first
DuplicatedIndexes.of(
    IndexWithColumns.ofVarchar(ctx, "clients", "i_clients_last_name", "last_name"),
    IndexWithColumns.of(ctx, "clients", "i_clients_last_first",
        Column.ofVarchar(ctx, "clients", "last_name"),
        Column.ofVarchar(ctx, "clients", "first_name")));
```

If your code relied on the indexes being sorted by name, sort them yourself or use the first index as the one to drop.
