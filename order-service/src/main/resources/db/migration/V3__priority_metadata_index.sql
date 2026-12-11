-- Версионирование событий: тип и версия схемы едут в заголовках Kafka.
ALTER TABLE outbox_events
    ADD COLUMN event_type     VARCHAR(100) NOT NULL DEFAULT 'unknown',
    ADD COLUMN schema_version INTEGER      NOT NULL DEFAULT 1;

-- Новое поле заказа: срочность. У старых заказов будет NORMAL (DEFAULT).
ALTER TABLE candy_orders
    ADD COLUMN priority VARCHAR(16) NOT NULL DEFAULT 'NORMAL'
        CHECK (priority IN ('NORMAL', 'EXPRESS'));

-- Поиск заказов одного клиента: GET /api/orders?customer=...
-- Без индекса это Seq Scan по всей таблице, с индексом — Index Scan.
CREATE INDEX candy_orders_customer_idx ON candy_orders (customer_name);
