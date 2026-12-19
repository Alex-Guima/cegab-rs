# Roadmap: MVP do Motor ETL

> Identificador: `001-mvp-motor-etl`
> Data: `2026-12-19`
> Requirements: `_solucao_forward/001-mvp-motor-etl/requisitos.md`
> Base: `_cegab_rs/prd.md` e `_cegab_rs/sdd/*.md` (greenfield) mais o código existente do workspace
> Confidência: 🟢 CONFIRMADO, 🟡 INFERIDO, 🔴 LACUNA

## 1. Resumo da abordagem

O MVP preenche os `todo!()` dos contratos que já existem em `etl-core`, `etl-transforms`, `etl-sinks`, `etl-config` e `etl-cli`, sem mudar a forma dos traits `Source`, `Transform`, `Sink` e `SinkWriter`. A fonte PostgreSQL, que já funciona, não muda. A construção segue de baixo para cima em sete fases, cada uma testável sozinha:

1. Pool de memória.
2. Transforms `filter`, `select` e o novo `mask`.
3. Sink Parquet.
4. Runtime.
5. Configuração YAML.
6. CLI.
7. Benchmark de aceite, medido contra uma carga sintética de 100 milhões a 1 bilhão de linhas.

O mascaramento LGPD entra como um quarto transform, que a configuração acrescenta sempre no fim da cadeia; a spec dele não existia e é definida aqui, em D-12 a D-14. Antes de otimizar o motor, a fase 7 mede o tempo de leitura pura no PostgreSQL. Esse é o teste da premissa de que o gargalo está no processamento.

## 2. Princípios aplicados

Não existe `.solucao/principios.md` neste projeto. Valem as regras do `CLAUDE.md` e as restrições do PRD.

| Princípio | Como a feature se relaciona | Status |
|-----------|------------------------------|--------|
| Regra não negociável do `CLAUDE.md`: o Solucao não modifica arquivos pré-existentes do projeto | Implementar o MVP **exige editar arquivos pré-existentes**: os stubs `todo!()` são a API pública, e há `Cargo.toml` de 4 crates e `crates/etl-cli/src/main.rs`. Arquivos novos sozinhos não bastam, porque os tipos já estão declarados nesses arquivos. A lista completa está na seção 5. | **conflita**: o `/solucao-codificacao` deve pedir autorização explícita do usuário para esses arquivos antes da primeira edição |
| Mínimo de dependências externas (`_cegab_rs/prd.md#6-restrições`) | Só uma crate nova no grafo (`serde_json`, mais `tracing-serde` pela feature `json`); `hmac`, `sha2` e `chrono` já estão no `Cargo.lock` como transitivas e passam a ser diretas. Nada de DataFusion, Polars ou parser SQL. | respeita |
| Engine de execução própria (`_cegab_rs/ideation.md#alternativas-existentes`) | Kernels do Arrow usados como biblioteca; o planejamento e a execução são próprios | respeita |
| Máquina-alvo de até 6 GB e 4 vCPUs (`_cegab_rs/prd.md#6-restrições`) | Pool global mais um teto por row group; aviso de configuração acima de 6144 MB (RF-23) | respeita |

## 3. Decisões técnicas

| ID | Decisão | Justificativa | Alternativas descartadas | Confidência |
|----|---------|----------------|--------------------------|-------------|
| D-01 | Manter inalterados os traits `Source`, `Transform`, `Sink` e `SinkWriter`, e a fonte PostgreSQL | Os contratos já existem e a fonte está testada na CI; mudá-los aumenta o raio da mudança | Redesenhar os traits | 🟢 |
| D-02 | `MemoryPool` sobre um semáforo assíncrono justo (FIFO) do tokio, com permissões em blocos de 1 KiB (arredondando para cima), mais contadores atômicos de bytes exatos para `used()` e `peak()` | O semáforo do tokio já é FIFO e seguro em cancelamento; os blocos de 1 KiB contornam o limite de `u32` em `acquire_many` e suportam limites de até 64 GiB (`sdd/pool-memoria.md` RNF-02) | Mutex com fila manual de wakers; permissões em bytes (estoura `u32` acima de 4 GiB) | 🟡 |
| D-03 | `Reservation::resize` libera permissões ao encolher (`forget` mais `add_permits`) e pede a diferença ao crescer | Atende `sdd/pool-memoria.md` RF-08 sem reservar duas vezes | Nova reserva por transform | 🟡 |
| D-04 | Runtime: `JoinSet` de partições, limitado por um semáforo de `parallelism`; por partição, uma tarefa leitora e uma escritora ligadas por `mpsc` de `channel_capacity`; o batch viaja junto com a sua `Reservation` | Mapeia direto para `sdd/runtime-execucao.md` RF-04 a RF-09; descartar o `JoinSet` aborta todas as tarefas (RF-15) | `buffer_unordered` de futures (cancelamento menos explícito) | 🟢 |
| D-05 | Transforms e escrita Parquet rodam em `spawn_blocking`, um batch por vez | São CPU puro (filtro, hash, compressão zstd) e não podem travar o I/O do driver PostgreSQL (`sdd/runtime-execucao.md` RF-16) | Pool rayon dedicado (dependência nova) | 🟡 |
| D-06 | Progresso por uma tarefa de `interval` que lê contadores atômicos compartilhados (linhas lidas e gravadas, partições, pool) | Custo zero no caminho do batch; atende RF-14 | Log por batch (ruído e custo) | 🟢 |
| D-07 | Parser do predicado escrito à mão (lexer mais descida recursiva) para a gramática de `sdd/transforms-filter-select.md`; avaliação com os kernels `cmp` do Arrow contra `Scalar`, `and_kleene`, `or_kleene` e `not` (lógica de três valores) e `filter_record_batch`, que já trata nulo como falso | Sem dependências novas; a semântica de nulos do SQL (RN-05) vem pronta dos kernels Kleene | `sqlparser` (dependência pesada, contra o princípio) | 🟢 |
| D-08 | Literais convertidos no `output_schema`: inteiros via `i128` com checagem de faixa; decimais com o `parse_decimal` do Arrow na precisão e escala da coluna, com erro em caso de perda; datas via `arrow-cast` | Falha antes de mover dados (RN-04, RF-04 da spec de transforms) | Converter o literal a cada batch | 🟡 |
| D-09 | `Select::apply` monta o `RecordBatch` com clones de `ArrayRef` e um schema renomeado já calculado | Zero cópia (RF-14 da spec) | Usar `RecordBatch::project` e renomear depois (duas passadas) | 🟢 |
| D-10 | Sink Parquet com `ArrowWriter`, propriedades `set_compression` (zstd padrão), `set_max_row_group_row_count` e `set_max_row_group_bytes` **nativos do parquet 60.2** | O crate já fecha o row group por tamanho estimado; não é preciso medir `in_progress_size()` à mão (`sdd/sink-parquet.md` RF-03) | Flush manual por `in_progress_size()` | 🟢 |
| D-11 | Trava do destino em `<dir>/_staging/.lock` (criação exclusiva, com o PID dentro); uma trava cujo PID não existe mais em `/proc` é considerada órfã e removida | Sem isso, um processo morto por OOM ou `kill -9` bloquearia todas as noites seguintes (`sdd/sink-parquet.md` EC-07) | `flock` (exige `libc` direto ou outra crate) | 🟡 |
| D-12 | Mascaramento como `etl-transforms::mask::Mask`, um `Transform` que a configuração acrescenta **sempre por último**, com as colunas fixas `cpf`, `email` e `telefone` (sem diferenciar maiúsculas) mais as declaradas em `masking.columns` | Nenhum transform posterior pode reexpor a coluna (RN-07, RF-25); usa o trait existente | Mascarar dentro do sink (acopla LGPD ao Parquet) | 🟡 |
| D-13 | HMAC-SHA-256 com as crates `hmac` 0.13 e `sha2` 0.11, já presentes no `Cargo.lock`; valor convertido para texto pelo `cast` do Arrow, digest em hexadecimal minúsculo; a coluna sai como `Utf8` com a mesma nulabilidade | Já fazem parte do grafo de dependências (via `tokio-postgres`), então não entra código novo; determinístico com o mesmo segredo (RF-24) | Implementar SHA-256 à mão (risco criptográfico) | 🟡 |
| D-14 | Segredo em `ETL_MASK_SECRET`, com mínimo de 32 caracteres, validado em `build()`; o segredo nunca entra em `Debug` nem em mensagens | RF-26, RN-06 | Segredo no YAML | 🟡 |
| D-15 | Configuração com `serde`: `deny_unknown_fields` em todas as structs, enums com `#[serde(tag = "type")]` e faixas validadas por tipos limitados no próprio `Deserialize`, para que o erro saia com linha e coluna | `serde_yaml_ng` informa a posição só nos erros de deserialização; validar depois perderia a linha (RF-02 do requisitos) | Validar faixas depois do parse (sem linha) | 🟡 |
| D-16 | `${VAR}` expandida durante a deserialização dos campos de texto (`deserialize_with`), não sobre o texto bruto | Mantém a posição no erro de variável ausente e não quebra YAML com `:` ou `#` (`sdd/config-yaml.md` D-log) | Expandir o texto antes do parse; expandir sobre o `Value` (perde posição) | 🟡 |
| D-17 | Erros estruturais do YAML saem um por vez (limitação do serde); só as validações entre campos (por exemplo, a soma de memória) são agregadas | O serde para no primeiro erro; agregar exigiria parse em duas passadas | Parser próprio de YAML | 🟡 |
| D-18 | Senha mascarada em `Debug` do `SourceSpec` e, como defesa extra, a CLI troca qualquer ocorrência literal da senha por `***` na mensagem final de erro | Mensagens do driver podem ecoar a string de conexão (RN-06, RF-20) | Confiar só no driver | 🟡 |
| D-19 | Códigos de saída: `EtlError::Config` → 2; `EtlError::Source` levantado em `plan` → 3; demais erros em `run` → 1; sinais → 130/143. Sinais via `tokio::signal` (feature `signal`); no sinal, a CLI descarta o future de `run` e chama `pipeline.sink.abort()` | `Pipeline.sink` já é campo público; atende `sdd/cli.md` RF-05 e RF-06 sem mudar o runtime | Sinal tratado dentro do runtime | 🟢 |
| D-20 | `serde_json` como dependência direta (stdout `--format json` e `_SUCCESS`) e feature `json` no `tracing-subscriber` | É a única crate nova; escrever JSON à mão arrisca escape incorreto | JSON manual | 🟡 |
| D-21 | `chrono` (já transitiva via `arrow`) para `finished_at` em RFC 3339 | Evita formatar data à mão | `humantime` (nova) | 🟢 |
| D-22 | Testes: unitários por crate; testes de ponta a ponta com PostgreSQL atrás de `ETL_TEST_PG_URL`, no mesmo padrão de `crates/etl-sources/tests/postgres.rs`; leitura de volta dos arquivos com o leitor do próprio crate `parquet`. A compatibilidade com pyarrow fica manual, no `onboarding.md` | Não acrescenta Python à CI | Python e pyarrow na CI | 🟡 |
| D-23 | Benchmark de aceite com tabela sintética (`generate_series`) de 100 milhões de linhas (cerca de 10 GB) na CI local e 1 bilhão de linhas em homologação; o primeiro passo mede só a leitura (`COPY (query) TO '/dev/null'`) | Valida a premissa do gargalo antes de otimizar (`_cegab_rs/ideation.md#premissas-a-validar`) | Medir só o motor | 🟡 |

## 4. Premissas

Não há `[DÚVIDA]` aberta no `requisitos.md`. As premissas 🟡 abaixo vêm da seção 10 do requisitos e das decisões deste plano.

| Premissa | Origem (`requisitos.md` seção) | Risco se errada |
|----------|----------------------------------|-----------------|
| A tabela exata da carga de referência é escolhida em homologação, dentro de 100 milhões a 1 bilhão de linhas | 10 | O benchmark sintético não reproduz a distribuição real de chaves |
| O segredo de mascaramento fica em `ETL_MASK_SECRET`, com pelo menos 32 caracteres | 10 | Só renomear a variável; baixo |
| `cpf`, `email` e `telefone` são reconhecidas pelo nome de saída, sem diferenciar maiúsculas | 10 | Coluna pessoal com outro nome (`documento`) escapa sem declaração no YAML |
| Uma coluna mascarada passa a ter tipo texto no destino | 10 | Consumidores que esperam o tipo numérico em `telefone` quebram |
| O gargalo está no processamento, não no PostgreSQL | 10 e `_cegab_rs/ideation.md` | A meta de 4 h fica inalcançável só com o motor; a fase 7 mede isso primeiro |
| A conexão com o PostgreSQL roda sem TLS (`NoTls`, código existente) dentro da rede interna | Não coberta; detectada neste plano | Credenciais e dados trafegam em claro; ver R-06 |

## 5. Delta arquitetural

O cenário é greenfield, sem `arquitetura.md`. As referências apontam para as specs SDD e para os arquivos do workspace.

| Componente | Arquivo de origem no legado | Tipo de mudança | Resumo |
|------------|------------------------------|-----------------|--------|
| `MemoryPool`, `Reservation` | `crates/etl-core/src/memory.rs`; `_cegab_rs/sdd/pool-memoria.md` | regra-alterada (stub preenchido) e contrato-alterado | Implementa `new` e `reserve`; acrescenta `try_reserve`, `used`, `limit`, `peak`, `Reservation::size` e `resize` |
| `Pipeline`, `ExecConfig`, `RunStats` | `crates/etl-core/src/runtime.rs`; `_cegab_rs/sdd/runtime-execucao.md` | regra-alterada e contrato-alterado | Implementa `plan` e `run`; `ExecConfig` ganha `progress_interval`; `RunStats` ganha `peak_memory_bytes` |
| `Filter` | `crates/etl-transforms/src/filter.rs`; `_cegab_rs/sdd/transforms-filter-select.md` | regra-alterada | Parser, validação e avaliação vetorizada |
| `Select` | `crates/etl-transforms/src/select.rs` | regra-alterada | Projeção e renomeação sem cópia |
| `Mask` | `crates/etl-transforms/src/mask.rs` (**novo**) | componente-novo | HMAC-SHA-256 por coluna (D-12 a D-14) |
| `etl-transforms` (lib e manifesto) | `crates/etl-transforms/src/lib.rs`, `crates/etl-transforms/Cargo.toml` | contrato-alterado | `pub mod mask`; dependências `hmac`, `sha2` |
| `ParquetSink`, `ParquetWriter`, `ParquetOptions` | `crates/etl-sinks/src/parquet.rs`; `_cegab_rs/sdd/sink-parquet.md` | regra-alterada e contrato-alterado | Staging, trava, commit com `_SUCCESS` e abort; construtor `ParquetSink::new` |
| `etl-sinks` (manifesto) | `crates/etl-sinks/Cargo.toml` | contrato-alterado | `serde_json`, `chrono` |
| `PipelineSpec` e specs filhas | `crates/etl-config/src/lib.rs` (mais módulos novos `spec.rs`, `env.rs`); `_cegab_rs/sdd/config-yaml.md` | regra-alterada e componente-novo | Formato YAML v1, expansão de variáveis, mascaramento, `build` |
| `etl-config` (manifesto) | `crates/etl-config/Cargo.toml` | contrato-alterado | Sem crate nova; feature `postgres` de `etl-sources` explícita |
| `etl` (binário) | `crates/etl-cli/src/main.rs` (mais `report.rs`, novo); `_cegab_rs/sdd/cli.md` | regra-alterada | `validate`, `run`, sinais, códigos de saída, saída JSON |
| `etl-cli` (manifesto) | `crates/etl-cli/Cargo.toml` | contrato-alterado | Tokio `signal`; `tracing-subscriber` `json`; `serde`, `serde_json` |
| Manifesto do workspace | `Cargo.toml` | contrato-alterado | `serde_json`, `hmac`, `sha2`, `chrono` em `[workspace.dependencies]`; features `signal` do tokio e `json` do `tracing-subscriber` |
| Exemplo de pipeline | `examples/pipeline.yaml` | regra-alterada | Remover o comentário "(not parsed yet)" e acrescentar o bloco opcional `masking` comentado |
| README | `README.md` | regra-alterada | Atualizar a tabela de status e documentar `etl validate`/`etl run` |

**Arquivos pré-existentes que serão editados** (exigem autorização, ver seção 2): `Cargo.toml`, `crates/etl-core/src/memory.rs`, `crates/etl-core/src/runtime.rs`, `crates/etl-transforms/Cargo.toml`, `crates/etl-transforms/src/lib.rs`, `crates/etl-transforms/src/filter.rs`, `crates/etl-transforms/src/select.rs`, `crates/etl-sinks/Cargo.toml`, `crates/etl-sinks/src/parquet.rs`, `crates/etl-config/Cargo.toml`, `crates/etl-config/src/lib.rs`, `crates/etl-cli/Cargo.toml`, `crates/etl-cli/src/main.rs`, `examples/pipeline.yaml`, `README.md`, `Cargo.lock` (gerado).

**Arquivos que não mudam:** `crates/etl-core/Cargo.toml` (a feature `rt`, usada por `spawn_blocking`, já vem de `rt-multi-thread`), `crates/etl-core/src/{source,sink,transform,error,lib}.rs` (exceto, se necessário, um `pub use` novo em `lib.rs`), `crates/etl-sources/**`, `.github/workflows/*`.

## 6. Delta no modelo de dados

- Resumo das mudanças: não há banco próprio. O modelo de dados do MVP é formado por quatro artefatos:
  - o formato do arquivo de pipeline (YAML v1, com o novo bloco `masking`);
  - o layout do diretório de destino (`part-NNNNN.parquet`, `_SUCCESS` em JSON, `_staging/` com `.lock`);
  - o mapeamento de tipos PostgreSQL → Arrow → Parquet, mais a regra de que uma coluna mascarada vira `Utf8`;
  - as mudanças de structs públicas: `ExecConfig`, `RunStats` e as novas `ParquetOptions`.
- Detalhe completo em: `_solucao_forward/001-mvp-motor-etl/data-delta.md`

## 7. Delta de contratos externos

| Contrato | Tipo | Arquivo de detalhe |
|----------|------|--------------------|
| Arquivo de pipeline YAML v1 | arquivo | `_solucao_forward/001-mvp-motor-etl/interfaces/pipeline-yaml.md` |
| CLI `etl` (argumentos, stdout, stderr, códigos de saída) | processo | `_solucao_forward/001-mvp-motor-etl/interfaces/cli-etl.md` |
| Diretório de destino Parquet e `_SUCCESS` | arquivo | `_solucao_forward/001-mvp-motor-etl/interfaces/destino-parquet.md` |

## 8. Plano de migração

A migração é do script pandas para o `etl`. Não há dados a converter.

1. Fases 1 a 6 concluídas, com `cargo fmt`, `clippy -D warnings` e `cargo test --workspace` verdes na CI.
2. Fase 7 em homologação: medir a leitura pura no PostgreSQL e depois a carga sintética de 1 bilhão de linhas na máquina de 6 GB e 4 vCPUs. Se a leitura pura passar de 4 h, parar e reabrir o pushdown e o paralelismo de leitura antes de seguir.
3. Escrever o YAML da carga real, rodar `etl validate` e conferir o schema e o mascaramento de `cpf`, `email` e `telefone`.
4. Agendar `etl run` em paralelo ao script pandas por 3 noites, com destinos separados; comparar contagem de linhas, duração e pico de memória.
5. Apontar os consumidores para o destino do `etl` e desligar o agendamento do pandas, que fica disponível para rollback por 30 dias.

## 9. Riscos e mitigações

| Risco | Impacto | Probabilidade | Mitigação |
|-------|---------|---------------|-----------|
| R-01: o gargalo está no PostgreSQL ou na rede | alto | médio | Fase 7 começa por `COPY (query) TO '/dev/null'`; se passar de 4 h, o motor não resolve sozinho |
| R-02: `partitions()` roda `min/max` sobre a query inteira, o que pode ser uma varredura completa de 1 bilhão de linhas antes da carga | médio | alto | Medir na fase 7; com índice na coluna de partição e query simples, o PostgreSQL usa o índice; senão, abrir feature para limites informados no YAML |
| R-03: chaves com distribuição desigual deixam uma partição muito maior que as outras | médio | médio | `parallelism × 4` partições (sdd runtime D-log); medir o tempo por partição no log |
| R-04: a conexão roda sem TLS (`NoTls`) | alto (LGPD) | alto | Registrar como lacuna de segurança; a primeira evolução pós-MVP é TLS na fonte; até lá, só rede interna |
| R-05: o custo do HMAC em 3 colunas × 1 bilhão de linhas | médio | baixo | Cerca de 3 bilhões de hashes divididos em 4 núcleos; medir na fase 7; o hash roda em `spawn_blocking` em paralelo |
| R-06: edição de arquivos pré-existentes, contra a regra do `CLAUDE.md` | alto | certo | Autorização explícita do usuário para a lista da seção 5 antes do `/solucao-codificacao` |
| R-07: `get_array_memory_size()` conta buffers compartilhados duas vezes e superestima o uso | baixo | médio | Superestimar é seguro para a meta; documentar no log que o pico do pool é um teto |
| R-08: memória fora do pool (driver PostgreSQL, row groups) faz o RSS passar de 6 GB | alto | médio | Teto de row group por writer; RF-23 avisa; a fase 7 mede o RSS máximo (`/usr/bin/time -v`) |
| R-09: diferença de tipos entre o Parquet do `etl` e o do pandas quebra consumidores | médio | médio | Comparar os schemas na migração (passo 4); documentar o mapeamento em `data-delta.md` |

## 10. Critério de pronto

- [ ] Todas as ações do `actions.md` marcadas `[X]`
- [ ] `cargo fmt --check`, `cargo clippy --workspace --all-targets -- -D warnings` e `cargo test --workspace` verdes, inclusive com `ETL_TEST_PG_URL`
- [ ] Os 23 cenários Gherkin do `requisitos.md` cobertos por testes automatizados ou por um passo do `onboarding.md`
- [ ] Benchmark da fase 7 registrado: leitura pura, duração total, linhas/s, pico do pool e RSS máximo
- [ ] `cross-check.md` (se executado) sem CRITICAL nem HIGH
- [ ] `regression-watch.md` gerado
- [ ] Re-extração solucao executada e sem regressão vermelha (recomendado, não obrigatório)

## 11. Histórico de alterações

| Data | Alteração | Autor |
|------|-----------|-------|
| 2026-12-19 | Versão inicial gerada por `/solucao-plano` | solucao |
