package com.eda.warehouseservice.repository;

import com.eda.warehouseservice.model.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * Все запросы к остаткам — нативный SQL, чтобы на защите можно было показать
 * ровно тот запрос, который выполняет PostgreSQL.
 */
public interface IngredientRepository extends JpaRepository<Ingredient, String> {

    /** Обычное чтение, без блокировок (режимы NAIVE, SERIALIZABLE, OPTIMISTIC). */
    @Query(value = "SELECT * FROM ingredients WHERE code IN (:codes) ORDER BY code",
           nativeQuery = true)
    List<Ingredient> readAll(@Param("codes") Collection<String> codes);

    /**
     * Чтение с блокировкой строк (режим PESSIMISTIC).
     * FOR UPDATE: «эти строки мои, пока я не закончу транзакцию».
     * ORDER BY code: все транзакции берут замки в одном и том же порядке
     * (COCOA, HAZELNUT, SUGAR...), поэтому взаимной блокировки (deadlock) не будет.
     */
    @Query(value = "SELECT * FROM ingredients WHERE code IN (:codes) ORDER BY code FOR UPDATE",
           nativeQuery = true)
    List<Ingredient> readAllForUpdate(@Param("codes") Collection<String> codes);

    /**
     * Режимы NAIVE / SERIALIZABLE / PESSIMISTIC: записываем ГОТОВОЕ число,
     * посчитанное в Java (read-modify-write).
     * Без блокировки это и есть источник lost update.
     */
    @Modifying
    @Query(value = "UPDATE ingredients SET stock_grams = :newStock WHERE code = :code",
           nativeQuery = true)
    int writeStock(@Param("code") String code, @Param("newStock") int newStock);

    /**
     * Режим OPTIMISTIC: запись проходит, только если version не изменилась
     * с момента нашего чтения. Возвращает число изменённых строк:
     * 1 = успех, 0 = кто-то успел раньше нас (конфликт).
     */
    @Modifying
    @Query(value = """
            UPDATE ingredients
               SET stock_grams = :newStock, version = version + 1
             WHERE code = :code AND version = :expectedVersion
            """, nativeQuery = true)
    int writeStockIfVersion(@Param("code") String code,
                            @Param("newStock") int newStock,
                            @Param("expectedVersion") long expectedVersion);

    /**
     * Возврат ингредиентов (компенсация саги). Атомарная операция:
     * база сама прибавляет к ТЕКУЩЕМУ значению, гонки тут нет.
     */
    @Modifying
    @Query(value = """
            UPDATE ingredients
               SET stock_grams = stock_grams + :grams, version = version + 1
             WHERE code = :code
            """, nativeQuery = true)
    int addStock(@Param("code") String code, @Param("grams") int grams);
}
