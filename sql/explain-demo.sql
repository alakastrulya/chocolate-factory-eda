-- =====================================================================
-- Демо индексов (Storage & Retrieval). Запуск:
--   psql -U postgres -d orders_db -f sql/explain-demo.sql
-- Всё внутри одной транзакции и в конце ROLLBACK: 200 000 тестовых заказов
-- и удаление индекса отменяются, база остаётся как была.
-- (В PostgreSQL даже DROP INDEX можно откатить — DDL транзакционный.)
-- =====================================================================
BEGIN;

-- 200 000 фейковых заказов от 20 000 разных клиентов
INSERT INTO candy_orders (customer_name, candy_type, quantity, status, updated_at)
SELECT 'Shop ' || (g % 20000),
       (ARRAY['TRUFFLE', 'CARAMEL', 'PRALINE'])[1 + g % 3],
       1 + g % 50,
       'COMPLETED',
       now()
  FROM generate_series(1, 200000) AS g;

ANALYZE candy_orders;   -- обновить статистику, чтобы планировщик знал размер таблицы

\echo '===== 1) С ИНДЕКСОМ candy_orders_customer_idx ====='
EXPLAIN ANALYZE SELECT * FROM candy_orders WHERE customer_name = 'Shop 4242';

DROP INDEX candy_orders_customer_idx;

\echo '===== 2) БЕЗ ИНДЕКСА ====='
EXPLAIN ANALYZE SELECT * FROM candy_orders WHERE customer_name = 'Shop 4242';

\echo '===== 3) Агрегат по всей таблице: индекс не поможет, нужно прочитать всё ====='
EXPLAIN ANALYZE SELECT candy_type, count(*) FROM candy_orders GROUP BY candy_type;

ROLLBACK;
