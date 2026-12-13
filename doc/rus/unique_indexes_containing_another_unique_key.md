# Проверка наличия уникальных индексов, ключевые колонки которых содержат другой уникальный ключ

Если в таблице уже есть уникальный ключ (первичный ключ, ограничение уникальности или уникальный индекс) по каким-то колонкам,
то любой более широкий набор колонок, включающий их, тоже уникален.
Например, если `id` — первичный ключ, то пара `(id, status)` уникальна в любом случае.
Поэтому уникальный индекс или ограничение уникальности по `(id, status)` или `(status, id)` не даёт никакой дополнительной гарантии.

Обычно такой индекс означает одно из двух:

- **Уникальным сделали не тот набор колонок.** Это реальная дыра в целостности данных.
  Например, автор хотел, чтобы номер заказа был уникален для каждого клиента, но написал `unique (id, order_number)`
  вместо `unique (customer_id, order_number)`. Ограничение никогда не срабатывает, и дубликаты свободно добавляются.
- **Индекс нужен только для поиска,** а признак уникальности добавлен «на всякий случай».
  Он вводит в заблуждение читателей схемы, которые ожидают, что индекс обеспечивает какое-то бизнес-правило.
  Обычный (неуникальный) индекс обслуживает те же запросы.

Порядок колонок для этой проверки не важен: `(status, id)` тоже содержит первичный ключ `(id)`.
Проверка [intersected_indexes](intersected_indexes.md) не сообщает о парах уникальных индексов,
в которых ключевые колонки одного индекса являются начальными колонками другого: решение о них принимает эта проверка.

Подробности в [официальной документации](https://www.postgresql.org/docs/current/indexes-unique.html)
и в [разделе об ограничениях уникальности](https://www.postgresql.org/docs/current/ddl-constraints.html#DDL-CONSTRAINTS-UNIQUE-CONSTRAINTS).

## Какие индексы проверяются

Проверка находит уникальные индексы и ограничения уникальности, ключевые колонки которых строго включают
ключевые колонки первичного ключа или другого уникального индекса на той же таблице.

- Сравниваются только ключевые колонки. Колонки из секции `include` не участвуют в обеспечении уникальности и игнорируются.
- Индексы с одинаковым набором ключевых колонок не попадают в результат.
- Индексы с выражениями или условиями (частичные индексы) и невалидные индексы не проверяются.

Индекс не попадает в результат, если он даёт что-то, чего не даёт содержащийся в нём уникальный ключ:

- на него ссылается внешний ключ (составному внешнему ключу нужен уникальный индекс ровно по его колонкам);
- он является идентификатором реплики (replica identity) таблицы (он нужен для логической репликации);
- он объявлен с `nulls not distinct` (PostgreSQL 15+), а содержащийся в нём ключ — нет:
  он также предотвращает дубликаты в строках со значениями `null`;
- он проверяется немедленно (immediate), а содержащийся в нём ключ — отложенно (deferrable):
  он проверяет уникальность сразу и может использоваться в `insert ... on conflict`, а отложенное ограничение — нет.

Проверка возвращает одну строку на пару: избыточный уникальный индекс и содержащийся в нём уникальный ключ,
каждый со всеми своими ключевыми колонками в исходном порядке.
Если индекс содержит несколько уникальных ключей, он попадает в результат по одному разу для каждого из них.

## SQL запрос

- [unique_indexes_containing_another_unique_key.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/unique_indexes_containing_another_unique_key.sql)

## Тип проверки

- **static** (может выполняться на пустой БД в компонентных\интеграционных тестах)

## Поддержка секционированных таблиц

Поддерживает секционированные таблицы.
Проверка выполняется на самой секционированной таблице (родительской). Индексы на отдельных секциях (потомках) игнорируются.

## Скрипт для воспроизведения

```sql
create schema if not exists demo;

create table if not exists demo.orders
(
    id bigint not null generated always as identity primary key,
    customer_id bigint not null,
    order_number text not null,
    status text not null,
    constraint orders_id_order_number_key unique (id, order_number) -- проверка найдёт это ограничение: id уже уникален
);

-- проверка найдёт этот индекс: порядок колонок не важен
create unique index if not exists orders_status_id_idx on demo.orders (status, id);

-- Обе строки будут добавлены: автор ожидал один номер заказа на клиента, но id делает каждую строку уникальной
insert into demo.orders (customer_id, order_number, status) values (1, 'A-001', 'new');
insert into demo.orders (customer_id, order_number, status) values (1, 'A-001', 'new');

-- Возвращает 2 заказа с одинаковым номером у одного клиента
select * from demo.orders where customer_id = 1 and order_number = 'A-001';

-- Для секционированных таблиц.
-- Проверка найдёт только индекс на родительской таблице; индексы на секциях игнорируются.
create table if not exists demo.payments_partitioned
(
    id bigint not null generated always as identity,
    status text not null,
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at)
) partition by range (created_at);

create table if not exists demo.payments_partitioned_default
    partition of demo.payments_partitioned default;

-- проверка найдёт этот индекс: первичный ключ (id, created_at) уже уникален
create unique index if not exists payments_partitioned_status_id_created_at_idx
    on demo.payments_partitioned (status, id, created_at);
```

## Как исправить

Выберите один из вариантов в зависимости от того, зачем был создан индекс.

Если уникальным сделали не тот набор колонок, найдите уже добавленные дубликаты,
удалите их и пересоздайте ограничение на нужных колонках:

```sql
select customer_id, order_number, count(*)
from demo.orders
group by customer_id, order_number
having count(*) > 1;

-- после удаления дубликатов
alter table demo.orders drop constraint orders_id_order_number_key;

alter table demo.orders add constraint orders_customer_id_order_number_key unique (customer_id, order_number);
```

Если индекс нужен только для поиска, замените его обычным индексом.
Сначала создайте новый индекс, чтобы запросы не остались без индекса:

```sql
create index concurrently if not exists orders_status_id_plain_idx on demo.orders (status, id);

drop index concurrently if exists demo.orders_status_id_idx;

alter index demo.orders_status_id_plain_idx rename to orders_status_id_idx;
```

`create index concurrently` не поддерживается для секционированных таблиц.
Для большой секционированной таблицы создайте родительский индекс с `on only`, конкурентно создайте индексы на секциях
и присоедините их (см. [документацию](https://www.postgresql.org/docs/current/ddl-partitioning.html#DDL-PARTITIONING-DECLARATIVE-MAINTENANCE)).
Для небольшой таблицы просто пересоздайте индекс:

```sql
drop index if exists demo.payments_partitioned_status_id_created_at_idx;

create index if not exists payments_partitioned_status_id_created_at_idx
    on demo.payments_partitioned (status, id, created_at);
```

Если индекс вообще не используется, просто удалите его (см. [unused_indexes](unused_indexes.md)).
