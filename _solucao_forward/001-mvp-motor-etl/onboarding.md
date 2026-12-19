# Onboarding: testar o MVP do Motor ETL pela primeira vez

> Identificador: `001-mvp-motor-etl`
> Data: `2026-12-19`
> Público: quem vai validar a feature depois do `/solucao-codificacao`, em uma máquina Linux

Este roteiro cobre os cenários de aceite do `requisitos.md` que não ficam automatizados na CI. Os passos usam a tabela sintética `orders`.

## 0. Pré-requisitos

- Rust 1.85 ou mais recente (`rustup show`)
- PostgreSQL 16 acessível (local ou em Docker)
- `psql`, e opcionalmente Python 3 com `pyarrow` para o passo 7
- Pelo menos 20 GB livres em disco para a carga de 100 milhões de linhas

```sh
docker run -d --name etl-pg -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=etl_test -p 5432:5432 postgres:16
export ORDERS_DB_URL=postgres://postgres:postgres@localhost:5432/etl_test
export ETL_MASK_SECRET=$(head -c 32 /dev/urandom | base64)
```

## 1. Compilar e rodar os testes

```sh
cargo build --release --workspace
ETL_TEST_PG_URL=$ORDERS_DB_URL cargo test --workspace
```

Esperado: todos os testes passam; o binário fica em `target/release/etl`.

## 2. Criar a tabela sintética

```sql
-- psql "$ORDERS_DB_URL"
CREATE TABLE orders AS
SELECT g AS id,
       (random() * 1e6)::int8 AS customer_id,
       round((random() * 1000)::numeric, 2)::numeric(12,2) AS amount,
       now() - (random() * interval '365 days') AS created_at,
       lpad((random() * 1e11)::int8::text, 11, '0') AS cpf,
       'user' || g || '@exemplo.com' AS email
FROM generate_series(1, 1000000) AS g;      -- 1 milhão para começar
ALTER TABLE orders ADD PRIMARY KEY (id);
ANALYZE orders;
```

Para o benchmark (passo 8), troque `1000000` por `100000000`.

## 3. Validar a pipeline (cenários de validação)

```sh
cat > /tmp/orders.yaml <<'YAML'
name: orders_daily
execution:
  parallelism: 4
  memory_limit_mb: 1024
source:
  type: postgres
  url: ${ORDERS_DB_URL}
  query: SELECT id, customer_id, amount, created_at, cpf, email FROM orders
  partition_column: id
transforms:
  - type: filter
    predicate: "amount > 100"
  - type: select
    columns:
      - id
      - customer_id
      - amount as total
      - created_at
      - cpf
      - email
sink:
  type: parquet
  path: out/orders
YAML
target/release/etl validate /tmp/orders.yaml; echo "código: $?"
```

Esperado:
- O schema mostra `total` como `Decimal128(12, 2)`.
- `cpf` e `email` aparecem como `Utf8` (mascarados).
- O comando sai com código 0.

Casos negativos, um por vez:

| Altere | Esperado |
|---|---|
| `memory_limit_mb: 0` | erro com linha, `execution.memory_limit_mb` e a faixa; código 2 |
| `paralelism: 4` | erro de campo desconhecido com linha; código 2 |
| `unset ORDERS_DB_URL` | erro citando `ORDERS_DB_URL` e `source.url`; código 2 |
| `unset ETL_MASK_SECRET` | erro citando `ETL_MASK_SECRET`; código 2 |
| `predicate: "valor > 1"` | erro citando `valor` e as colunas disponíveis; código 2 |
| `docker stop etl-pg` | erro com a URL mascarada (`postgres:***@`); código 3 |

## 4. Executar a carga

```sh
/usr/bin/time -v target/release/etl run /tmp/orders.yaml 2> /tmp/etl.log; echo "código: $?"
ls -la /tmp/out/orders
cat /tmp/out/orders/_SUCCESS
```

Esperado:
- O comando sai com código 0.
- O destino tem arquivos `part-*.parquet` e `_SUCCESS`, este com `rows` igual a `linhas gravadas` do resumo.
- Não sobra `_staging/`.
- O log tem progresso a cada 30 s e um registro por partição.

Confira a contagem na origem:

```sql
SELECT count(*) FROM orders WHERE amount > 100;   -- deve bater com rows do _SUCCESS
```

## 5. Falha e interrupção (RN-02)

1. Guarde uma cópia: `cp -a /tmp/out/orders /tmp/out/orders.ontem`.
2. Rode `etl run` e, no meio da carga, mande `kill -TERM <pid>`.
   - Esperado: o processo termina em menos de 30 s, com código 143.
   - `diff -r /tmp/out/orders /tmp/out/orders.ontem` não mostra diferenças.
3. Abra duas execuções ao mesmo tempo sobre o mesmo destino.
   - Esperado: a segunda falha citando o PID da primeira.
4. Simule uma trava órfã: `kill -9` no meio de uma carga e, depois, rode de novo.
   - Esperado: a nova execução remove a trava órfã e conclui.

## 6. Limite de memória (RN-01)

Rode com `memory_limit_mb: 64` e um destino lento (por exemplo, um disco USB ou `ionice -c3`). No log final, o pico do pool deve ser menor ou igual a 64 MB.

Rode com `memory_limit_mb: 1` e `batch_size: 1000000`. Esperado: falha imediata citando o tamanho do batch e o limite; código 1.

## 7. Compatibilidade e mascaramento (manual)

```sh
python3 - <<'PY'
import pyarrow.parquet as pq
t = pq.read_table("/tmp/out/orders")
print(t.schema)
print(t.slice(0, 3).to_pandas())
assert all(len(v) == 64 for v in t.column("cpf").to_pylist() if v is not None)
PY
```

Esperado:
- `total` é `decimal128(12, 2)` e `created_at` é `timestamp[us, tz=UTC]`.
- `cpf` e `email` contêm só hashes hexadecimais de 64 caracteres.
- O mesmo `cpf` de origem gera o mesmo hash em duas execuções com o mesmo segredo.

## 8. Benchmark de aceite (fase 7, homologação)

Na máquina de 6 GB e 4 vCPUs, com a tabela de 100 milhões de linhas e depois com a de 1 bilhão:

1. **Leitura pura:** `\timing on` e `COPY (SELECT id, customer_id, amount, created_at, cpf, email FROM orders) TO '/dev/null';` no `psql`. Se passar de 4 h, o gargalo é o banco (premissa R-01); pare e reporte.
2. **Carga completa:** `/usr/bin/time -v etl run`. Registre a duração, linhas/s (linhas lidas dividido pela duração), o pico do pool no log e o "Maximum resident set size".
3. Critério: menos de 4 h com 1 bilhão de linhas, RSS até 6 GB e pico do pool menor ou igual ao limite.

Registre os resultados em `_solucao_forward/001-mvp-motor-etl/benchmark.md`, para o `/solucao-sincronizar`.
