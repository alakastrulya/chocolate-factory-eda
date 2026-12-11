-- Идемпотентный потребитель: какие события уже обработаны.
-- PRIMARY KEY по event_id: второй раз одно и то же событие записать нельзя.
CREATE TABLE processed_events (
    event_id     UUID         PRIMARY KEY,
    topic        VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
