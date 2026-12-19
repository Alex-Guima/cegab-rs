# Delta de dados: 002-tls-postgres

> Selo 🟡 PLANEJADO. Data: 2026-12-19. Base: `_cegab_rs/sdd/config-yaml.md`, `_cegab_rs/sdd/cli.md` e o adendo `_cegab_rs/addenda/001-mvp-motor-etl.md`.

Não há dado persistido novo: os arquivos Parquet e o `_SUCCESS` não mudam. O delta está no modelo de configuração, na API pública da fonte e no relatório do `validate`.

## 1. Arquivo de pipeline (YAML v1)

| Campo | Tipo | Obrigatório | Padrão | Regra |
|---|---|---|---|---|
| 🟡 `source.tls` | mapa | não | `{ mode: verify-full }` | Campos desconhecidos são erro (inclusive `cert_file` e `key_file`, porque o mTLS está fora do escopo) |
| 🟡 `source.tls.mode` | texto | não | `verify-full` | `verify-full` ou `disable`; qualquer outro valor é erro com os aceitos |
| 🟡 `source.tls.ca_file` | texto (caminho) | não | ausente | Relativo ao diretório do YAML; aceita `${VAR}`; proibido com `mode: disable`; o arquivo deve existir e conter ao menos um certificado PEM |
| 🟡 `source.url` | texto | sim | | **Nova restrição:** não pode ter os parâmetros `sslmode`, `sslrootcert`, `sslcert`, `sslkey`, `sslpassword`, `sslcrl`, `sslnegotiation`, `sslsni` nem `requiressl` |

Campos removidos: nenhum. Mudança de comportamento: sem `source.tls`, a conexão passa a exigir TLS (antes era sempre sem TLS).

## 2. API pública (Rust)

| Item | Antes | Depois |
|---|---|---|
| 🟡 `etl_sources::postgres::PostgresTls` | não existe | `enum { VerifyFull { ca_file: Option<PathBuf> }, Disable }`, com `Default` = `VerifyFull { ca_file: None }` |
| 🟡 `PostgresSourceConfig` | `url`, `query`, `partition_column`, `batch_size` | ganha `tls: PostgresTls` (quebra a construção literal; os chamadores no workspace são ajustados) |
| 🟡 `PostgresSource::new` | valida `batch_size` | também lê o `ca_file` e monta a configuração TLS; erro `EtlError::Config` citando o caminho |
| 🟡 `etl_config::TlsSpec` | não existe | `{ mode: TlsMode, ca_file: Option<String> }`; `SourceSpec` ganha `tls: TlsSpec` |

## 3. Relatório do `etl validate --format json`

Novo objeto `source`, ao lado de `execution`:

```json
"source": { "type": "postgres", "tls_mode": "verify-full", "ca_file": "/etc/etl/ca-interna.pem" }
```

`ca_file` é `null` quando ausente e aparece como caminho absoluto, já resolvido. O texto do `validate` ganha a linha `tls: verify-full (CA: <caminho> | CAs públicas embutidas)` ou `tls: desligado`.

## 4. Logs

- O log de início do `run` (`etl run`) ganha o campo `tls` (`verify-full` ou `disable`).
- Com `mode: disable`, há um aviso (`warn`) "conexão com a origem sem TLS: credenciais e dados trafegam sem criptografia".

## 5. Migrações necessárias

Não há migração de dados. A migração de configuração está em `roadmap.md#8-plano-de-migração`: declarar `disable` ou `ca_file` onde for preciso, e mover o `sslmode` da URL para `source.tls`.
