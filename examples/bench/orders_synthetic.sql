-- Synthetic `orders_bench` table for the acceptance benchmark (onboarding.md, section 8).
--
--   psql "$BENCH_DB_URL" -v rows=100000000 -f examples/bench/orders_synthetic.sql
--
-- Run it on a benchmark database only. It creates a NEW table, `orders_bench`, and stops
-- with an error if that table already exists: it never drops or changes existing data.
-- To regenerate, drop `orders_bench` yourself first.
--
-- `rows` defaults to 1 000 000; use 100000000 or 1000000000 for the large runs. Rows are
-- inserted in chunks of 10 million, each committed on its own, so a billion-row load
-- does not need one giant transaction. Columns match `examples/pipeline.yaml`, plus the
-- personal-data columns that the engine always masks.

\set ON_ERROR_STOP on

\if :{?rows}
\else
  \set rows 1000000
\endif

SELECT set_config('bench.rows', :'rows', false);

CREATE TABLE orders_bench (
    id          int8 PRIMARY KEY,
    customer_id int8 NOT NULL,
    amount      numeric(12, 2),
    created_at  timestamptz NOT NULL,
    cpf         text,
    email       text,
    telefone    text
);

DO $$
DECLARE
    total bigint := current_setting('bench.rows')::bigint;
    chunk bigint := 10000000;
    first bigint := 1;
BEGIN
    WHILE first <= total LOOP
        INSERT INTO orders_bench
        SELECT g,
               g % 5000000,
               CASE WHEN g % 10 = 0 THEN NULL ELSE ((g * 7919) % 100000) / 100.0 END,
               timestamptz '2020-01-01 00:00:00+00' + (g % 157680000) * interval '1 second',
               CASE WHEN g % 7 = 0 THEN NULL ELSE lpad((g % 100000000000)::text, 11, '0') END,
               'cliente' || (g % 5000000) || '@exemplo.com.br',
               '+55 11 9' || lpad((g % 100000000)::text, 8, '0')
        FROM generate_series(first, least(first + chunk - 1, total)) AS g;
        COMMIT;
        RAISE NOTICE 'orders_bench: % de % linhas', least(first + chunk - 1, total), total;
        first := first + chunk;
    END LOOP;
END
$$;

-- The primary key above is the index on the partition key (`partition_column: id`).
ANALYZE orders_bench;
SELECT count(*) AS linhas, pg_size_pretty(pg_total_relation_size('orders_bench')) AS tamanho
FROM orders_bench;
