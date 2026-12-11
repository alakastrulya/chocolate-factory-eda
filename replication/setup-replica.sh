#!/usr/bin/env bash
# =====================================================================
# Поднимает реплику PostgreSQL на порту 5433 рядом с primary на 5432.
# Это те же шаги, что в гайде преподавателя "Setting up replication
# in macOS", собранные в один скрипт.
#
# Запуск:  bash replication/setup-replica.sh
# Нужны в PATH: psql, pg_basebackup, pg_ctl
#   (Homebrew ставит их сам; для Postgres.app:
#    export PATH="/Applications/Postgres.app/Contents/Versions/latest/bin:$PATH")
# =====================================================================
set -euo pipefail   # остановиться на первой ошибке

PRIMARY_PORT=5432
REPLICA_PORT=5433
REPLICA_DIR="${REPLICA_DIR:-$HOME/postgres_replica}"   # папка данных реплики
DB_USER="${DB_USER:-postgres}"                         # суперпользователь primary
REP_USER=rep_user
REP_PASSWORD=rep_password
SLOT=replica_slot

if [ -e "$REPLICA_DIR" ]; then
  echo "Папка $REPLICA_DIR уже есть. Удали её (bash replication/teardown-replica.sh) или задай REPLICA_DIR."
  exit 1
fi

echo "1) Проверяем primary: wal_level должен быть replica или logical"
psql -h localhost -p "$PRIMARY_PORT" -U "$DB_USER" -d postgres -tAc "SHOW wal_level"

echo "2) Создаём пользователя для репликации (если его ещё нет)"
psql -h localhost -p "$PRIMARY_PORT" -U "$DB_USER" -d postgres -v ON_ERROR_STOP=1 <<SQL
DO \$\$
BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = '$REP_USER') THEN
    CREATE ROLE $REP_USER WITH REPLICATION LOGIN PASSWORD '$REP_PASSWORD';
  END IF;
END
\$\$;
SQL

echo "3) Копируем данные primary в $REPLICA_DIR (pg_basebackup)"
#  -D  куда копировать          -Fp  обычные файлы (plain)
#  -Xs WAL стримится во время копии, чтобы копия была целостной
#  -R  записать настройки подключения к primary и создать standby.signal
#  -C -S  создать на primary слот репликации: primary не удалит WAL,
#         пока реплика его не получила
#  -P  показывать прогресс
PGPASSWORD="$REP_PASSWORD" pg_basebackup -h localhost -p "$PRIMARY_PORT" -U "$REP_USER" \
  -D "$REPLICA_DIR" -Fp -Xs -R -C -S "$SLOT" -P

echo "4) Настраиваем реплику: свой порт и имя"
# (на Linux-сборках postgresql.conf лежит не в папке данных; на Mac он там есть)
[ -f "$REPLICA_DIR/postgresql.conf" ] || touch "$REPLICA_DIR/postgresql.conf"
cat >> "$REPLICA_DIR/postgresql.auto.conf" <<CONF
port = $REPLICA_PORT
cluster_name = 'replica1'
hot_standby = on
CONF

echo "5) Запускаем реплику"
pg_ctl -D "$REPLICA_DIR" -l "$REPLICA_DIR/server.log" start
sleep 2

echo "6) Проверка"
echo "-- на primary (pg_stat_replication):"
psql -h localhost -p "$PRIMARY_PORT" -U "$DB_USER" -d postgres -c \
  "SELECT application_name, state, sync_state, replay_lsn FROM pg_stat_replication"
echo "-- на реплике (pg_is_in_recovery должен быть t):"
psql -h localhost -p "$REPLICA_PORT" -U "$DB_USER" -d postgres -c \
  "SELECT pg_is_in_recovery(), status FROM pg_stat_wal_receiver"
echo "Готово: primary :$PRIMARY_PORT, replica :$REPLICA_PORT"
