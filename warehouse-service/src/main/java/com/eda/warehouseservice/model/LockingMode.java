package com.eda.warehouseservice.model;

/**
 * Четыре способа списать ингредиенты, когда заказы приходят одновременно.
 * Выбирается в application.yml: warehouse.locking-mode
 */
public enum LockingMode {
    /** READ COMMITTED + прочитал → посчитал в Java → записал. Есть lost update (баг для демо). */
    NAIVE,
    /** Тот же наивный код, но уровень изоляции SERIALIZABLE: PostgreSQL сам ловит конфликт. */
    SERIALIZABLE,
    /** SELECT ... FOR UPDATE: строки блокируются, остальные ждут в очереди. */
    PESSIMISTIC,
    /** Без блокировок; при записи сверяем version, при конфликте — повтор. */
    OPTIMISTIC
}
