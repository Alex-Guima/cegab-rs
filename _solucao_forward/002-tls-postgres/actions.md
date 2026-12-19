# Actions: Conexão TLS com o PostgreSQL na fonte do Motor ETL

> Identificador: `002-tls-postgres`
> Data: `2026-12-19`
> Roadmap: `_solucao_forward/002-tls-postgres/roadmap.md`
> Selo 🟡 PLANEJADO. Confidência herdada das decisões D-01 a D-12 do roadmap.

## Pré-condição (R-01)

Antes da primeira ação, o `/solucao-codificacao` pede ao usuário autorização explícita para alterar os arquivos pré-existentes listados em `roadmap.md#5-delta-arquitetural`. A autorização da feature 001 não vale aqui. Sem ela, nenhuma ação que toque esses arquivos é executada.

## Resumo

| Métrica | Valor |
|---------|-------|
| Total de ações | 24 |
| Paralelizáveis (`[//]`) | 12 |
| Maior cadeia de dependência | 8 (T001 → T002 → T005 → T007 → T012 → T013 → T015 → T018) |

## Fase 1, Preparação

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T001 | Declarar em `[workspace.dependencies]` o `rustls` 0.23 (sem features padrão; `std`, `tls12` e `ring`), o `tokio-postgres-rustls` 0.14 (sem features padrão; `ring`) e o `webpki-roots` 1 (D-01) | - | - | `Cargo.toml` | 🟢 | `[ ]` |
| T002 | Adicionar as três crates às dependências de `etl-sources`; adicionar como dev-dependências o `rcgen` (provedor `ring`) e o `tokio-rustls` para gerar certificados e simular servidores nos testes; atualizar o `Cargo.lock` com `cargo build` | T001 | - | `crates/etl-sources/Cargo.toml` | 🟡 | `[ ]` |

## Fase 2, Testes

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T003 | Criar o apoio de testes com a fábrica de certificados: CA de teste, certificado de servidor válido para `localhost`, certificado vencido, certificado para outro nome e gravação da CA em arquivo PEM temporário | T002 | - | `crates/etl-sources/tests/support/mod.rs` | 🟡 | `[ ]` |
| T004 | Acrescentar ao apoio um servidor falso local que lê o `SSLRequest` do PostgreSQL e responde `N` (sem TLS) ou `S` seguido do handshake TLS com o certificado escolhido, devolvendo o endereço | T003 | - | `crates/etl-sources/tests/support/mod.rs` | 🟡 | `[ ]` |

## Fase 3, Núcleo

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T005 | Criar o módulo `tls`: tipo público `PostgresTls { VerifyFull { ca_file }, Disable }` com `Default`, e a função que monta o `Arc<rustls::ClientConfig>` com as raízes do `webpki-roots` mais o `ca_file` lido via `rustls::pki_types` e o provedor `ring` explícito; erros `EtlError::Config` para arquivo inexistente, ilegível ou sem certificado; testes unitários desses casos (D-02, D-03, D-05) | T002 | `[//]` | `crates/etl-sources/src/postgres/tls.rs` | 🟡 | `[ ]` |
| T006 | Criar o módulo `errors`: tradução de `tokio_postgres::Error` percorrendo a cadeia de `source()` para conexão recusada ou sem rota (com host e porta), tempo esgotado, erro do servidor com SQLSTATE, autenticação (classe 28), servidor sem TLS e motivos do `rustls` (vencido, CA não confiável, nome divergente); fallback com a cadeia completa; testes unitários sobre cadeias de erro sintéticas (D-08, R-07) | T002 | `[//]` | `crates/etl-sources/src/postgres/errors.rs` | 🟡 | `[ ]` |
| T007 | Acrescentar o campo `tls: PostgresTls` a `PostgresSourceConfig`; no `PostgresSource::new`, converter a URL em `tokio_postgres::Config` e montar a configuração TLS uma única vez, antes de qualquer conexão; ajustar os testes unitários do módulo que constroem a configuração (D-03, RF-05) | T005 | - | `crates/etl-sources/src/postgres/mod.rs` | 🟡 | `[ ]` |
| T008 | No `PostgresSource::new`, recusar com `EtlError::Config` host de socket Unix combinado com `verify-full`, com teste unitário; confirmar no `tokio-postgres` 0.7.19 como o host de socket aparece no `Config` (D-09) | T007 | - | `crates/etl-sources/src/postgres/mod.rs` | 🔴 | `[ ]` |
| T009 | Reescrever o `connect()` para usar o `Config` com `ssl_mode(Require)` e o conector `tokio-postgres-rustls` no `verify-full`, ou `ssl_mode(Disable)` e `NoTls` no `disable`; mapear as falhas pelo módulo `errors`. Schema, limites e leitura das partições já passam por esse ponto único (D-04, RN-04, RF-07) | T006, T008 | - | `crates/etl-sources/src/postgres/mod.rs` | 🟢 | `[ ]` |

## Fase 4, Integração

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T010 | Criar `TlsSpec { mode, ca_file }` com `deny_unknown_fields`, o `TlsMode` (`verify-full`, `disable`) com Visitor que dá linha, coluna e os valores aceitos, `ca_file` com expansão `${VAR}`, e o campo `tls` em `SourceSpec` com padrão `verify-full`. Campos de certificado de cliente caem como desconhecidos (D-06, RF-12) | - | `[//]` | `crates/etl-config/src/spec.rs` | 🟢 | `[ ]` |
| T011 | Recusar no validador de `source.url` os parâmetros TLS do libpq (`sslmode`, `sslrootcert`, `sslcert`, `sslkey`, `sslpassword`, `sslcrl`, `sslnegotiation`, `sslsni`, `requiressl`), com mensagem que aponta `source.tls` (D-07, RF-08) | T010 | - | `crates/etl-config/src/spec.rs` | 🟢 | `[ ]` |
| T012 | No `PipelineSpec::check`, recusar `ca_file` com `mode: disable` e resolver o `ca_file` relativo ao diretório do YAML; expor a política resolvida (modo e caminho absoluto) para o relatório e para o `build` (D-06, RF-04) | T007, T010 | - | `crates/etl-config/src/lib.rs` | 🟢 | `[ ]` |
| T013 | No `PipelineSpec::warnings`, emitir o aviso de conexão sem TLS no modo `disable`; no `build_with_secret`, passar o `PostgresTls` resolvido para `PostgresSourceConfig` e prefixar com `source.tls.ca_file` os erros de leitura da CA (D-10, RF-05, RF-06) | T012 | - | `crates/etl-config/src/lib.rs` | 🟢 | `[ ]` |
| T014 | Testes de configuração do bloco `source.tls`: padrão `verify-full`, `disable` com aviso, modo desconhecido com linha e coluna, `cert_file` recusado, `ca_file` com `disable`, `ca_file` relativo, `ca_file` inexistente com código 2 e `sslmode` na URL | T011, T013 | `[//]` | `crates/etl-config/tests/config.rs` | 🟢 | `[ ]` |
| T015 | Acrescentar ao `ValidateReport` o objeto `source` (`type`, `tls_mode`, `ca_file` absoluto ou nulo) e a linha `tls: ...` na saída em texto (D-10, RF-09) | T013 | `[//]` | `crates/etl-cli/src/report.rs` | 🟢 | `[ ]` |
| T016 | Acrescentar o campo `tls` ao log de início `etl run` e confirmar que as mensagens novas da fonte saem com código 3, passando pelo `scrub` da senha (D-10, RF-10, RF-11) | T009, T013 | `[//]` | `crates/etl-cli/src/main.rs` | 🟡 | `[ ]` |
| T017 | Declarar `tls: { mode: disable }` no YAML gerado pelo apoio de testes da CLI, porque o postgres:16 da CI não tem TLS (D-11) | T013 | `[//]` | `crates/etl-cli/tests/support/mod.rs` | 🟢 | `[ ]` |
| T018 | Testes ponta a ponta: objeto `source` no JSON e linha `tls` no texto do `validate`; `verify-full` contra o PostgreSQL da CI sai com código 3 e a mensagem de servidor sem TLS; `sslmode` na URL sai com código 2; banco inacessível cita host e porta sem a senha (RF-02, RF-08, RF-09, RF-11) | T015, T016, T017 | - | `crates/etl-cli/tests/e2e.rs` | 🟢 | `[ ]` |
| T019 | Declarar `PostgresTls::Disable` nos testes existentes da fonte e acrescentar o teste de `verify-full` contra o servidor de `ETL_TEST_PG_URL`, que espera a mensagem de servidor sem TLS (D-11, RF-02) | T009 | `[//]` | `crates/etl-sources/tests/postgres.rs` | 🟢 | `[ ]` |
| T020 | Acrescentar ao exemplo `pg_preview` a opção `--no-tls`, com `verify-full` como padrão (D-12) | T007 | `[//]` | `crates/etl-sources/examples/pg_preview.rs` | 🟡 | `[ ]` |
| T021 | Testes com o servidor falso, que rodam na CI: resposta `N` dá a mensagem de servidor sem TLS; certificado vencido, CA desconhecida e nome divergente dão o motivo correto; com o `ca_file` da CA de teste, o handshake passa (RF-02, RF-03, RF-04) | T004, T009 | `[//]` | `crates/etl-sources/tests/tls.rs` | 🟡 | `[ ]` |
| T022 | Testes condicionados a `ETL_TEST_PG_TLS_URL` (mais `ETL_TEST_PG_TLS_CA`, se a CA for interna): schema e leitura de 16 partições com `verify-full`; sem a variável, o teste se ignora com aviso (D-11, RF-01, RF-07) | T021 | - | `crates/etl-sources/tests/tls.rs` | 🟢 | `[ ]` |

## Fase 5, Polimento

| ID | Descrição | Dependências | Paralelismo | Arquivo alvo | Confidência | Status |
|----|-----------|--------------|-------------|--------------|-------------|--------|
| T023 | Acrescentar ao exemplo de pipeline o bloco `source.tls` comentado, com `mode` e `ca_file` | T013 | `[//]` | `examples/pipeline.yaml` | 🟢 | `[ ]` |
| T024 | Atualizar o README: remover o aviso de conexão sem TLS, documentar o bloco `source.tls`, os erros de TLS com código 3, o plano de migração do roadmap e a nota sobre certificado por nome DNS e URL por IP (R-04, R-08) | T013, T016 | `[//]` | `README.md` | 🟢 | `[ ]` |

## Rastreabilidade

| Requisito ou decisão | Ações |
|----------------------|-------|
| RF-01 | T005, T009, T022 |
| RF-02 | T006, T009, T018, T019, T021 |
| RF-03 | T006, T021 |
| RF-04 | T005, T012, T021, T022 |
| RF-05 | T005, T007, T013, T014 |
| RF-06 | T013, T014, T016 |
| RF-07 | T009, T022 |
| RF-08 | T011, T014, T018 |
| RF-09 | T015, T018 |
| RF-10 | T016 |
| RF-11 | T006, T009, T016, T018 |
| RF-12 (Won't) | T010, T014 |
| D-09 | T008 |

## Notas de execução

- Fora do roadmap: o T002 acrescenta duas dev-dependências que o roadmap não nomeia, `rcgen` e `tokio-rustls`. Elas servem para gerar certificados nos testes (D-11) e para o servidor falso dos T004 e T021. O servidor falso amplia a cobertura da CI para RF-02 e RF-03 sem mudar o `ci.yml`. Nenhuma das duas entra no binário.
- A confirmar na codificação: os nomes exatos da API do `tokio-postgres-rustls` 0.14 (T009) e a forma como o erro do `rustls` aparece na cadeia de `source()` (T006, T021).

## Histórico de alterações

| Data | Alteração | Autor |
|------|-----------|-------|
| 2026-12-19 | Versão inicial gerada por `/solucao-pendencia` | solucao |
