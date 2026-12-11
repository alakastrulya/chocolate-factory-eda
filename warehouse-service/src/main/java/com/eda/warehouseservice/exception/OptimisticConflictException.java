package com.eda.warehouseservice.exception;

/**
 * Бросаем, когда UPDATE ... WHERE version = ? изменил 0 строк:
 * кто-то обновил остаток между нашим чтением и записью.
 * Исключение откатывает транзакцию, а Kafka-обработчик ошибок
 * повторяет обработку события с самого начала.
 */
public class OptimisticConflictException extends RuntimeException {
    public OptimisticConflictException(String message) {
        super(message);
    }
}
