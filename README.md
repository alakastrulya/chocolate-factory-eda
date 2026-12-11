# 🍫 Chocolate Factory — data-intensive приложение

Финальный проект по курсу **Data-Intensive Application Development** (high-load systems). Вырос из Task 6 (Event-Driven Architecture): 4 микросервиса на **Spring Boot**, которые общаются асинхронно через **Apache Kafka**, у каждого своя база **PostgreSQL**.

Магазин заказывает партию конфет → склад резервирует ингредиенты по рецепту → производственная линия варит партию → заказ завершается. Если что-то пошло не так, ингредиенты возвращаются на склад (Saga с компенсацией).

![Architecture](docs/architecture.png)

Диаграмма в векторе: [`docs/architecture.svg`](docs/architecture.svg). Она генерируется скриптом `docs/generate-architecture.py` (`python3 docs/generate-architecture.py docs/architecture.svg`). Первая, упрощённая версия из Task 6 — `architecture-diagram-simple.jpg`.

---

## Темы курса → где в коде → как показать

| Тема | Что реализовано | Где смотреть | Демо (Postman / терминал) |
|---|---|---|---|
| **Foundations** (reliability, scalability, maintainability) | 4 независимых сервиса, outbox + повторы + DLT, 3 партиции на топик и 3 потока-потребителя, миграции Flyway вместо ручной схемы | вся структура, `*/config/`, `*/messaging/` | остановить Kafka или сервис — заказ всё равно доходит |
| **Data models & query languages** | реляционная модель (заказы, склад, рецепты), документная внутри PostgreSQL (`candy_catalog` JSONB), агрегатные SQL-отчёты с `FILTER` | `*/db/migration/`, `ReportController`, `CatalogRepository` | папки 8 и 9 |
| **Storage & retrieval** | B-tree индекс `candy_orders(customer_name)`, частичный индекс outbox, GIN по JSONB, `EXPLAIN ANALYZE` на 200 000 строк | `order V3`, `order V2`, `warehouse V6`, `sql/explain-demo.sql` | `psql -U postgres -d orders_db -f sql/explain-demo.sql` |
| **Encoding & evolution** | JSON (Jackson); заголовки `eventId`, `eventType`, `schemaVersion`; `OrderPlaced` v1 → v2 c forward и backward совместимостью; сравнение размера с Avro (99 vs 29 байт) | `*/messaging/OutboxPublisher`, `KafkaRecords`, `warehouse .../event/Events.java`, `NotificationEventListener` | папка 9, `kafka-console-consumer ... --property print.headers=true` |
| **Replication** | streaming-реплика PostgreSQL `:5433`, чтение отчётов с реплики, fallback на primary, read-your-writes через LSN, failover (promote) | `replication/*.sh`, `order .../replication/ReplicaReader` | папка 8 |
| **Partitioning** | Kafka: 3 партиции, ключ `orderId`; PostgreSQL: `stock_movements` RANGE по месяцам, `notifications` HASH по `order_id` | `warehouse V5`, `notification V3`, `KafkaTopicsConfig` | `psql -U postgres -d warehouse_db -f sql/partition-demo.sql` |
| **Transactions** | 4 режима списания на складе (NAIVE / SERIALIZABLE / PESSIMISTIC `FOR UPDATE` / OPTIMISTIC `version`), атомарный `UPDATE ... WHERE`, бизнес-данные + outbox + processed_events в одной транзакции | `WarehouseService`, `IngredientRepository`, `ProductionLineRepository` | папка 6 (*Burst* + *Audit*) |
| **Distributed systems** | частичные отказы (Kafka, сервис, реплика недоступны), повторы, таймауты `send().get(5s)`, at-least-once + идемпотентность, DLT | `OutboxPublisher`, `IdempotencyGuard`, `KafkaErrorConfig` | папка 7 |
| **Consistency & consensus** | eventual consistency между сервисами (Saga), read-your-writes на реплике, порядок событий одного заказа через ключ партиции; консенсус — Kafka KRaft (Raft) | `OrderService.applyEvent` (state machine), `ReplicaReader` | папки 7 и 8 |
| **Event-driven architecture** | 5 событий, 3 producer, 4 consumer, choreography-saga с компенсацией, transactional outbox | `*/kafka/`, `*/messaging/` | папки 1–5, 7 |

## Что будет, если что-то сломается

| Отказ | Что происходит | Механизм |
|---|---|---|
| Kafka недоступна | заказ сохраняется, событие ждёт в `outbox_events` и уходит, когда Kafka вернётся | Transactional Outbox, `max.block.ms` 5 с |
| Сервис упал посреди обработки | offset не закоммичен → после рестарта сообщение придёт снова | at-least-once + `processed_events` (дубль пропускается) |
| Одно и то же событие пришло дважды | обработано один раз | `INSERT ... ON CONFLICT DO NOTHING` по `eventId` |
| Битое сообщение | не блокирует партицию, уходит в `<topic>.DLT` | `DeadLetterPublishingRecoverer` |
| Два заказа за последний фундук одновременно | успешен только тот, на который хватает | `FOR UPDATE` / `version` / SERIALIZABLE |
| Реплика отстаёт или выключена | отчёт читается с primary | проверка LSN + fallback |
| Primary упал | реплику можно сделать новым primary | `replication/promote-replica.sh` (ручной failover) |
| Не хватило мощности линии | заказ `FAILED`, ингредиенты возвращаются | Saga: `production.failed` → компенсация на складе |

---

## Сервисы

| Сервис | Порт | Роль | БД / таблицы | Что делает |
|---|---|---|---|---|
| Order | 8081 | producer + consumer | `orders_db`: candy_orders | принимает заказ (REST), ведёт статус |
| Warehouse | 8082 | producer + consumer | `warehouse_db`: ingredients, recipe_items, reservations | резервирует ингредиенты по рецепту, возвращает их при сбое |
| Production | 8083 | producer + consumer | `production_db`: production_lines, batches | варит партию (~3 с), проверяет мощность линии |
| Notification | 8084 | consumer | `notification_db`: notifications | слушает все события, сохраняет уведомления |

## Топики и события

| Топик | Событие | Producer | Consumers |
|---|---|---|---|
| `order.placed` | OrderPlaced | Order | Warehouse, Notification |
| `ingredients.reserved` | IngredientsReserved | Warehouse | Production, Order, Notification |
| `ingredients.shortage` | IngredientsShortage | Warehouse | Order, Notification |
| `production.completed` | ProductionCompleted | Production | Order, Warehouse, Notification |
| `production.failed` | ProductionFailed | Production | Order, Warehouse, Notification |

События передаются как JSON. Ключ сообщения = `orderId`, поэтому все события одного заказа попадают в одну партицию и читаются по порядку.

Статусы заказа: `PENDING` → `IN_PRODUCTION` → `COMPLETED`, либо `REJECTED` (не хватает ингредиентов), либо `FAILED` (не хватило мощности линии).

---

## Технологии

- **Java 17+, Spring Boot 3**
  - `spring-boot-starter-web` — REST API (встроенный Tomcat, JSON через Jackson)
  - `spring-boot-starter-data-jpa` — JPA + Hibernate: классы `@Entity` = таблицы, `JpaRepository` = готовые save/find
  - `spring-kafka` — `KafkaTemplate.send(...)` (producer) и `@KafkaListener` (consumer)
  - `postgresql` — JDBC-драйвер
- **Apache Kafka** — брокер сообщений (установлен через Homebrew)
- **PostgreSQL** — 4 отдельные базы
- **Postman** — отправка заказов и просмотр данных

Docker не используется: Kafka и PostgreSQL установлены локально.

---

## Структура проекта

```
chocolate-factory-eda/
├── pom.xml                         # агрегатор: открывает 4 модуля одним проектом
├── order-service/
├── warehouse-service/
├── production-service/
├── notification-service/
├── chocolate-factory.postman_collection.json   # готовые запросы для Postman
├── docs/architecture.svg|png          # архитектурная диаграмма (финальная)
├── replication/                     # скрипты реплики PostgreSQL
├── sql/                             # демо EXPLAIN и партиций
└── architecture-diagram-simple.jpg  # первая версия диаграммы (Task 6)
```

Внутри каждого сервиса:

```
src/main/java/com/eda/<service>/
├── <Service>Application.java   # точка запуска (main)
├── web/                        # REST-контроллеры
├── service/                    # бизнес-логика + отправка событий (PRODUCER)
├── config/                     # топики Kafka (3 партиции), обработка ошибок
├── kafka/                      # @KafkaListener (CONSUMER)
├── event/Events.java           # названия топиков + события (record)
├── model/                      # @Entity — таблицы БД
└── repository/                 # JpaRepository — доступ к БД
src/main/resources/application.yml   # порт, БД, Kafka, group-id
src/main/resources/db/migration/     # SQL-схема БД (Flyway): V1__..., V2__...
pom.xml                              # зависимости сервиса
```

---

## Запуск (macOS)

1. Kafka:
   ```bash
   brew services start kafka
   brew services list        # kafka → started
   ```
2. PostgreSQL на порту 5432. В pgAdmin создать 4 базы: `orders_db`, `warehouse_db`, `production_db`, `notification_db`. Таблицы создаст **Flyway** из SQL-файлов `src/main/resources/db/migration/` (у каждого сервиса свои). Если базы остались от прошлой версии (таблицы созданы Hibernate) — удалить и создать 4 базы заново, иначе Flyway откажется работать с непустой схемой.
3. Логин/пароль БД по умолчанию `postgres` / `postgres`. Если другие — в IntelliJ: *Run → Edit Configurations → Environment variables*: `DB_USER=...;DB_PASSWORD=...`.
4. IntelliJ IDEA → *File → Open* → папка проекта. Запустить:
   `OrderServiceApplication`, `WarehouseServiceApplication`, `ProductionServiceApplication`, `NotificationServiceApplication`
   (или все сразу из окна *Services*).
5. Импортировать в Postman `chocolate-factory.postman_collection.json`.

## Начальные данные

- Склад: какао 5000 г, сахар 5000 г, молоко 5000 г, фундук 500 г.
- Рецепты (г на 1 конфету): TRUFFLE = какао 10 + сахар 5 + молоко 5; CARAMEL = сахар 12 + молоко 8; PRALINE = какао 6 + сахар 4 + фундук 10.
- Линии: A (TRUFFLE) 500 шт/день, B (CARAMEL) 200, C (PRALINE) 100.

## Сценарии

`POST http://localhost:8081/api/orders`

| Тело запроса | Результат |
|---|---|
| `{"customerName":"Sweet Shop","candyType":"TRUFFLE","quantity":100}` | **COMPLETED**: какао 5000→4000, линия A 500→400 |
| `{"customerName":"Candy Land","candyType":"PRALINE","quantity":100}` | **REJECTED**: фундука 500 г, нужно 1000 г |
| `{"customerName":"Kids Store","candyType":"CARAMEL","quantity":250}` | **FAILED**: мощность линии B 200 → сахар и молоко возвращаются на склад (компенсация) |

Просмотр данных: `:8081/api/orders`, `:8082/api/ingredients`, `:8082/api/recipes`, `:8082/api/reservations`, `:8083/api/lines`, `:8083/api/batches`, `:8084/api/notifications`.

## Проверка, что Kafka работает

```bash
# список топиков
kafka-topics --bootstrap-server localhost:9092 --list

# сообщения в топике вживую (+ ключ и партиция)
kafka-console-consumer --bootstrap-server localhost:9092 --topic order.placed \
  --property print.key=true --property print.partition=true --from-beginning

# группы подписчиков и их offset / LAG
kafka-consumer-groups --bootstrap-server localhost:9092 --list
kafka-consumer-groups --bootstrap-server localhost:9092 --describe --group production-service-group
```

Демо устойчивости: остановить Production Service → отправить заказ (висит в `IN_PRODUCTION`, LAG = 1) → запустить снова → заказ становится `COMPLETED`.

## Демо гонки: два заказа за последний фундук

Режим списания задаётся в `warehouse-service/src/main/resources/application.yml` → `warehouse.locking-mode`:

| Режим | Как работает | Результат burst-демо (6 × 20 PRALINE, фундука 500 г) |
|---|---|---|
| `NAIVE` | READ COMMITTED, прочитал → посчитал в Java → записал | все 6 зарезервированы (1200 г из 500!), `/api/audit` показывает `difference ≠ 0` — **lost update** |
| `SERIALIZABLE` | тот же код, изоляция SERIALIZABLE | 2 резерва, остальные SHORTAGE; конфликт → PostgreSQL откатывает, Kafka повторяет |
| `PESSIMISTIC` | `SELECT ... FOR UPDATE ORDER BY code` | 2 резерва, остальные ждут блокировку и видят свежий остаток |
| `OPTIMISTIC` | `UPDATE ... WHERE version = ?`, 0 строк → конфликт → повтор | 2 резерва, остальные после повтора видят нехватку |

Порядок: выбрать режим → сбросить данные → запустить сервисы → Postman *6. Race demo* → *Burst* → через ~2 с *Audit*.

## Надёжность событий (этап 2)

- **Transactional Outbox.** Сервисы не вызывают `kafka.send()` из бизнес-кода. Событие пишется в таблицу `outbox_events` в той же транзакции, что и данные, а `OutboxPublisher` раз в 500 мс отправляет неотправленные строки в Kafka (`FOR UPDATE SKIP LOCKED`). `GET :8081|:8082|:8083/api/outbox` — что лежит в ящике.
- **Идемпотентные потребители.** У каждого события есть `eventId` (заголовок Kafka). Потребитель в той же транзакции делает `INSERT INTO processed_events ... ON CONFLICT DO NOTHING`: 0 строк = дубль, пропускаем.
- **Dead letter topics.** 10 повторов с паузой 200 мс или битый JSON → сообщение уходит в `<топик>.DLT`.
- **Мощность линий** списывается атомарным `UPDATE ... WHERE remaining_capacity >= :qty`; Production обрабатывает 3 партии параллельно.

Демо:
1. *Kafka упала*: `brew services stop kafka` → Postman *Place 1 order* → заказ `PENDING`, в `/api/outbox` `pending: 1` → `brew services start kafka` → через несколько секунд заказ идёт дальше.
2. *Дубли*: остановить Notification → `kafka-consumer-groups --bootstrap-server localhost:9092 --group notification-service-group --reset-offsets --to-earliest --all-topics --execute` → запустить → уведомлений столько же, в логе `Duplicate event ... skipped`.
3. *Битое сообщение*: `kafka-console-producer --bootstrap-server localhost:9092 --topic order.placed`, ввести `not json` → `kafka-console-consumer --bootstrap-server localhost:9092 --topic order.placed.DLT --from-beginning --property print.headers=true`.
4. *Мощность линии*: Postman *Burst - 6 x 50 CARAMEL* → 4 партии COMPLETED, 2 FAILED, `remaining_capacity = 0`, ингредиенты двух заказов вернулись на склад.

## Репликация (этап 3)

PostgreSQL primary `:5432` → асинхронная реплика `:5433` (streaming replication, слот `replica_slot`). Скрипты — в папке `replication/`:

```bash
bash replication/setup-replica.sh      # поднять реплику (по гайду преподавателя)
bash replication/teardown-replica.sh   # остановить и удалить реплику + слот
bash replication/promote-replica.sh    # failover: сделать реплику новым primary
```

Order Service пишет в primary, а отчёты (`GET :8081/api/reports/orders-by-candy`, `/orders-by-status`) читает с реплики. Если реплика недоступна — читает с primary. `POST /api/orders` возвращает заголовок `X-Commit-LSN`; отчёт с `?minLsn=<он>` увидит этот заказ гарантированно (read-your-writes). `GET /api/orders/{id}` — всегда с primary.

Демо lag: Postman *8. Replication* → *Pause* → *Place order* → отчёт с реплики заказа не видит, отчёт с `minLsn` видит (`source: primary`) → *Resume* → реплика догнала. `GET /api/replication/status` показывает `bytes_behind`.

## Encoding, партиционирование, индексы, JSONB (этап 4)

- **Версии событий.** У каждого сообщения заголовки `eventId`, `eventType`, `schemaVersion`. `OrderPlaced` v2 получил необязательное поле `priority` (`NORMAL`/`EXPRESS`). Warehouse читает его по схеме v1 и лишнее поле игнорирует (forward compatibility), Notification понимает и v1, и v2 (backward compatibility).
- **Партиционирование.** `warehouse_db.stock_movements` — RANGE по месяцам (`created_at`), `notification_db.notifications` — HASH по `order_id` на 4 части. Демо: `psql -U postgres -d warehouse_db -f sql/partition-demo.sql`.
- **Индексы.** `candy_orders(customer_name)` для `GET /api/orders?customer=...`. Демо с 200 000 заказов и `EXPLAIN ANALYZE` (всё откатывается): `psql -U postgres -d orders_db -f sql/explain-demo.sql`.
- **JSONB.** `warehouse_db.candy_catalog`: атрибуты конфет как JSON-документ + GIN-индекс. `GET :8082/api/catalog?filter={"tags":["premium"]}`.

## Сброс данных

Остановить сервисы, удалить и заново создать 4 базы (pgAdmin или `dropdb`/`createdb`), запустить сервисы — Flyway создаст таблицы и начальные данные.
```bash
for db in orders_db warehouse_db production_db notification_db; do dropdb -U postgres $db; createdb -U postgres $db; done
```

---

## Теория (кратко)

**EDA** — сервисы публикуют события о том, что произошло, а другие подписываются и реагируют сами. Компоненты: producer, event, broker, topic, consumer, handler.

**Событие vs команда** — событие = факт в прошедшем времени (`OrderPlaced`), команда = просьба (`ReserveIngredients`).

**Топик** — именованный поток событий. **Партиция** — упорядоченная часть топика. **Offset** — номер сообщения в партиции; по нему consumer помнит, где остановился. **Consumer group** — у каждого сервиса свой `group-id`, поэтому каждый получает свою копию события.

**Saga** — бизнес-процесс из локальных транзакций в разных сервисах. При сбое шага выполняются компенсирующие действия. Здесь: `production.failed` → Warehouse возвращает ингредиенты (`returnToStock()`). Вид — choreography (без оркестратора).

**Eventual consistency** — данные в сервисах согласуются не мгновенно (пока партия варится, склад уже списал сырьё, а заказ ещё `IN_PRODUCTION`).

**Плюсы:** слабая связанность, расширяемость, устойчивость к падениям, независимое масштабирование.
**Минусы:** сложнее отладка, eventual consistency, дубликаты и порядок событий, больше инфраструктуры.


