-- Начальные данные склада (раньше их создавал DataSeeder.java).

INSERT INTO ingredients (code, name, stock_grams) VALUES
    ('COCOA',    'Cocoa mass',  5000),
    ('SUGAR',    'Sugar',       5000),
    ('MILK',     'Milk powder', 5000),
    ('HAZELNUT', 'Hazelnut',     500);

-- Начальный остаток тоже записываем в журнал движений,
-- чтобы сумма журнала с самого начала совпадала с остатком.
INSERT INTO stock_movements (ingredient_code, delta_grams, reason)
SELECT code, stock_grams, 'INITIAL' FROM ingredients;

INSERT INTO recipe_items (candy_type, ingredient_code, grams_per_piece) VALUES
    ('TRUFFLE', 'COCOA',    10),
    ('TRUFFLE', 'SUGAR',     5),
    ('TRUFFLE', 'MILK',      5),
    ('CARAMEL', 'SUGAR',    12),
    ('CARAMEL', 'MILK',      8),
    ('PRALINE', 'COCOA',     6),
    ('PRALINE', 'SUGAR',     4),
    ('PRALINE', 'HAZELNUT', 10);
