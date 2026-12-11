package com.eda.orderservice.replication;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Чтение с реплики PostgreSQL (порт 5433).
 *
 * Запись всегда идёт в primary (через JPA, как раньше). Сюда отправляются
 * только тяжёлые запросы на чтение — отчёты, — чтобы разгрузить primary.
 *
 * Два правила:
 * 1) Реплика недоступна -> читаем с primary (доступность важнее разгрузки).
 * 2) Клиент передал minLsn («я только что записал вот до этой точки журнала»),
 *    а реплика ещё не догнала -> читаем с primary (read-your-writes).
 */
@Component
public class ReplicaReader {

    private static final Logger log = LoggerFactory.getLogger(ReplicaReader.class);

    /**
     * Догнала ли реплика точку журнала (LSN) клиента.
     * pg_last_wal_replay_lsn() — до какой точки реплика применила WAL.
     * Если сервер уже не реплика (его повысили до primary), считаем, что догнал.
     */
    private static final String CAUGHT_UP_SQL = """
            SELECT CASE WHEN pg_is_in_recovery()
                        THEN pg_last_wal_replay_lsn() >= CAST(? AS pg_lsn)
                        ELSE true END
            """;

    private final JdbcTemplate primary;
    private final HikariDataSource replicaDataSource;
    private final JdbcTemplate replica;
    private final boolean enabled;

    public ReplicaReader(JdbcTemplate primary,
                         @Value("${replica.enabled:true}") boolean enabled,
                         @Value("${replica.url}") String url,
                         @Value("${replica.username}") String username,
                         @Value("${replica.password}") String password) {
        this.primary = primary;
        this.enabled = enabled;

        HikariConfig config = new HikariConfig();
        config.setPoolName("replica-pool");
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(3);
        config.setConnectionTimeout(2000);        // ждать соединения не больше 2 с
        config.setInitializationFailTimeout(-1);  // сервис стартует, даже если реплики нет
        config.setReadOnly(true);                 // с реплики только читаем

        this.replicaDataSource = new HikariDataSource(config);
        this.replica = new JdbcTemplate(replicaDataSource);
    }

    /** Выполнить SELECT на реплике, а если нельзя — на primary. */
    public ReadResult query(String sql, String minLsn) {
        if (!enabled) {
            return new ReadResult("primary", "replica disabled in config", primary.queryForList(sql));
        }
        try {
            if (minLsn != null && !minLsn.isBlank()) {
                Boolean caughtUp = replica.queryForObject(CAUGHT_UP_SQL, Boolean.class, minLsn);
                if (!Boolean.TRUE.equals(caughtUp)) {
                    return new ReadResult("primary",
                            "replica has not replayed LSN " + minLsn + " yet (read-your-writes)",
                            primary.queryForList(sql));
                }
            }
            return new ReadResult("replica", null, replica.queryForList(sql));
        } catch (DataAccessException e) {
            log.warn("Replica unavailable, reading from primary: {}", e.getMostSpecificCause().getMessage());
            return new ReadResult("primary", "replica unavailable: " + e.getMostSpecificCause().getMessage(),
                    primary.queryForList(sql));
        }
    }

    /** Текущая позиция журнала (WAL) на primary — «докуда записано». */
    public String currentPrimaryLsn() {
        return primary.queryForObject("SELECT pg_current_wal_lsn()::text", String.class);
    }

    /** Состояние репликации глазами primary и глазами реплики. */
    public Map<String, Object> status() {
        List<Map<String, Object>> seenByPrimary = primary.queryForList("""
                SELECT application_name, state, sync_state,
                       sent_lsn::text   AS sent_lsn,
                       replay_lsn::text AS replay_lsn,
                       pg_wal_lsn_diff(sent_lsn, replay_lsn) AS bytes_behind,
                       replay_lag::text AS replay_lag
                  FROM pg_stat_replication
                """);
        Object seenByReplica;
        try {
            seenByReplica = replica.queryForMap("""
                    SELECT pg_is_in_recovery() AS in_recovery,
                           CASE WHEN pg_is_in_recovery() THEN pg_is_wal_replay_paused() END AS replay_paused,
                           pg_last_wal_replay_lsn()::text AS replay_lsn,
                           (now() - pg_last_xact_replay_timestamp())::text AS since_last_replayed_tx
                    """);
        } catch (DataAccessException e) {
            seenByReplica = "unavailable: " + e.getMostSpecificCause().getMessage();
        }
        return Map.of(
                "primaryLsn", currentPrimaryLsn(),
                "primary_pg_stat_replication", seenByPrimary,
                "replica", seenByReplica);
    }

    /** Для демо: поставить применение WAL на реплике на паузу (искусственный lag). */
    public void pauseReplay() {
        replica.execute("SELECT pg_wal_replay_pause()");
    }

    public void resumeReplay() {
        replica.execute("SELECT pg_wal_replay_resume()");
    }

    @PreDestroy
    public void close() {
        replicaDataSource.close();
    }
}
