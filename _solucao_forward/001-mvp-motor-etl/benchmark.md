# Benchmark de aceite: 001-mvp-motor-etl

> Selo 🟡 PLANEJADO. Registro a preencher na homologação (decisão D-23 do `roadmap.md`). A execução é manual, na máquina-alvo.

## Ambiente

| Item | Valor |
|---|---|
| 🟡 Máquina | 6 GB de RAM, 4 vCPUs (PRD) |
| 🟡 PostgreSQL | versão, máquina e rede: a preencher |
| 🟡 Versão do `etl` | saída de `etl --version`: a preencher |
| 🟡 Build | `cargo build --release -p etl-cli` |

## Preparação

1. 🟡 Em um banco de benchmark, criar a tabela sintética `orders_bench`: `psql "$BENCH_DB_URL" -v rows=100000000 -f examples/bench/orders_synthetic.sql`. Depois, rodar com `rows=1000000000`, após apagar manualmente a tabela anterior. O script só cria tabela nova e falha se `orders_bench` já existir.
2. 🟡 Definir `ETL_MASK_SECRET` com pelo menos 32 caracteres.
3. 🟡 Usar um YAML com `parallelism: 4`, `memory_limit_mb` dentro do envelope (por exemplo, 3072), `partition_column: id` e a query `SELECT id, customer_id, amount, created_at, cpf, email FROM orders_bench`.

## Procedimento (`onboarding.md`, seção 8)

1. 🟡 **Leitura pura:** no `psql`, rodar `\timing on` e depois `COPY (SELECT id, customer_id, amount, created_at, cpf, email FROM orders_bench) TO '/dev/null';`. Se passar de 4 h, o gargalo é o banco (premissa R-01): pare e reporte.
2. 🟡 **Carga completa:** rodar `/usr/bin/time -v etl run <arquivo> --format json`. Registre a duração, as linhas por segundo (linhas lidas divididas pela duração), o `peak_memory_bytes` do resumo e o "Maximum resident set size".
3. 🟡 **Critério de aceite:** menos de 4 h com 1 bilhão de linhas, RSS de até 6 GB e pico do pool menor ou igual ao limite.

## Resultados

| Data | Linhas | Leitura pura (COPY) | Duração `etl run` | Linhas/s | Pico do pool | RSS máximo | Aprovado? |
|---|---|---|---|---|---|---|---|
| 🟡 a preencher | 100 000 000 | | | | | | |
| 🟡 a preencher | 1 000 000 000 | | | | | | |

## Observações

- 🟡 A preencher na homologação.

---
Gerado por /solucao-codificacao (T038) em 2026-12-19
