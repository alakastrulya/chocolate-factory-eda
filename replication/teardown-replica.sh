#!/usr/bin/env bash
# Останавливает реплику, удаляет её папку и слот репликации на primary.
set -uo pipefail
REPLICA_DIR="${REPLICA_DIR:-$HOME/postgres_replica}"
DB_USER="${DB_USER:-postgres}"

pg_ctl -D "$REPLICA_DIR" stop -m fast 2>/dev/null
rm -rf "$REPLICA_DIR"
# Слот обязательно удалить: иначе primary будет вечно копить WAL для реплики, которой нет.
psql -h localhost -p 5432 -U "$DB_USER" -d postgres -c \
  "SELECT pg_drop_replication_slot('replica_slot') FROM pg_replication_slots WHERE slot_name = 'replica_slot'"
echo "Реплика удалена"
