# Motor ETL — Plano de implementação

Motor ETL é um motor de ETL em Rust sobre Apache Arrow, com motor de execução próprio
(sem DataFusion ou Polars). Batch primeiro; streaming depois.

```
Source ──partições──▶ tarefa leitora (transforms) ──canal limitado──▶ tarefa escritora ──▶ Sink
```

## 1. Estado atual

| Peça | Estado |
|---|---|
| Fonte PostgreSQL | **Pronta**: schema pela query, partições por faixa de chave, cursor no servidor, lotes Arrow, 17 tipos. 11 testes de unidade e 3 de integração passando |
| Pool de memória (`MemoryPool`) | **Pronto**: orçamento de bytes com backpressure (ver §3.1) |
| `Select` | **Pronto**: manter, reordenar e renomear colunas (ver §3.2) |
| Runtime (`Pipeline::plan` / `run`) | Só assinaturas (`todo!()`) |
| `Filter` | Só assinaturas |
| Sink Parquet | Só assinaturas |
| Config YAML, CLI | Só assinaturas |
| MySQL, Kafka, arquivos | Só um comentário de módulo |

Hoje nenhum pipeline roda de ponta a ponta. `examples/pipeline.yaml` é o formato
pretendido, ainda não lido pelo código.

## 2. Fases

### Fase 1 — MVP: `etl run` de PostgreSQL para Parquet

Na ordem das dependências:

1. **Pool de memória** — feito (§3.1).
2. **`Select`** — feito (§3.2).
3. **`Filter` e módulo `expr`** — a maior peça de lógica, porque não há DataFusion:
   - parser de uma mini-linguagem: comparações (`= != < <= > >=`), `AND`/`OR`/`NOT`,
     `IS [NOT] NULL`, literais (número, texto, data, booleano); depois `IN` e aritmética;
   - resolução contra o schema em `output_schema`, com coerção de tipo dos literais,
     para que um erro (coluna inexistente, tipo incompatível) apareça antes de mover dados;
   - avaliação com os kernels do Arrow (`cmp`, `and`/`or`/`not`, `filter_record_batch`);
     um lote vazio após o filtro vira `None`;
   - o `expr` será reaproveitado por colunas calculadas e, depois, por agregações.
4. **Sink Parquet**:
   - `ArrowWriter` é síncrono: escrever em `spawn_blocking` ou numa thread por writer;
   - staging em `_staging/<run_id>/part-NNNNN.parquet`; `commit` move os arquivos com
     rename atômico e grava `_SUCCESS`; `abort` apaga o staging;
   - compressão e tamanho de row group configuráveis.
5. **Runtime** (`Pipeline::plan` e `Pipeline::run`):
   - `plan`: `source.schema()` passado pelos `output_schema` dos transforms;
   - `run`: partições num `JoinSet`, até `parallelism` ao mesmo tempo; por partição, uma
     tarefa leitora (lê, aplica os transforms, reserva memória) e uma escritora, ligadas
     por um canal limitado que carrega `(RecordBatch, Reservation)`;
   - no primeiro erro, cancela as outras partições e chama `sink.abort()`; se tudo der
     certo, `sink.commit()`; conta `RunStats`;
   - verifica que o schema de cada lote bate com o do plano.
6. **`etl-config`**: specs com `#[serde(tag = "type")]`; seção `execution` com valores
   padrão; `${VAR}` expandido nos valores de texto depois do parse do YAML (não no texto
   bruto, para que uma variável não injete YAML); `amount as total` vira `("amount", "total")`
   para o `Select`; `build()` monta o `Pipeline`.
7. **CLI**: `etl validate` (parse, build, plan e imprime o schema) e `etl run` (executa e
   imprime as estatísticas); códigos de saída; `RUST_LOG`.
8. **Teste de ponta a ponta**: PG → filter → select → Parquet, relendo o Parquet. Roda no CI,
   que já tem PostgreSQL 16. Atualizar o README.

### Fase 2 — Robustez

- TLS na fonte PostgreSQL (hoje só `NoTls`, o que impede bancos gerenciados).
- Snapshot exportado (`pg_export_snapshot`) compartilhado entre partições: hoje cada
  partição tem o próprio snapshot, então uma tabela sendo alterada dá leitura inconsistente.
- Partições balanceadas: hoje o intervalo min–max é cortado uniformemente; usar amostragem
  ou percentis, e permitir particionar por data ou hash.
- Retentativas de conexão e de partição; cancelamento limpo com Ctrl-C.
- Observabilidade: spans de `tracing` por partição, progresso, linhas/s, pico de memória.
- Desempenho: benchmark de referência; depois `COPY ... BINARY` no lugar de `Row` a `Row`.

### Fase 3 — Mais conectores

- Fonte MySQL, no mesmo formato da PostgreSQL.
- Fontes de arquivo: Parquet, CSV, JSON; local primeiro, depois S3/GCS/Azure (`object_store`).
- Sinks: PostgreSQL via `COPY`, CSV.

### Fase 4 — Transforms com estado

Trait próprio: precisam ver todas as partições e despejar em disco (spill) quando a memória
acaba, usando o `MemoryPool`. Ordem sugerida: dedupe, aggregate, join.

### Fase 5 — Streaming

Fonte Kafka com `BatchStream` infinito e offsets confirmados nos checkpoints do sink. Exige
definir checkpoints no trait `Sink` (hoje só há `commit`/`abort` uma vez por execução).
Depois, sinks Kafka e Delta/Iceberg.

## 3. Peças implementadas

### 3.1 `MemoryPool` (`crates/etl-core/src/memory.rs`)

- Um `tokio::sync::Semaphore` em que cada permissão é um byte.
- `reserve(bytes)` espera até haver bytes livres e devolve uma `Reservation`; os bytes
  voltam ao pool quando a `Reservation` é descartada. É assim que um sink lento segura
  uma fonte rápida: a leitora fica esperando no `reserve`.
- A fila é justa (FIFO): um pedido grande não é ultrapassado indefinidamente por pequenos.
- Um pedido maior que o limite do pool é reduzido ao limite: ele espera o pool esvaziar e
  roda sozinho, em vez de travar para sempre. Pedidos também são limitados a `u32::MAX`
  bytes (limite do `acquire_many` do tokio).
- `try_reserve` não espera; `available()` e `limit()` servem para métricas.
- O runtime vai medir cada lote com `RecordBatch::get_array_memory_size()` e mandar a
  `Reservation` junto com o lote pelo canal, liberando-a só depois do `write` no sink.

### 3.2 `Select` (`crates/etl-transforms/src/select.rs`)

- `columns: Vec<(coluna de origem, nome de saída)>`; mantém, reordena e renomeia; a mesma
  coluna de origem pode aparecer mais de uma vez com nomes diferentes.
- `output_schema` falha antes de mover dados se a lista estiver vazia, se uma coluna não
  existir (a mensagem lista as disponíveis) ou se dois nomes de saída se repetirem.
- Tipo, nulabilidade e metadados de cada campo e do schema são preservados.
- `apply` não copia dados: reaproveita os arrays do lote (`Arc`) sob o novo schema.

## 4. Decisões em aberto

1. **Linguagem do filtro**: qual subconjunto de SQL aceitar. Define o tamanho do item 3.
2. **Modo de escrita do Parquet** quando o diretório de saída já tem arquivos: sobrescrever,
   acrescentar ou falhar.
3. **Consistência entre partições** (snapshot compartilhado): já no MVP ou na Fase 2.

## 5. Como rodar

```sh
cargo build --workspace
cargo test --workspace   # os testes de PostgreSQL são pulados sem ETL_TEST_PG_URL
ETL_TEST_PG_URL=postgres://postgres:postgres@localhost/etl_test cargo test --workspace
```
