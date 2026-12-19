# Impacto no legado: 001-mvp-motor-etl

> Selo 🟡 PLANEJADO. **Data:** 2026-12-19 | **Feature:** `001-mvp-motor-etl` | Gerado por `/solucao-codificacao`.
>
> Feature greenfield, sem legado pré-existente. Âncora: prd.md + specs SDD (`_cegab_rs/prd.md` e `_cegab_rs/sdd/*.md`).
>
> Observação: o repositório já tinha o esqueleto do workspace (assinaturas com `todo!()`) e a fonte PostgreSQL funcional. Só os 15 arquivos pré-existentes autorizados pelo usuário foram alterados. A fonte PostgreSQL (`crates/etl-sources/**`) não foi tocada.

## Arquivos afetados

| Arquivo afetado | Componente | Tipo | Severidade | Justificativa |
|---|---|---|---|---|
| `Cargo.toml` | workspace (todas as specs) | componente-novo | LOW | 🟡 Features `signal` (tokio) e `json` (tracing-subscriber); dependências `serde_json`, `hmac`, `sha2` e `chrono`; `anyhow` removido por não ser usado |
| `Cargo.lock` | workspace | componente-novo | LOW | 🟡 Gerado: `serde_json`, `zmij`, `tracing-serde`, `errno` e `signal-hook-registry` |
| `crates/etl-core/src/memory.rs` | `sdd/pool-memoria.md` | componente-novo | MEDIUM | 🟡 Pool de memória implementado (FIFO, `resize`, `try_resize`, `peak`); código concorrente no caminho de todo batch |
| `crates/etl-core/src/runtime.rs` | `sdd/runtime-execucao.md` | componente-novo | MEDIUM | 🟡 Runtime implementado; API pública ajustada: `Pipeline.transforms` passa a `Vec<Arc<dyn Transform>>`, e entram `run_with_pool`, `ExecConfig::validate`, `progress_interval` e `peak_memory_bytes` |
| `crates/etl-core/tests/support/mod.rs` (novo) | `sdd/runtime-execucao.md` | componente-novo | LOW | 🟡 Dublês de teste (`MemSource`, `RecordingSink`) |
| `crates/etl-core/tests/runtime.rs` (novo) | `sdd/runtime-execucao.md` | componente-novo | LOW | 🟡 18 testes do runtime |
| `crates/etl-transforms/Cargo.toml` | `sdd/transforms-filter-select.md` | componente-novo | LOW | 🟡 `hmac`, `sha2` e `tracing` |
| `crates/etl-transforms/src/lib.rs` | `sdd/transforms-filter-select.md` | componente-novo | LOW | 🟡 Módulos `predicate` e `mask` |
| `crates/etl-transforms/src/predicate.rs` (novo) | `sdd/transforms-filter-select.md` | componente-novo | MEDIUM | 🟡 Lexer, parser, vínculo ao schema e avaliação com lógica de três valores |
| `crates/etl-transforms/src/filter.rs` | `sdd/transforms-filter-select.md` | componente-novo | LOW | 🟡 `Filter::new` e avaliação do predicado |
| `crates/etl-transforms/src/select.rs` | `sdd/transforms-filter-select.md` | componente-novo | LOW | 🟡 Projeção e renomeação sem cópia |
| `crates/etl-transforms/src/mask.rs` (novo) | requisitos RF-24 a RF-26 (extensão de `sdd/transforms-filter-select.md`) | componente-novo | HIGH | 🟡 Mascaramento LGPD com HMAC-SHA-256; um erro aqui exporia dado pessoal em claro |
| `crates/etl-sinks/Cargo.toml` | `sdd/sink-parquet.md` | componente-novo | LOW | 🟡 `serde`, `serde_json` e `chrono` |
| `crates/etl-sinks/src/parquet.rs` | `sdd/sink-parquet.md` | componente-novo | MEDIUM | 🟡 Staging, trava por PID, commit na ordem da spec, abort e `_SUCCESS`; apaga arquivos `part-*.parquet` no destino |
| `crates/etl-sinks/tests/support/mod.rs` e `tests/parquet.rs` (novos) | `sdd/sink-parquet.md` | componente-novo | LOW | 🟡 13 testes do sink |
| `crates/etl-config/src/lib.rs` | `sdd/config-yaml.md` | componente-novo | MEDIUM | 🟡 `from_file`, `from_yaml_str`, `build`, `warnings`, erros `arquivo:linha:coluna` |
| `crates/etl-config/src/env.rs` e `src/spec.rs` (novos) | `sdd/config-yaml.md` | componente-novo | MEDIUM | 🟡 Expansão `${VAR}`, seções do YAML, faixas e senha mascarada no `Debug` |
| `crates/etl-config/tests/config.rs` (novo) | `sdd/config-yaml.md` | componente-novo | LOW | 🟡 17 testes da configuração |
| `crates/etl-cli/Cargo.toml` | `sdd/cli.md` | componente-novo | LOW | 🟡 `serde` e `serde_json`; dev-dependencies `tokio`, `tokio-postgres` e `parquet`; `anyhow` removido |
| `crates/etl-cli/src/main.rs` | `sdd/cli.md` | componente-novo | MEDIUM | 🟡 `validate` e `run`, códigos de saída, sinais e senha trocada por `***` |
| `crates/etl-cli/src/report.rs` (novo) | `sdd/cli.md` | componente-novo | LOW | 🟡 Resumos em texto e em JSON |
| `crates/etl-cli/tests/support/mod.rs`, `tests/e2e.rs` e `tests/signals.rs` (novos) | `sdd/cli.md` | componente-novo | LOW | 🟡 Testes de ponta a ponta; os que dependem de PostgreSQL só rodam com `ETL_TEST_PG_URL` |
| `examples/pipeline.yaml` | `sdd/config-yaml.md` | componente-novo | LOW | 🟡 Exemplo agora válido, com o bloco `masking` comentado |
| `examples/bench/orders_synthetic.sql` (novo) | PRD, métrica de duração (D-23) | componente-novo | LOW | 🟡 Cria a tabela nova `orders_bench`; nunca apaga dados |
| `README.md` | `sdd/cli.md` | componente-novo | LOW | 🟡 Status, uso, códigos de saída, mascaramento, layout do destino e aviso de conexão sem TLS |

## Diff conceitual por componente

- 🟡 **pool-memoria:** antes só havia assinaturas. Agora existe um orçamento em bytes compartilhado, com espera FIFO. A unidade do semáforo é adaptativa, não 1 KiB como na D-02. O novo `try_resize` deixa a leitora crescer sem esperar e evita deadlock.
- 🟡 **runtime-execucao:** `plan` e `run` foram implementados com `JoinSet` limitado a `parallelism`. A leitora e a escritora de cada partição se ligam por `mpsc`, os transforms rodam em `spawn_blocking`, há abort único na primeira falha e logs de início, partição, progresso e fim. A API pública do `Pipeline` mudou, conforme a tabela acima.
- 🟡 **transforms-filter-select:** o predicado SQL ganhou parser próprio e avaliação vetorizada com Kleene, o select passou a ser sem cópia, e entrou o `Mask`. Ele é acrescentado pela configuração depois do último transform, mascara sempre `cpf`, `email` e `telefone` e exige `ETL_MASK_SECRET` só quando há coluna a mascarar.
- 🟡 **sink-parquet:** os arquivos são preparados em `_staging` com trava por PID (trava órfã é removida). O commit apaga `_SUCCESS`, apaga os `part-*`, renomeia, remove o staging e grava `_SUCCESS`. O abort só remove o staging, e só quando a trava é desta execução.
- 🟡 **config-yaml:** a configuração é lida por serde com `deny_unknown_fields` e faixas validadas no próprio escalar, com linha e caminho. `masking.secret_env` foi removido por decisão do usuário (A005).
- 🟡 **cli:** `validate` e `run` mostram o resultado em texto ou JSON, com logs em texto ou JSON no stderr. Os códigos de saída são 0, 1, 2, 3, 130 e 143. No primeiro sinal, a CLI descarta o future de `run` e chama `sink.abort()`.

## Preservadas

Sem regras 🟢 extraídas de código existente (feature greenfield): não há `_cegab_rs/dominio.md`. O comportamento da fonte PostgreSQL (`crates/etl-sources`) não mudou.

## Modificadas

Nenhuma regra 🟢 alterada ou removida (feature greenfield).
