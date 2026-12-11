-- =====================================================================
-- Демо партиционирования. Запуск:
--   psql -U postgres -d warehouse_db     -f sql/partition-demo.sql
-- (вторая часть — про notifications — в конце файла, для notification_db)
-- Всё в транзакции с ROLLBACK: тестовые строки не остаются.
-- =====================================================================
BEGIN;

-- Строки за разные месяцы: каждая сама попадёт в свою партицию
INSERT INTO stock_movements (ingredient_code, order_id, delta_grams, reason, created_at) VALUES
    ('COCOA', 9001, -60, 'RESERVE', '2026-12-20'),
    ('COCOA', 9002, -60, 'RESERVE', '2027-01-15'),
    ('SUGAR', 9003, -40, 'RESERVE', '2027-02-10'),
    ('MILK',  9004, -40, 'RESERVE', '2030-05-05');   -- вне диапазонов -> DEFAULT

\echo '===== В какой партиции лежит каждая строка (tableoid = физическая таблица) ====='
SELECT tableoid::regclass AS partition, order_id, created_at::date
  FROM stock_movements WHERE order_id >= 9001 ORDER BY created_at;

\echo '===== Partition pruning: запрос за январь читает ТОЛЬКО январскую партицию ====='
EXPLAIN SELECT * FROM stock_movements
 WHERE created_at >= '2027-01-01' AND created_at < '2027-02-01';

\echo '===== Без условия по created_at читаются все партиции ====='
EXPLAIN SELECT * FROM stock_movements WHERE order_id = 9002;

ROLLBACK;

-- ---------------------------------------------------------------------
-- Архивирование старого месяца (НЕ выполнять на демо, только показать):
--   ALTER TABLE stock_movements DETACH PARTITION stock_movements_2026_12;
--   -- теперь это обычная таблица: её можно выгрузить (pg_dump) и удалить.
-- Новый месяц:
--   CREATE TABLE stock_movements_2027_04 PARTITION OF stock_movements
--       FOR VALUES FROM ('2027-04-01') TO ('2027-05-01');
-- ---------------------------------------------------------------------

-- ===== Для notification_db (hash-партиции) =====
--   psql -U postgres -d notification_db -c "SELECT tableoid::regclass AS partition, count(*) FROM notifications GROUP BY 1 ORDER BY 1"
--   psql -U postgres -d notification_db -c "EXPLAIN SELECT * FROM notifications WHERE order_id = 5"
