-- Версионирование событий: тип и версия схемы едут в заголовках Kafka.
ALTER TABLE outbox_events
    ADD COLUMN event_type     VARCHAR(100) NOT NULL DEFAULT 'unknown',
    ADD COLUMN schema_version INTEGER      NOT NULL DEFAULT 1;
