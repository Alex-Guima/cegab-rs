# Actions: MVP do Motor ETL

> Identificador: `001-mvp-motor-etl`
> Data: `2026-12-19`
> Roadmap: `_solucao_forward/001-mvp-motor-etl/roadmap.md`
> Specs: `_cegab_rs/sdd/*.md` | Contratos: `interfaces/*.md` | Dados: `data-delta.md`

## Resumo

| Métrica | Valor |
|---------|-------|
| Total de ações | 38 |
| Paralelizáveis (`[//]`) | 18 |
| Maior cadeia de dependência | 11 (T001 → T002 → T005 → T011 → T012 → T013 → T014 → T029 → T032 → T033 → T034) |

### Pré-condições para o `/solucao-codificacao`

1. 🔴 **Autorização do usuário** para editar estes arquivos pré-existentes (roadmap, seção 2 e R-06): `Cargo.toml`, `crates/etl-transforms/Cargo.toml`, `crates/etl-sinks/Cargo.toml`, `crates/etl-cli/Cargo.toml`, `crates/etl-core/src/memory.rs`, `crates/etl-core/src/runtime.rs`, `crates/etl-transforms/src/lib.rs`, `crates/etl-transforms/src/filter.rs`, `crates/etl-transforms/src/select.rs`, `crates/etl-sinks/src/parquet.rs`, `crates/etl-config/src/lib.rs`, `crates/etl-cli/src/main.rs`, `examples/pipeline.yaml`, `README.md` e `Cargo.lock` (gerado). Sem ela, só as ações que criam arquivos novos podem rodar.
2. Toda ação de núcleo inclui os testes unitários do próprio arquivo (`#[cfg(test)]`), cobrindo os critérios de aceite citados. Cada ação termina com `cargo build` e `cargo test` do crate afetado verdes.
3. Mensagens novas para o usuário (erros da configuração, da CLI e dos transforms) seguem os textos das specs, em português. As mensagens em inglês que já existem (por exemplo, em `etl-sources`) não são alteradas.

## Fase 1, Preparação

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T001 | Acrescentar a `[workspace.dependencies]` as crates `serde_json = "1"`, `hmac = "0.13"`, `sha2 = "0.11"` e `chrono` (versão do lock, sem features padrão, com `clock`); incluir `signal` nas features do `tokio` e `json` nas do `tracing-subscriber` (D-13, D-19, D-20, D-21) | - | - | `Cargo.toml` | 🟡 | [X] |
| T002 | Acrescentar `hmac` e `sha2` (workspace) às dependências de `etl-transforms` | T001 | [//] | `crates/etl-transforms/Cargo.toml` | 🟡 | [X] |
| T003 | Acrescentar `serde` (com derive), `serde_json` e `chrono` às dependências de `etl-sinks` (os testes usam diretórios únicos em `std::env::temp_dir()`, sem crate nova) | T001 | [//] | `crates/etl-sinks/Cargo.toml` | 🟡 | [X] |
| T004 | Acrescentar `serde` e `serde_json` às dependências de `etl-cli`; em `[dev-dependencies]`, `tokio-postgres` e `tokio` (workspace) para as fixtures de ponta a ponta | T001 | [//] | `crates/etl-cli/Cargo.toml` | 🟡 | [X] |
| T005 | Registrar `pub mod predicate;` e `pub mod mask;` em `lib.rs` e criar os dois arquivos com o cabeçalho de módulo (doc comment) e sem lógica, mantendo o crate compilando | T002 | [//] | `crates/etl-transforms/src/lib.rs` (cria `predicate.rs`, `mask.rs`) | 🟢 | [X] |

## Fase 2, Testes

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T006 | Criar dublês de teste do runtime: `MemSource` (N partições, batches configuráveis, falha injetável, contador de `read`, schema alterável no 2º batch) e `RecordingSink` (conta `open`, `commit` e `abort`, escrita lenta e falha injetáveis) | - | [//] | `crates/etl-core/tests/support/mod.rs` (novo) | 🟢 | [X] |
| T007 | Criar helper de teste que lê de volta um diretório Parquet com o leitor do crate `parquet` (schema, número de row groups, linhas e valores por coluna) e que gera diretórios temporários únicos | T003 | [//] | `crates/etl-sinks/tests/support/mod.rs` (novo) | 🟢 | [X] |
| T008 | Criar fixture de ponta a ponta: pula o teste quando `ETL_TEST_PG_URL` não estiver definida; cria a tabela `etl_e2e_orders` (id, customer_id, `numeric(12,2)` com nulos, `timestamptz`, cpf, email, telefone); escreve YAMLs temporários; localiza o binário `etl` via `env!("CARGO_BIN_EXE_etl")` | T004 | [//] | `crates/etl-cli/tests/support/mod.rs` (novo) | 🟢 | [X] |

## Fase 3, Núcleo

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T009 | Implementar `MemoryPool::new`, `reserve`, `try_reserve`, `used`, `limit`, `peak` e `Reservation::size` com `Drop`, sobre semáforo FIFO com permissões de 1 KiB e contadores atômicos de bytes exatos; erro imediato para pedido acima do limite (D-02; `sdd/pool-memoria.md` RF-01 a RF-07, RF-09 a RF-11, EC-01, EC-05) | - | - | `crates/etl-core/src/memory.rs` | 🟡 | [X] |
| T010 | Implementar `Reservation::resize` (encolher devolve permissões; crescer aguarda ou falha) e testes de cancelamento seguro (future de `reserve` descartado não vaza bytes) e de estresse com 64 tarefas (D-03; `sdd/pool-memoria.md` RF-08, RNF-03, RNF-04, EC-02, EC-03) | T009 | - | `crates/etl-core/src/memory.rs` | 🟡 | [X] |
| T011 | Implementar lexer e parser de descida recursiva da gramática do predicado, gerando a AST `Expr`, com erro `EtlError::Transform` que informa a posição do caractere (D-07; `sdd/transforms-filter-select.md` 6.1, RF-01, EC-01, EC-03) | T005 | [//] | `crates/etl-transforms/src/predicate.rs` | 🟢 | [X] |
| T012 | Implementar a vinculação da AST ao schema: colunas existentes (lista das disponíveis no erro), compatibilidade de tipos e conversão de literais sem perda (inteiro por faixa, decimal na precisão e escala da coluna, data e timestamp em UTC) (D-08; RF-02 a RF-07, EC-02, EC-04 a EC-06) | T011 | - | `crates/etl-transforms/src/predicate.rs` | 🟡 | [X] |
| T013 | Implementar a avaliação vetorizada da AST vinculada em `BooleanArray`, com kernels `cmp` contra `Scalar`, `and_kleene`, `or_kleene`, `not` e `is_null`/`is_not_null` (lógica de três valores) (D-07; RF-08, RN-05) | T012 | - | `crates/etl-transforms/src/predicate.rs` | 🟢 | [X] |
| T014 | Implementar `Filter`: `output_schema` interpreta e vincula o predicado uma vez (cache em `OnceLock`) e devolve o schema de entrada; `apply` avalia, aplica `filter_record_batch` e retorna `None` sem linhas ou com batch vazio; `apply` antes de `output_schema` é erro (RF-01 a RF-09, RF-15; RNF-01) | T013 | - | `crates/etl-transforms/src/filter.rs` | 🟢 | [X] |
| T015 | Implementar `Select`: schema na ordem de `columns`, renomeado, com tipo, nulabilidade e metadados preservados; erro para coluna inexistente, nome de saída duplicado e lista vazia; `apply` com clone de `ArrayRef`, sem cópia, e `None` para batch vazio (D-09; RF-10 a RF-15) | - | [//] | `crates/etl-transforms/src/select.rs` | 🟢 | [X] |
| T016 | Implementar `Mask`: colunas fixas `cpf`, `email`, `telefone` (sem diferenciar maiúsculas) mais as extras; erro para extra ausente da saída e para coluna `Binary`; `output_schema` troca o tipo das mascaradas por `Utf8` com a mesma nulabilidade; `apply` converte para texto (`cast`) e grava o hex minúsculo do HMAC-SHA-256, mantendo os nulos; o segredo nunca aparece no `Debug` (D-12 a D-14; requisitos RF-24, RF-25, RN-07) | T005 | [//] | `crates/etl-transforms/src/mask.rs` | 🟡 | [X] |
| T017 | Implementar `ParquetOptions` (compressão, linhas e bytes por row group, nome da pipeline para o `_SUCCESS`) e `ParquetSink::new`; na primeira chamada de `open` da execução, validar que `<dir>` não é arquivo, criar `<dir>/_staging`, obter a trava `.lock` com o PID (removendo a órfã cujo PID não existe em `/proc`) e limpar o restante do staging (D-11; `sdd/sink-parquet.md` RF-01, RF-12, EC-02, EC-03, EC-07) | T003 | [//] | `crates/etl-sinks/src/parquet.rs` | 🟡 | [X] |
| T018 | Implementar `ParquetWriter` (`SinkWriter`): cria `part-NNNNN.parquet` em `_staging` só no primeiro `write`; usa `ArrowWriter` com `set_compression`, `set_max_row_group_row_count` e `set_max_row_group_bytes`; escrita e `close` em `spawn_blocking`; `close` sem nenhum `write` não cria arquivo; acumula linhas e arquivos em contadores do sink (D-05, D-10; RF-02 a RF-05, RF-09 a RF-11) | T017 | - | `crates/etl-sinks/src/parquet.rs` | 🟢 | [X] |
| T019 | Implementar `commit` na ordem da spec (apaga `_SUCCESS`, apaga `part-*.parquet` antigos, renomeia os do staging, remove `_staging` e a trava, cria `_SUCCESS` em JSON com `pipeline`, `finished_at` RFC 3339 UTC, `files` e `rows`) e `abort` (remove só `_staging`), sem tocar em arquivos alheios (D-21; RF-06 a RF-08, EC-04, EC-05) | T018 | - | `crates/etl-sinks/src/parquet.rs` | 🟢 | [X] |
| T020 | Escrever os testes de integração do sink: volta de `Decimal128(12,2)` e `Timestamp(µs, UTC)`; 3 row groups com 2500 linhas e limite de 1000; 8 writers concorrentes; abort preserva byte a byte a carga anterior; commit substitui 16 arquivos por 12; trava viva recusa e trava órfã é removida | T019, T007 | - | `crates/etl-sinks/tests/parquet.rs` (novo) | 🟢 | [X] |
| T021 | Acrescentar `ExecConfig::progress_interval` e `RunStats::peak_memory_bytes`; validar `ExecConfig` (`EtlError::Config` com o nome do campo); implementar `Pipeline::plan` encadeando `source.schema()` e o `output_schema` de cada transform, sem ler linhas (`sdd/runtime-execucao.md` RF-01 a RF-03) | T009 | - | `crates/etl-core/src/runtime.rs` | 🟢 | [X] |
| T022 | Implementar o caminho feliz de `Pipeline::run`: `plan`, `MemoryPool`, `partitions(parallelism × 4)`, `JoinSet` limitado a `parallelism`; por partição, `sink.open`, uma tarefa leitora (reserva, transforms em `spawn_blocking`, `resize`, verificação de schema, descarte em `None`) e uma escritora (`write`, depois libera a reserva, `close`) ligadas por `mpsc` de `channel_capacity`; `commit` único e `RunStats` (D-04, D-05; RF-04 a RF-10, RF-12, RF-16; EC-04) | T021, T010 | - | `crates/etl-core/src/runtime.rs` | 🟢 | [X] |
| T023 | Implementar o caminho de falha de `run`: na primeira falha, cancelar as demais partições, chamar `abort` uma única vez e devolver o primeiro erro prefixado com `partição N`; pânico vira `EtlError::Execution`; falha no `commit` chama `abort`; falha no `abort` vai para log `error` e preserva o erro original; descartar o future encerra todas as tarefas (RF-11, RF-15; EC-01 a EC-03, EC-05 a EC-08) | T022 | - | `crates/etl-core/src/runtime.rs` | 🟢 | [X] |
| T024 | Implementar os logs `tracing`: início (nome, partições, parallelism, limite do pool, `warn` com partição única), fim de partição (índice, linhas, batches, duração), fim de execução (`RunStats` e pico do pool) e uma tarefa de progresso a cada `progress_interval`, lendo contadores atômicos (D-06; RF-13, RF-14; fluxo alternativo A) | T023 | - | `crates/etl-core/src/runtime.rs` | 🟢 | [X] |
| T025 | Escrever os testes do runtime com os dublês: nunca mais de 4 partições ativas com 16; pico do pool de no máximo 10 MB com escritor lento; filter que elimina tudo; schema divergente no 2º batch; falha na partição 3 com 1 abort e 0 commit; zero partições; future descartado zera `pool.used()`; contagem de logs | T024, T006 | - | `crates/etl-core/tests/runtime.rs` (novo) | 🟢 | [X] |
| T026 | Implementar a expansão `${VAR}` como função `deserialize_with` para campos de texto, com `$${` como escape e erro que cita a variável ausente (preservando a posição do serde) (D-16; `sdd/config-yaml.md` RF-05, RF-06) | - | [//] | `crates/etl-config/src/env.rs` (novo) | 🟡 | [X] |
| T027 | Definir as structs `ExecutionSpec`, `SourceSpec`, `TransformSpec`, `SinkSpec` e `MaskingSpec` com `deny_unknown_fields`, enums com `tag = "type"`, padrões e tipos limitados que validam faixa no `Deserialize`; `Debug` do `SourceSpec` com a senha mascarada; mensagem própria para `masking.exclude` (D-15, D-17, D-18; tabela de formato em `interfaces/pipeline-yaml.md`) | T026 | - | `crates/etl-config/src/spec.rs` (novo) | 🟡 | [X] |
| T028 | Completar `PipelineSpec`: `from_file` e `from_yaml_str` (aceitam BOM, guardam `base_dir`, erro no formato `arquivo:linha:coluna: campo: mensagem`), parse de `origem as destino` com erro por índice (`transforms[1].columns[2]`), checagem de query com `;` final e de URL `postgres://`, e `warnings()` para memória acima de 6144 MB (RF-01 a RF-04, RF-07, RF-10 a RF-12; EC-01 a EC-07) | T027 | - | `crates/etl-config/src/lib.rs` | 🟡 | [X] |
| T029 | Implementar `PipelineSpec::build`: `PostgresSource::new`, transforms na ordem do YAML, `Mask` acrescentado por último com o segredo de `masking.secret_env` (erro sem segredo ou com menos de 32 caracteres), `ParquetSink::new` com `path` resolvido a partir de `base_dir` e `ExecConfig` com MB convertidos em bytes, sem abrir conexão (RF-08, RF-09; requisitos RF-25, RF-26) | T028, T014, T015, T016, T017, T021 | - | `crates/etl-config/src/lib.rs` | 🟡 | [X] |
| T030 | Escrever os testes da configuração: `examples/pipeline.yaml` aceito; padrões aplicados; campo desconhecido com linha; `memory_limit_mb: 0`; variável ausente; `$${`; `path` relativo ao YAML; `masking.exclude` recusado; segredo ausente; `Debug` sem senha; `build` com o PostgreSQL desligado | T029 | - | `crates/etl-config/tests/config.rs` (novo) | 🟢 | [X] |

## Fase 4, Integração

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T031 | Ampliar os argumentos da CLI (`--format text\|json` em `validate` e `run`, `--log-format text\|json`, `--quiet` em `run`) e inicializar o `tracing-subscriber` em stderr, com `RUST_LOG` (padrão `info`) e formato texto ou JSON (`sdd/cli.md` RF-08, RF-09) | T004 | [//] | `crates/etl-cli/src/main.rs` | 🟢 | [X] |
| T032 | Implementar `etl validate`: `from_file`, `build`, `plan`; imprimir em stdout o resumo e o schema (texto ou JSON com `masked_columns` e `warnings`); avisos em stderr; mapear erros para os códigos 2 e 3 (D-19; `sdd/cli.md` RF-01 a RF-03, RF-05, RF-10, RF-11) | T031, T029 | - | `crates/etl-cli/src/main.rs` (cria `report.rs`) | 🟢 | [X] |
| T033 | Implementar `etl run`: validação como em T032, execução com `tokio::select!` entre `run` e SIGINT/SIGTERM (no sinal, descartar o future, chamar `sink.abort()` e sair com 130 ou 143; segundo sinal sai de imediato); resumo em texto ou JSON (`RunReport`); códigos 0, 1, 2 e 3; troca da senha literal por `***` em toda mensagem final; stdout fechado não causa pânico (D-18, D-19; RF-04 a RF-07, RF-10; EC-01 a EC-06) | T032, T024, T019 | - | `crates/etl-cli/src/main.rs` | 🟢 | [X] |
| T034 | Escrever os testes de ponta a ponta com PostgreSQL: `validate` do exemplo (schema e código 0); `run` (arquivos, `_SUCCESS` com `rows` igual à contagem na origem); `cpf`, `email` e `telefone` com hex de 64 caracteres e nulos preservados; códigos 2 (YAML inválido, variável ausente, segredo ausente) e 3 (porta sem banco); senha ausente de stdout e stderr; segunda execução simultânea recusada | T033, T008 | [//] | `crates/etl-cli/tests/e2e.rs` (novo) | 🟢 | [X] |
| T035 | Escrever o teste de sinal: iniciar `etl run` sobre uma tabela de 1 milhão de linhas, enviar SIGTERM depois do primeiro log de progresso, conferir saída em menos de 30 s com código 143, `_staging` removido e carga anterior idêntica | T033, T008 | [//] | `crates/etl-cli/tests/signals.rs` (novo) | 🟡 | [X] |

## Fase 5, Polimento

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T036 | Atualizar o exemplo: tirar "(not parsed yet)" do comentário e acrescentar o bloco `masking` comentado, mantendo o arquivo válido para o teste de T030 | T029 | [//] | `examples/pipeline.yaml` | 🟢 | [X] |
| T037 | Atualizar o README: tabela de status, uso de `etl validate` e `etl run`, códigos de saída, mascaramento LGPD com `ETL_MASK_SECRET`, layout do destino e o aviso de conexão sem TLS (roadmap R-04) | T033 | [//] | `README.md` | 🟢 | [X] |
| T038 | Criar os artefatos do benchmark de aceite: script SQL da tabela sintética parametrizável (1 milhão, 100 milhões ou 1 bilhão de linhas, com índice na chave) e o registro `benchmark.md` com o procedimento do `onboarding.md` (seção 8) e uma tabela de resultados a preencher; a execução em homologação é manual (D-23) | T033 | [//] | `examples/bench/orders_synthetic.sql` (novo; cria também `_solucao_forward/001-mvp-motor-etl/benchmark.md`) | 🟡 | [X] |

## Notas de execução

<!--
Reservado para /solucao-codificacao registrar avisos ou observações que surgiram durante a execução.
-->

- Nota da decomposição: o `crates/etl-config/Cargo.toml` listado no roadmap (seção 5) não precisa mudar. A feature `postgres` já é padrão em `etl-sources`, e `serde` e `serde_yaml_ng` já estão declarados. Um arquivo pré-existente a menos para editar.
- Nota da decomposição: o `_SUCCESS` precisa do nome da pipeline, que a `sdd/sink-parquet.md` não passa para o sink. O nome vai em `ParquetOptions` (T017), o que estende a struct definida na spec.

- 🟡 **Pool com unidade adaptativa (desvio de D-02):** o semáforo do `MemoryPool` conta unidades de `ceil(limite / u32::MAX)` bytes (no mínimo 1 byte), não de 1 KiB fixo. Assim o pool aceita limites de até 6 GB ou mais sem passar do máximo de permissões do tokio, e a contabilidade em bytes continua exata.
- 🟡 **`Reservation::try_resize` (novo):** quando a saída dos transforms é maior que a reserva (por exemplo, no mascaramento), a leitora tenta crescer sem esperar. Se não conseguir, libera a reserva e entra de novo na fila pelo tamanho total. Assim nenhuma leitora espera segurando memória, o que evita deadlock entre partições.
- 🟡 **`masking.secret_env` removido (decisão do usuário, auditoria A005):** o segredo vem sempre de `ETL_MASK_SECRET`. A chave `masking.secret_env` gera erro de campo desconhecido, com mensagem própria. `interfaces/pipeline-yaml.md` e `interfaces/cli-etl.md` ainda citam a chave; a convergência fica para o `/solucao-sincronizar`.
- 🟡 **Segredo exigido só quando há coluna a mascarar (RF-26):** sem `ETL_MASK_SECRET` válido, `build` falha se `masking.columns` não estiver vazio. Caso contrário, o `Mask` é montado sem segredo e o `plan` falha com `EtlError::Config` (código 2, sem ler dados) assim que `cpf`, `email` ou `telefone` aparecer na saída.
- 🟡 **TLS adiado para a feature 002 (decisão do usuário):** a conexão continua `NoTls`. O README avisa, e a feature `002-tls-postgres` vem a seguir pelo pipeline. O MVP só é entregue com as duas.
- 🟡 **Testes com PostgreSQL não executados localmente:** este ambiente não tem PostgreSQL (`ETL_TEST_PG_URL` ausente, sem docker ou psql). Os testes de ponta a ponta com banco (T034) e o de sinal (T035) compilam e se pulam aqui; precisam passar no CI (postgres:16) antes da entrega. Os testes de erro sem banco (YAML inválido, variável ausente, banco inacessível com senha ocultada, códigos 2 e 3) rodaram e passaram.
- 🟡 **`Filter::new`:** o `Filter` guarda o predicado vinculado ao schema em um campo privado, então passa a ser criado por `Filter::new(predicado)`.
- 🟡 **`Pipeline.transforms` virou `Vec<Arc<dyn Transform>>`:** os transforms rodam em `spawn_blocking`, que exige valores `'static`. Entraram também `Pipeline::run_with_pool` (para observar o pool nos testes), `ExecConfig::default()` e `ExecConfig::validate()`.
- 🟡 **Leitora e escritora por partição:** são dois futures ligados pelo `mpsc` e unidos com `try_join!` dentro da tarefa da partição, não duas tarefas separadas. O trabalho de CPU (transforms e escrita Parquet) já vai para `spawn_blocking`. O cancelamento fica trivial: descartar a tarefa descarta as duas pontas.
- 🟡 **Arrow sem `chrono-tz`:** o cast de texto para `Timestamp(µs, "UTC")` não é suportado. O literal do predicado é lido como horário sem fuso (UTC) e recebe o fuso da coluna depois. No mascaramento, um `timestamptz` vira texto sem o rótulo de fuso antes do HMAC; o instante é o mesmo.
- 🟡 **Erros acumulados (RF-11 da `sdd/config-yaml.md`, parcial):** o serde para no primeiro erro de sintaxe, tipo ou faixa. Só as checagens semânticas (entradas de `select`, `sink.path`) são acumuladas, até 20. Erros dentro de um transform citam o caminho e a linha do transform (`transforms[1]`), não do campo interno, porque o enum com `tag` passa por um buffer do serde.
- 🟡 **Mensagens da CLI:** a CLI imprime a mensagem de cada variante de `EtlError` em português (`fonte '...'`, `destino '...'`, sem o prefixo `config:`) e troca a senha literal da URL, crua e decodificada, por `***`. A mensagem do driver para conexão recusada é só `error connecting to server`, sem a causa; melhorar isso exige mexer em `etl-sources`, fora desta feature (candidato para a 002).
- 🟡 **Sinal:** depois do SIGINT ou SIGTERM, a CLI espera 200 ms antes de `sink.abort()`, porque uma escrita em `spawn_blocking` já iniciada termina antes de parar, e tenta o abort de novo uma vez se ele falhar. Um segundo sinal sai de imediato com o mesmo código.
- 🟡 **Teste de execução simultânea:** usa uma trava com o PID 1 (sempre vivo) em vez de dois processos ao mesmo tempo. É determinístico e passa pelo mesmo caminho do código.
- 🟡 **Benchmark sem comando destrutivo:** `examples/bench/orders_synthetic.sql` cria a tabela nova `orders_bench` e falha se ela já existir; nunca apaga dados. `benchmark.md` usa esse nome; o `onboarding.md` (seção 8) ainda cita `orders`.
- 🟡 **Dependências:** `anyhow` foi removido do workspace e do `etl-cli`, porque não era usado, e `parquet` entrou como dev-dependency do `etl-cli`. O `Cargo.lock` ganhou `serde_json`, `zmij`, `tracing-serde`, `errno` e `signal-hook-registry`.

## Histórico de alterações

| Data | Alteração | Autor |
|------|-----------|-------|
| 2026-12-19 | Versão inicial gerada por `/solucao-pendencia` | solucao |
| 2026-12-19 | `/solucao-codificacao`: 38 de 38 ações concluídas; notas de execução registradas | solucao |
