# Investigação: MVP do Motor ETL

> Identificador: `001-mvp-motor-etl`
> Data: `2026-12-19`
> Apoia: `roadmap.md` (decisões D-01 a D-23)

## 1. Pesquisa de fundo

### 1.1 Orçamento de desempenho

🟡 A meta de menos de 4 h, sobre o limite superior da carga de referência (requisitos, Q1), fixa estes pisos para a vazão:

| Grandeza | Pior caso | Vazão mínima de ponta a ponta |
|---|---|---|
| Linhas | 1 bilhão | 1.000.000.000 / 14.400 s ≈ **69.500 linhas/s** |
| Volume | 500 GB | 500.000 MB / 14.400 s ≈ **35 MB/s** |

🟡 Com 4 vCPUs e `parallelism: 4`, cada partição ativa precisa sustentar cerca de 17.400 linhas/s (cerca de 9 MB/s). O processamento em si (filter, select e mask) fica bem abaixo do teto da CPU nesse ritmo. O risco real está na leitura do PostgreSQL (conversão de linhas em colunas na fonte existente) e na compressão zstd. Por isso a fase 7 mede cada etapa separadamente (D-23).

### 1.2 Contratos que já existem no código (🟢)

- `Source::partitions(target)` retorna **no máximo** `target` partições; a fonte PostgreSQL divide pela faixa `min..max` da coluna inteira e põe os nulos na primeira partição (`crates/etl-sources/src/postgres/mod.rs`).
- `Partition::whole()` é usado quando não há `partition_column` ou quando `target <= 1`.
- `PostgresSource::new` valida só o `batch_size` e **não conecta**; a conexão acontece em `schema`, `partitions` e `read`. Isso atende `sdd/config-yaml.md` RF-09 (`build` sem conexão).
- A fonte busca 2 batches à frente por partição (`PREFETCH_BATCHES = 2`). Essa memória fica **fora** do pool: são até 2 × `batch_size` linhas por partição ativa, a somar no envelope de RSS (roadmap R-08).
- Conexão com `NoTls` (roadmap R-04).
- `Sink::commit` e `abort` têm implementação padrão `Ok(())`; o `ParquetSink` sobrescreve os dois.
- `Transform::output_schema` é chamado uma vez por plano, e é aí que os erros de configuração aparecem (RN-04).

### 1.3 APIs verificadas nas versões travadas no `Cargo.lock` (🟢)

| Necessidade | API | Crate e versão |
|---|---|---|
| Fechar row group por linhas | `WriterProperties::builder().set_max_row_group_row_count(Some(n))` | `parquet` 60.2.0 |
| Fechar row group por bytes | `set_max_row_group_bytes(Some(n))`, pelo tamanho codificado estimado | `parquet` 60.2.0 |
| Compressão | `set_compression(Compression::ZSTD(..))` | `parquet` 60.2.0 |
| Encerrar arquivo | `ArrowWriter::close()` | `parquet` 60.2.0 |
| Lógica de três valores | `and_kleene`, `or_kleene`, `not` | `arrow-arith` 60.2.0 |
| Comparação com escalar | kernels `cmp::{eq, neq, lt, lt_eq, gt, gt_eq}` com `Scalar` | `arrow-ord` 60.2.0 |
| Filtrar batch | `filter_record_batch` (nulo na máscara = descartado) | `arrow-select` 60.2.0 |
| Converter para texto | `cast(array, &DataType::Utf8)` | `arrow-cast` 60.2.0 |
| HMAC | `Hmac<Sha256>` | `hmac` 0.13.0, `sha2` 0.11.0 (já transitivas) |
| Sinais | `tokio::signal::unix::{signal, SignalKind}` | `tokio` 1.54.2, feature `signal` |

🟡 Na escrita do código, confirme as assinaturas exatas (por exemplo, o tipo do argumento de `set_compression` e o nível padrão do zstd) com `cargo doc`; esta tabela confirma que a API existe, não a assinatura completa.

## 2. Alternativas avaliadas

### 2.1 Primitiva do pool de memória

| Alternativa | Prós | Contras | Veredito |
|---|---|---|---|
| Semáforo do tokio com permissões em KiB | FIFO e seguro em cancelamento, já disponível | Arredonda para cima em blocos de 1 KiB | **Escolhida** (D-02) |
| Semáforo com permissões em bytes | Exato | `acquire_many(u32)` limita um pedido a cerca de 4 GiB; o teto de permissões é `usize::MAX >> 3` | Descartada |
| Mutex mais `VecDeque` de wakers | Controle total | Reimplementa o semáforo, com risco de bugs de cancelamento | Descartada |

### 2.2 Onde rodar o trabalho de CPU

| Alternativa | Prós | Contras | Veredito |
|---|---|---|---|
| `spawn_blocking` por batch | Nativo do tokio; isola o I/O | Cerca de µs de overhead por batch (desprezível com 8192 linhas) | **Escolhida** (D-05) |
| Executar inline na tarefa async | Simples | Um filtro lento trava o driver PostgreSQL da mesma thread | Descartada |
| Pool `rayon` | Ideal para CPU | Dependência nova | Descartada no MVP |

### 2.3 Parser do predicado

| Alternativa | Prós | Contras | Veredito |
|---|---|---|---|
| Descida recursiva escrita à mão | Sem dependência; mensagem de erro com posição exata | Cerca de 300 linhas de código | **Escolhida** (D-07) |
| `sqlparser` | Gramática SQL completa | Dependência grande; aceita muito mais que o MVP suporta | Descartada |
| `nom` ou `pest` | Combinadores prontos | Dependência nova | Descartada |

### 2.4 Técnica de mascaramento

| Alternativa | Prós | Contras | Veredito |
|---|---|---|---|
| HMAC-SHA-256 com segredo | Irreversível sem o segredo; determinístico, então preserva junções e contagens | O segredo vira um ativo a proteger | **Escolhida** (Q6, D-13) |
| SHA-256 sem segredo | Simples | CPF tem cerca de 10^11 valores possíveis: dá para reverter por força bruta | Descartada |
| Nulo | Simples | Perde a utilidade analítica | Descartada pelo usuário |

### 2.5 Trava do destino

| Alternativa | Prós | Contras | Veredito |
|---|---|---|---|
| Arquivo `.lock` exclusivo com PID e checagem em `/proc` | Sem dependência; detecta trava órfã no Linux | Só Linux (alvo do MVP, RNF de portabilidade) | **Escolhida** (D-11) |
| `flock(2)` | Liberado pelo kernel quando o processo morre | Exige `libc` direto e código `unsafe` | Pós-MVP |
| Sem trava | Simples | Duas cargas sobrepostas corrompem o staging | Descartada (RF-22) |

## 3. Padrões aplicáveis

- 🟢 **Staging mais rename atômico no mesmo sistema de arquivos**, com marcador `_SUCCESS`: convenção do Hadoop e do Spark (`FileOutputCommitter`). O staging fica dentro de `<dir>` para que o rename seja atômico.
- 🟢 **Backpressure por orçamento de bytes**: o mesmo princípio do `MemoryPool` de motores colunares; aqui o orçamento cobre só os batches em trânsito.
- 🟢 **Lógica de três valores (Kleene)** para nulos: a semântica do `WHERE` do SQL.
- 🟢 **Códigos de saída 128 + sinal** (130 para SIGINT, 143 para SIGTERM): convenção POSIX do shell.
- 🟡 **Pseudonimização por HMAC** com segredo fora do dado: técnica reconhecida para dados pessoais, desde que o segredo seja guardado separado do destino.

## 4. Fontes externas

- Parquet, especificação do formato: https://parquet.apache.org/docs/file-format/
- Apache Arrow, formato colunar: https://arrow.apache.org/docs/format/Columnar.html
- RFC 2104, HMAC: https://www.rfc-editor.org/rfc/rfc2104
- RFC 3339, data e hora: https://www.rfc-editor.org/rfc/rfc3339
- PostgreSQL, `COPY`: https://www.postgresql.org/docs/16/sql-copy.html
- Lei 13.709/2018 (LGPD), art. 13, §4º (pseudonimização): https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm

## 5. Experimentos sugeridos (fase 7)

1. Leitura pura: `\timing` e `COPY (<query>) TO '/dev/null'` no `psql`, sobre a tabela sintética.
2. Fonte sozinha: o exemplo `pg_preview` com 4 partições, para medir linhas/s da conversão para Arrow.
3. Pipeline completa sem transforms, depois com `filter` e `select`, depois com `mask`: mostra o custo de cada etapa.
4. `/usr/bin/time -v etl run ...`: o "Maximum resident set size" confere o RSS de até 6 GB.
