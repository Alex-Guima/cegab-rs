# Delta de dados: MVP do Motor ETL

> Identificador: `001-mvp-motor-etl`
> Data: `2026-12-19`
> Base: cenário greenfield, sem modelo extraído em `_cegab_rs/`. O "antes" é o código existente do workspace.
> Confidência: 🟢 CONFIRMADO, 🟡 INFERIDO, 🔴 LACUNA

O motor não tem banco de dados próprio. Não há migração de esquema relacional. O delta cobre o formato de configuração, os arquivos de saída, o mapeamento de tipos e as structs públicas.

## 1. Arquivo de pipeline (YAML v1)

| Campo | Antes | Depois | Confidência |
|---|---|---|---|
| `name` | só `name` era deserializado (`PipelineSpec { name }`) | obrigatório, 1 a 64 caracteres `[A-Za-z0-9_-]` | 🟡 |
| `execution.parallelism`, `memory_limit_mb` | presentes no exemplo, não interpretados | interpretados; padrões 4 e 1024 | 🟡 |
| `execution.channel_capacity` | inexistente | **novo**, padrão 4 | 🟡 |
| `execution.progress_interval_secs` | inexistente | **novo**, padrão 30 | 🟡 |
| `source.*` | presente no exemplo, não interpretado | interpretado; `batch_size` padrão 8192 | 🟡 |
| `transforms[]` | presente no exemplo, não interpretado | `filter` (`predicate`) e `select` (`columns`) | 🟡 |
| `sink.compression`, `max_row_group_rows`, `max_row_group_mb` | inexistentes | **novos**; padrões `zstd`, 131072 e 64 | 🟡 |
| `masking.columns` | inexistente | **novo bloco opcional**: lista de colunas extras a mascarar; `cpf`, `email` e `telefone` entram sempre | 🟡 |
| `masking.secret_env` | inexistente | **novo**, opcional, padrão `ETL_MASK_SECRET` | 🟡 |
| Campo desconhecido | ignorado (serde padrão) | **erro** com linha e coluna | 🟡 |

Contrato completo em `interfaces/pipeline-yaml.md`.

## 2. Diretório de destino

| Item | Antes | Depois | Confidência |
|---|---|---|---|
| `<dir>/part-NNNNN.parquet` | inexistente (sink com `todo!()`) | um arquivo por partição com linhas; 5 dígitos, índice da partição | 🟡 |
| `<dir>/_SUCCESS` | inexistente | JSON `{pipeline, finished_at, files, rows}`, criado por último no commit | 🟡 |
| `<dir>/_staging/` | citado no doc comment do sink | existe só durante a execução; limpo no início e no abort | 🟡 |
| `<dir>/_staging/.lock` | inexistente | PID do processo dono; removido no commit e no abort | 🟡 |
| Outros arquivos em `<dir>` | não se aplica | nunca alterados pelo motor | 🟡 |

Contrato completo em `interfaces/destino-parquet.md`.

## 3. Mapeamento de tipos

🟢 O mapeamento PostgreSQL → Arrow é o da fonte existente (`crates/etl-sources/src/postgres/types.rs`, resumido no `README.md`). 🟡 O MVP acrescenta a ida Arrow → Parquet e a regra do mascaramento:

| PostgreSQL | Arrow (fonte existente) | Parquet (ArrowWriter) | Se a coluna for mascarada |
|---|---|---|---|
| `bool` | Boolean | BOOLEAN | Utf8 (hash de `"true"`/`"false"`) |
| `int2`, `int4`, `int8` | Int16, Int32, Int64 | INT32/INT64 com anotação de inteiro | Utf8 (hash do texto decimal) |
| `float4`, `float8` | Float32, Float64 | FLOAT, DOUBLE | Utf8 |
| `numeric(p,s)`, p ≤ 38 | Decimal128(p,s) | DECIMAL(p,s) | Utf8 |
| `numeric` sem precisão ou p > 38 | Utf8 (texto exato) | BYTE_ARRAY UTF8 | Utf8 |
| `text`, `varchar`, `char`, `name`, `json`, `jsonb`, `uuid` | Utf8 | BYTE_ARRAY UTF8 | Utf8 |
| `bytea` | Binary | BYTE_ARRAY | **erro de configuração**: binário não pode ser mascarado no MVP |
| `date` | Date32 | INT32 DATE | Utf8 (hash de `YYYY-MM-DD`) |
| `time` | Time64(µs) | INT64 TIME | Utf8 |
| `timestamp` | Timestamp(µs) | INT64 TIMESTAMP (não ajustado para UTC) | Utf8 |
| `timestamptz` | Timestamp(µs, UTC) | INT64 TIMESTAMP (ajustado para UTC) | Utf8 |

🟡 A coluna mascarada mantém o nome e a nulabilidade. O valor é `hex(HMAC-SHA-256(segredo, texto do valor))`, 64 caracteres minúsculos. O texto usado é o produzido pelo `cast` para Utf8 do Arrow, e esse formato precisa ficar estável entre versões, porque mudar o texto muda o hash (`roadmap.md` R-09).

## 4. Structs públicas (API Rust)

| Struct | Campo ou método | Antes | Depois |
|---|---|---|---|
| `ExecConfig` | `progress_interval: Duration` | inexistente | **novo** |
| `RunStats` | `peak_memory_bytes: usize` | inexistente | **novo** |
| `MemoryPool` | `try_reserve`, `used`, `limit`, `peak` | inexistentes | **novos** |
| `Reservation` | `size`, `resize`, `Drop` | inexistentes | **novos** |
| `ParquetSink` | `dir: PathBuf` (campo público) | literal de struct | construtor `new(dir, ParquetOptions)`; o campo continua público para não quebrar quem já o usa |
| `ParquetOptions` | `compression`, `max_row_group_rows`, `max_row_group_bytes` | inexistente | **novo** |
| `Mask` | `columns`, segredo | inexistente | **novo** (`etl-transforms::mask`) |
| `PipelineSpec` | `execution`, `source`, `transforms`, `sink`, `masking`, `base_dir` | só `name` | **completo** |

🟡 `ExecConfig` e `RunStats` ganham campos. Quem os constrói com struct literal precisa ser atualizado; no workspace atual isso não acontece, porque o runtime tem só `todo!()`.

## 5. Migrações necessárias

- 🟢 Banco de dados: nenhuma. A origem PostgreSQL é só lida.
- 🟡 Saída: o destino do pandas e o do `etl` são separados durante a execução paralela (roadmap, seção 8). Não há conversão dos arquivos antigos.
- 🟡 Consumidores: comparar o schema Parquet do pandas com o do `etl` antes da troca. As colunas `cpf`, `email` e `telefone` mudam de valor (pseudonimizadas) e, quando forem numéricas, também de tipo.
