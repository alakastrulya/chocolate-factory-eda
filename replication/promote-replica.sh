#!/usr/bin/env bash
# Failover вручную: превращает реплику в новый primary.
# Используй, когда старый primary (5432) упал и не поднимается.
set -euo pipefail
DB_USER="${DB_USER:-postgres}"
psql -h localhost -p 5433 -U "$DB_USER" -d postgres -c "SELECT pg_promote()"
psql -h localhost -p 5433 -U "$DB_USER" -d postgres -tAc "SELECT 'in recovery: ' || pg_is_in_recovery()"
echo "Реплика стала primary на :5433."
echo "Теперь запусти сервисы с DB_URL на порт 5433, например:"
echo "  DB_URL=jdbc:postgresql://localhost:5433/orders_db"
