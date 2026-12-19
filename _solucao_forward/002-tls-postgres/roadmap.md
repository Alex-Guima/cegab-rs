# Roadmap: Conexão TLS com o PostgreSQL na fonte do Motor ETL

> Identificador: `002-tls-postgres`
> Data: `2026-12-19`
> Requirements: `_solucao_forward/002-tls-postgres/requisitos.md`
> Confidência: 🟢 CONFIRMADO, 🟡 INFERIDO, 🔴 LACUNA

## 1. Resumo da abordagem

A fonte `PostgresSource` (`crates/etl-sources/src/postgres/mod.rs`) ganha uma política TLS (Transport Layer Security) explícita, com dois modos: `verify-full`, o padrão, e `disable`. No `verify-full`, toda conexão exige TLS 1.2 ou 1.3 e verifica a cadeia do certificado e o nome do servidor. As CAs aceitas são as da Mozilla, embutidas no binário, mais um arquivo PEM opcional. A pilha TLS é escrita em Rust: o binário não depende de OpenSSL nem do repositório de certificados do sistema. O único ponto de conexão, `connect()`, passa a montar a configuração do `tokio-postgres` com `SslMode::Require` e o conector TLS, ou com `SslMode::Disable` e `NoTls`. Assim, schema, limites das partições e leitura de cada partição seguem a mesma política (RN-04).

O YAML ganha o bloco `source.tls` (`mode`, `ca_file`). Parâmetros TLS na URL são recusados, para que exista um único lugar de configuração. As mensagens de falha de conexão passam a trazer a causa: rede, autenticação ou TLS, com o motivo do certificado. A CLI mostra o modo TLS no `validate` e no log de início do `run`.

Delta sobre a feature 001: adendo vigente `_cegab_rs/addenda/001-mvp-motor-etl.md` (linha de `prd.md#7-dependências-externas`, "a conexão ainda é sem TLS").

## 2. Princípios aplicados

Não há `.solucao/principios.md` neste projeto. A verificação usa as restrições do PRD.

| Princípio | Como a feature se relaciona | Status |
|-----------|------------------------------|--------|
| `_cegab_rs/prd.md#6-restrições`: mínimo de dependências externas | Entram três crates (`rustls`, `tokio-postgres-rustls`, `webpki-roots`), sem biblioteca de sistema em tempo de execução. O `ring` compila C e assembly no build, e a CI já tem compilador C | respeita, com custo de build registrado em R-02 |
| `_cegab_rs/prd.md#6-restrições`: envelope de 6 GB e 4 vCPUs | O TLS custa CPU de criptografia por conexão e não muda a contabilidade do pool | respeita (medir no benchmark, R-06) |
| Regra do `CLAUDE.md`: não modificar arquivos pré-existentes | A feature precisa alterar arquivos pré-existentes da fonte, da CLI e da configuração | conflita: exige autorização explícita (R-01) |

## 3. Decisões técnicas

| ID | Decisão | Justificativa | Alternativas descartadas | Confidência |
|----|---------|----------------|--------------------------|-------------|
| D-01 | Pilha TLS: `rustls` 0.23 (sem features padrão; `std`, `tls12` e `ring`), `tokio-postgres-rustls` 0.14 (feature `ring`) e `webpki-roots` 1 | Rust puro em tempo de execução (RNF de implantação); o `rustls` só aceita TLS 1.2 e 1.3 (RNF de segurança); o `tokio-postgres-rustls` é o integrador mais usado (27 milhões de downloads), compatível com o `tokio-postgres` 0.7 e com o `rustls` 0.23 | `postgres-native-tls` (OpenSSL do sistema, contra o RNF de implantação); provedor `aws-lc-rs` (exige cmake no build); `tokio-postgres-rustls-improved` (fork com pouca adoção) | 🟢 |
| D-02 | CAs confiáveis: `webpki-roots` (raízes da Mozilla, embutidas) mais os certificados do `ca_file` opcional, lidos com o parser PEM do `rustls::pki_types` | Decisão L-3 do usuário (RN-02); o repositório do sistema não é consultado; nenhuma crate a mais para PEM | `rustls-native-certs` (repositório do sistema); `rustls-pemfile` (dependência a mais, substituída pelo `pki_types`) | 🟢 |
| D-03 | Novo tipo público `PostgresTls { VerifyFull { ca_file: Option<PathBuf> }, Disable }` e campo `tls` em `PostgresSourceConfig`. O `PostgresSource::new` lê o `ca_file` e monta um `Arc<rustls::ClientConfig>` uma única vez, falhando com `EtlError::Config` (código 2) antes de qualquer conexão | RF-05 (falha cedo); a configuração TLS é compartilhada por todas as conexões da execução (RN-04) | Ler o arquivo a cada conexão (custo e falha tardia); parâmetros TLS na URL (duas fontes de verdade) | 🟡 |
| D-04 | `connect()` converte a URL em `tokio_postgres::Config` e força `ssl_mode(Require)` com o conector TLS (`verify-full`) ou `ssl_mode(Disable)` com `NoTls` (`disable`); não existe `Prefer` | O `Prefer`, padrão do `tokio-postgres`, cairia para texto puro em silêncio, contra a RN-01; o único ponto de conexão cobre a RN-04 | Manter o `SslMode` da URL | 🟢 |
| D-05 | O provedor de criptografia é passado explicitamente (`ClientConfig::builder_with_provider(ring::default_provider())`), com as versões seguras padrão (TLS 1.2 e 1.3) | Não depende do provedor global do processo, que pode não estar instalado ou estar em conflito | `ClientConfig::builder()` com o provedor padrão do processo | 🟡 |
| D-06 | YAML: bloco opcional `source.tls` com `mode` (`verify-full`, o padrão, ou `disable`) e `ca_file` (caminho relativo ao YAML), com `deny_unknown_fields`. `ca_file` com `mode: disable` é erro de configuração. Campos de certificado de cliente não existem (RF-12, Won't) | RF-04, RF-06; os nomes repetem os modos do libpq, conhecidos da persona | Modos `require` e `prefer` (descartados em L-1) | 🟢 |
| D-07 | A `etl-config` recusa, em `source.url`, os parâmetros TLS do libpq (`sslmode`, `sslrootcert`, `sslcert`, `sslkey`, `sslpassword`, `sslcrl`, `sslnegotiation`, `sslsni` e `requiressl`), com erro que aponta `source.tls` (código 2) | RF-08; evita que a URL e o YAML divirjam | Aceitar e ignorar os parâmetros (surpresa silenciosa) | 🟢 |
| D-08 | Novo módulo `postgres/errors.rs`, que traduz `tokio_postgres::Error` percorrendo a cadeia de `source()`. Conexão vira "conexão recusada/sem rota em host:porta" mais a causa de E/S. Erro do banco vira "o servidor respondeu: <mensagem> (SQLSTATE <código>)", e as classes 28 e 28P01 viram "autenticação falhou". TLS vira um motivo do `rustls::Error`/`CertificateError`: vencido, CA não confiável ou nome divergente. Servidor sem TLS vira "o servidor não aceitou TLS; declare source.tls.mode: disable" | RF-02, RF-03, RF-11; o `Display` do `tokio-postgres` omite a causa (verificado no código da 0.7.19) | Repassar só o `Display` (comportamento atual, sem a causa) | 🟡 |
| D-09 | Conexão por socket Unix (`host=/caminho`) com `verify-full` é recusada na validação: o canal local não usa TLS | Mantém a RN-01 sem exceção silenciosa; o `config-yaml` só aceita URL `postgres://`, então o caso é raro | Aceitar o socket sem TLS | 🔴 |
| D-10 | Observabilidade: o `PipelineSpec::warnings()` ganha o aviso de conexão sem TLS (RN-03), que já vai para o stderr do `validate` e para o `warn!` do `run`. O `ValidateReport` ganha o objeto `source` com `tls_mode` e `ca_file` (RF-09). O log de início do `run` ganha o campo `tls` (RF-10) | Reaproveita os canais criados na 001 | Novo log dentro da fonte (duplicaria por conexão) | 🟢 |
| D-11 | Testes: os testes existentes de `etl-sources`, `etl-cli` e o runtime passam a declarar `disable`, porque o postgres:16 da CI não tem TLS. O novo `crates/etl-sources/tests/tls.rs` roda só com `ETL_TEST_PG_TLS_URL` (mais `ETL_TEST_PG_TLS_CA` quando a CA não for pública). O caso "servidor sem TLS com `verify-full`" roda com o `ETL_TEST_PG_URL` comum, então é coberto na CI. A tradução de erros e a leitura do `ca_file` têm testes unitários com certificados gerados no próprio teste | Decisão 5c do usuário; o `ci.yml` não muda | Mudar o `ci.yml` (descartado pelo usuário) | 🟢 |
| D-12 | Exemplo `pg_preview`: ganha a opção `--no-tls` para bancos locais sem TLS; o padrão passa a ser `verify-full` | Segue a RN-01 também na ferramenta de exploração | Manter o exemplo sempre sem TLS | 🟡 |

## 4. Premissas

Nenhuma premissa de `[DÚVIDA]` aberta: L-1 a L-3 foram resolvidas em `requisitos.md#9-esclarecimentos`. Pontos técnicos a confirmar na codificação, sem decisão do usuário: os nomes exatos da API do `tokio-postgres-rustls` 0.14 (o README publicado está vazio; D-03 e D-05) e a forma como o erro do `rustls` chega na cadeia de `source()` (D-08).

## 5. Delta arquitetural

| Componente | Arquivo de origem no legado | Tipo de mudança | Resumo |
|------------|------------------------------|-----------------|--------|
| Fonte PostgreSQL (`PostgresSource`) | `crates/etl-sources/src/postgres/mod.rs` (código pré-existente) | regra-alterada | Política TLS por execução; `connect()` com `Require` ou `Disable`; mensagens de erro com causa |
| Conector TLS (novo) | `crates/etl-sources/src/postgres/tls.rs` | componente-novo | Monta o `ClientConfig` com as raízes embutidas e o `ca_file` |
| Tradução de erros (novo) | `crates/etl-sources/src/postgres/errors.rs` | componente-novo | Erros do driver em mensagens em português, com causa |
| `config-yaml` | `_cegab_rs/sdd/config-yaml.md`; adendo da 001 | contrato-alterado | Bloco `source.tls`; parâmetros TLS na URL recusados; aviso de conexão sem TLS |
| `cli` | `_cegab_rs/sdd/cli.md`; adendo da 001 | contrato-alterado | Objeto `source` no JSON do `validate`; modo TLS no log de início; código 3 para falha de TLS |

Arquivos a tocar:

- **Pré-existentes, que exigem autorização (R-01):**
  - `Cargo.toml`, `Cargo.lock` e `crates/etl-sources/Cargo.toml`;
  - `crates/etl-sources/src/postgres/mod.rs`, `crates/etl-sources/tests/postgres.rs` e `crates/etl-sources/examples/pg_preview.rs`;
  - `crates/etl-config/src/lib.rs` e `crates/etl-cli/src/main.rs`;
  - `README.md` e `examples/pipeline.yaml`.
- **Criados pelo pipeline na 001:** `crates/etl-config/src/spec.rs`, `crates/etl-config/tests/config.rs`, `crates/etl-cli/src/report.rs`, `crates/etl-cli/tests/support/mod.rs` e `crates/etl-cli/tests/e2e.rs`.
- **Novos:** `crates/etl-sources/src/postgres/tls.rs`, `crates/etl-sources/src/postgres/errors.rs` e `crates/etl-sources/tests/tls.rs`.

## 6. Delta no modelo de dados

- Resumo das mudanças: não há dado persistido novo. Mudam o modelo de configuração (`source.tls` no YAML, `PostgresTls` na API da fonte) e o relatório do `validate` (objeto `source`). Os arquivos de destino e o `_SUCCESS` não mudam.
- Detalhe completo em: `_solucao_forward/002-tls-postgres/data-delta.md`

## 7. Delta de contratos externos

| Contrato | Tipo | Arquivo de detalhe |
|----------|------|--------------------|
| Arquivo de pipeline YAML v1 (bloco `source.tls`) | arquivo | `_solucao_forward/002-tls-postgres/interfaces/pipeline-yaml-tls.md` |
| CLI `etl` (resumo, mensagens e códigos de saída de TLS) | interface de processo | `_solucao_forward/002-tls-postgres/interfaces/cli-etl-tls.md` |
| Conexão com o PostgreSQL de origem | protocolo de rede (TLS sobre o protocolo do PostgreSQL) | descrito em `interfaces/cli-etl-tls.md`, seção 4 |

## 8. Plano de migração

1. Pipelines existentes sem bloco `source.tls` passam a exigir TLS (RN-01). Antes de atualizar o binário, confira se cada banco de origem oferece TLS com certificado verificável: `etl validate` com o binário novo mostra o resultado sem mover dados.
2. Para bancos com certificado de CA interna, declare `source.tls.ca_file` com o arquivo PEM da CA.
3. Para bancos de teste ou redes isoladas sem TLS, declare `source.tls.mode: disable`; o aviso aparece em toda validação e execução.
4. URLs com `?sslmode=...` passam a ser recusadas: mova a configuração para `source.tls`.

## 9. Riscos e mitigações

| Risco | Impacto | Probabilidade | Mitigação |
|-------|---------|---------------|-----------|
| R-01: edição de arquivos pré-existentes, contra a regra do `CLAUDE.md` | alto | certo | Autorização explícita do usuário para a lista da seção 5 antes do `/solucao-codificacao`; a autorização da 001 não vale aqui |
| R-02: o `ring` compila C e assembly no build | baixo | baixo | A CI (ubuntu) e a máquina de build têm compilador C; em tempo de execução não há dependência |
| R-03: o caminho com TLS não roda na CI (o postgres:16 não tem TLS) | médio | certo | O teste de "servidor sem TLS" roda na CI; testes com TLS ficam condicionados a `ETL_TEST_PG_TLS_URL`; roteiro manual no `onboarding.md`; mudar o `ci.yml` fica para uma decisão futura |
| R-04: pipelines em produção sem TLS quebram após a atualização (RN-01) | alto | médio | Plano de migração (seção 8), mensagem que ensina a declarar `disable`, e `etl validate` antes de atualizar o agendamento |
| R-05: o conjunto de CAs embutido envelhece com o binário | baixo | médio | Atualizar o `webpki-roots` a cada release; CA interna via `ca_file` |
| R-06: o custo de CPU do TLS ameaça a meta de 4 h | médio | baixo | O benchmark de homologação roda com TLS ligado (`benchmark.md` da 001); sem limite próprio, por decisão do usuário |
| R-07: a tradução de erros depende da cadeia interna de erros do `tokio-postgres` e do `rustls` | médio | médio | Testes unitários de cada motivo; quando o erro não é reconhecido, a mensagem traz a cadeia completa de causas |
| R-08: certificado emitido para nome DNS com URL por IP (ou o contrário) falha como "nome divergente" | baixo | médio | Mensagem explícita e nota no README |

## 10. Critério de pronto

- [ ] Todas as ações do `actions.md` marcadas `[X]`
- [ ] `cross-check.md` (se executado) sem CRITICAL nem HIGH
- [ ] `regression-watch.md` gerado
- [ ] `cargo fmt --check`, `cargo clippy -D warnings` e `cargo test --workspace` verdes na CI, incluindo o teste de servidor sem TLS
- [ ] Teste com TLS executado ao menos uma vez com `ETL_TEST_PG_TLS_URL` (CI ou homologação), com o resultado registrado
- [ ] README sem o aviso de "conexão sem TLS", e com a documentação do bloco `source.tls`
- [ ] Re-extração solucao executada e sem regressão vermelha (recomendado, não obrigatório)

## 11. Histórico de alterações

| Data | Alteração | Autor |
|------|-----------|-------|
| 2026-12-19 | Versão inicial gerada por `/solucao-plano` | solucao |
