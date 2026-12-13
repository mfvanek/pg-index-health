# Проверка наличия пересекающихся индексов в таблицах

## Как появляется пересечение индексов

Составной индекс может применяться в условиях [с любым подмножеством столбцов индекса](https://postgrespro.ru/docs/postgresql/17/indexes-multicolumn).
Например, индекс для столбцов А+В так же эффективен при поиске по столбцу А, как и индекс только по столбцу А.
Нужно только учесть, что в случае составного btree-индекса поиск будет эффективен, когда в условие входят ведущие (левые) столбцы составного индекса.

## Почему нужно избавляться от пересекающихся индексов

При изменении данных обновляется [каждый индекс](https://postgrespro.ru/docs/postgresql/17/btree),
таким образом дубликаты снижают производительность.

## Какие индексы считаются пересекающимися

Индексы на одной таблице с одинаковым методом доступа и одинаковым условием пересекаются, если:
* ключевые столбцы одного индекса являются ведущими ключевыми столбцами другого, и другой индекс содержит все `include`-столбцы первого
  (в качестве ключевых или `include`-столбцов);
* либо у индексов одинаковые ключевые столбцы, и другой индекс включает все `include`-столбцы первого и ещё какие-то.

Ключевые столбцы сравниваются вместе с классами операторов, правилами сортировки (collation) и порядком сортировки:
индекс на `(email text_pattern_ops)` обслуживает запросы `like 'abc%'`, а индекс на `(email, created_at)` — нет.
Столбцы-выражения сравниваются по тексту выражения: индексы на `(lower(last_name))` и `(upper(first_name), last_name)` не пересекаются.
Полностью одинаковые индексы этой проверкой не выводятся: их находит проверка [duplicated_indexes](duplicated_indexes.md).
Невалидные индексы не учитываются: их находит проверка [invalid_indexes](invalid_indexes.md).

## Результат проверки

Проверка возвращает по одной строке на каждую пару пересекающихся индексов вместе с их размерами и ключевыми столбцами.
Первый индекс в паре — избыточный, его можно удалить; второй — индекс, который делает его избыточным:
* обычно избыточным является более короткий индекс (с меньшим числом ключевых или `include`-столбцов);
* если более короткий индекс уникальный (например, первичный ключ), то избыточным является более длинный индекс:
  поиск по ключевым столбцам уникального индекса и так возвращает не более одной строки, а сам уникальный индекс удалить нельзя.

Пара не выводится, если индекс, который пришлось бы удалить, обеспечивает ограничение-исключение (exclusion constraint),
используется внешним ключом или является идентификатором реплики (replica identity) таблицы.
Пара из двух уникальных индексов не выводится, если более длинный индекс даёт гарантию, которой нет у более короткого
(`nulls not distinct` или немедленная проверка рядом с отложенной),
а также если оба индекса без выражений и условий и ключевые столбцы одного являются строгим префиксом ключевых столбцов другого.

## SQL запрос

- [intersected_indexes.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/intersected_indexes.sql)

## Тип проверки

- **static** (может выполняться на пустой БД в компонентных\интеграционных тестах)

## Поддержка секционированных таблиц

Поддерживает секционированные таблицы.
Проверка выполняется на самой секционированной таблице (родительской). Отдельные секции (потомки) игнорируются.

## Скрипт для воспроизведения

```sql
create schema if not exists demo;

-- Для обычных (не секционированных) таблиц

create table if not exists demo.orders(
    id bigint primary key generated always as identity,
    user_id bigint not null,
    shop_id bigint not null,
    status int not null,
    created_at timestamptz not null default current_timestamp
);

create table if not exists demo.order_item(
    id bigint primary key generated always as identity,
    order_id bigint not null references demo.orders (id),
    price decimal(22, 2) not null default 0,
    amount int not null default 0,
    sku varchar(255) not null,
    warehouse_id int
);

create index if not exists idx_order_item_sku on demo.order_item (sku);

create index if not exists idx_order_item_sku_warehouse_id on demo.order_item (sku, warehouse_id);

-- Для секционированных таблиц

create table if not exists demo.orders_partitioned(
    id         bigint not null generated always as identity,
    user_id    bigint      not null,
    shop_id    bigint      not null,
    status     int         not null,
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at)
) partition by range (created_at);

create table if not exists demo.orders_default
    partition of demo.orders_partitioned default;

create table if not exists demo.order_item_partitioned(
    id           bigint generated always as identity,
    order_id     bigint         not null,
    created_at   timestamptz    not null,
    price        decimal(22, 2) not null default 0,
    amount       int            not null default 0,
    sku          varchar(255)   not null,
    warehouse_id int,
    primary key (id, created_at),
    constraint fk_order_item_order_id foreign key (order_id, created_at)
        references demo.orders_partitioned (id, created_at)
) partition by range (created_at);

create index if not exists idx_order_item_partitioned_sku
    on demo.order_item_partitioned (sku, created_at);

create index if not exists idx_order_item_partitioned_sku_warehouse_id
    on demo.order_item_partitioned (sku, created_at, warehouse_id);

create table if not exists demo.order_item_default
    partition of demo.order_item_partitioned default;
```

## Как исправить

Из каждой пары пересекающихся индексов удалите первый (избыточный) индекс.
Обычно это индекс, чьи ключевые столбцы являются ведущим (левым) подмножеством ключевых столбцов другого индекса:
запросы, использовавшие его, эффективно обслуживаются более широким составным индексом.

В скрипте выше индекс `idx_order_item_sku` по столбцу `(sku)` полностью перекрывается индексом `idx_order_item_sku_warehouse_id` по столбцам `(sku, warehouse_id)`, поэтому его можно удалить:

```sql
drop index concurrently if exists demo.idx_order_item_sku;
```

Для обычных таблиц используйте [drop index concurrently](https://postgrespro.ru/docs/postgresql/17/sql-dropindex),
чтобы удаление не блокировало запись в таблицу.

Для секционированных таблиц удаляйте индекс на самой секционированной (родительской) таблице — он каскадно удалится на всех секциях.
Опция `concurrently` для секционированных индексов не поддерживается:

```sql
drop index if exists demo.idx_order_item_partitioned_sku;
```

Перед удалением убедитесь, что оставшийся индекс действительно покрывает все нужные сценарии поиска.
Если избыточный индекс уникальный, то оставшийся индекс тоже уникальный (по подмножеству ключевых столбцов избыточного индекса), поэтому гарантия уникальности сохраняется.
