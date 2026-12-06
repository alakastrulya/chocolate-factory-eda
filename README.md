# 🍫 Chocolate Factory — Event-Driven Architecture

Учебный проект (Task 6): система из 4 микросервисов на **Spring Boot**, которые общаются асинхронно через **Apache Kafka**. У каждого сервиса своя база **PostgreSQL**.

Магазин заказывает партию конфет → склад резервирует ингредиенты по рецепту → производственная линия варит партию → заказ завершается. Если что-то пошло не так, ингредиенты возвращаются на склад (Saga с компенсацией).

![Architecture](architecture-diagram-simple.jpg)

---

## Соответствие требованиям задания

| Требование | Как выполнено |
|---|---|
| ≥ 4 независимых сервиса | Order, Warehouse, Production, Notification |
| У каждого своя БД | `orders_db`, `warehouse_db`, `production_db`, `notification_db` |
| Kafka как брокер | Apache Kafka (локально, `localhost:9092`) |
| ≥ 2 producer | **3**: Order, Warehouse, Production |
| ≥ 3 consumer | **4**: Order, Warehouse, Production, Notification |
| ≥ 2 бизнес-события | **5**: OrderPlaced, IngredientsReserved, IngredientsShortage, ProductionCompleted, ProductionFailed |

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
chocolate-factory/
├── pom.xml                         # агрегатор: открывает 4 модуля одним проектом
├── order-service/
├── warehouse-service/
├── production-service/
├── notification-service/
├── chocolate-factory.postman_collection.json   # готовые запросы для Postman
└── architecture-diagram-simple.jpg
```

Внутри каждого сервиса:

```
src/main/java/com/eda/<service>/
├── <Service>Application.java   # точка запуска (main)
├── web/                        # REST-контроллеры
├── service/                    # бизнес-логика + отправка событий (PRODUCER) + DataSeeder
├── kafka/                      # @KafkaListener (CONSUMER)
├── event/Events.java           # названия топиков + события (record)
├── model/                      # @Entity — таблицы БД
└── repository/                 # JpaRepository — доступ к БД
src/main/resources/application.yml   # порт, БД, Kafka, group-id
pom.xml                              # зависимости сервиса
```

---

## Запуск (macOS)

1. Kafka:
   ```bash
   brew services start kafka
   brew services list        # kafka → started
   ```
2. PostgreSQL на порту 5432. В pgAdmin создать 4 базы: `orders_db`, `warehouse_db`, `production_db`, `notification_db`. Таблицы Spring создаст сам (`ddl-auto: update`).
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

## Сброс данных

Вариант 1: остановить сервисы, удалить и заново создать 4 базы в pgAdmin, запустить сервисы.

Вариант 2 (без пересоздания), Query Tool:
```sql
-- warehouse_db
UPDATE ingredients SET stock_grams = 5000 WHERE code IN ('COCOA', 'SUGAR', 'MILK');
UPDATE ingredients SET stock_grams = 500  WHERE code = 'HAZELNUT';
-- production_db
UPDATE production_lines SET remaining_capacity = daily_capacity;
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

**Что можно улучшить:** идемпотентность по `eventId`, transactional outbox против dual-write, dead-letter queue, миграции Flyway вместо `ddl-auto`.
