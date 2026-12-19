# Investigação: 002-tls-postgres

> Selo 🟡 PLANEJADO. Data: 2026-12-19. Apoio às decisões de `roadmap.md`.

## 1. Pesquisa de fundo

### 1.1 Comportamento atual (🟢, código)

- `crates/etl-sources/src/postgres/mod.rs`: `connect()` chama `tokio_postgres::connect(&url, NoTls)`. Schema (`schema()`), limites das partições (`partitions()`) e leitura (`read()`) passam todos por ela.
- `tokio-postgres` 0.7.19 (`config.rs`): `SslMode` tem `Disable`, `Prefer` (o padrão) e `Require`. O `Prefer` tenta TLS e aceita texto puro se o servidor recusar. A URL aceita o parâmetro `sslmode`.
- `tokio-postgres` 0.7.19 (`error/mod.rs`): o `Display` de `Error` escreve só o tipo (por exemplo, `error connecting to server`). A causa fica em `source()`, e `as_db_error()` devolve a mensagem e o SQLSTATE do servidor. Daí a mensagem sem causa registrada nas notas da 001.

### 1.2 Crates verificadas no crates.io (2026-12-19)

| Crate | Versão | Observação |
|---|---|---|
| `tokio-postgres-rustls` | 0.14.0 (2026-05-21) | Depende de `rustls` ^0.23, `tokio-rustls` ^0.26, `x509-cert` e `sha2` (este para channel binding). Features: `ring`, `aws-lc-rs`, `webpki-roots` e `native-certs`; nenhuma é padrão |
| `rustls` | 0.23.49 (última estável) | Só TLS 1.2 e 1.3; provedores `ring` e `aws-lc-rs` |
| `webpki-roots` | 1.0.12 | Raízes da Mozilla compiladas no binário |
| `rustls-pki-types` | 1.16.0 | Reexportada por `rustls::pki_types`; parser PEM (`PemObject`) |
| `postgres-native-tls` | 0.5.3 | Usa OpenSSL no Linux |
| `tokio-postgres-rustls-improved` | 0.17.1 | Fork com cerca de 100 mil downloads |

## 2. Alternativas avaliadas

### 2.1 Biblioteca TLS

| Opção | Prós | Contras | Veredito |
|---|---|---|---|
| `rustls` + `ring` | Rust puro em tempo de execução; só TLS 1.2 e 1.3; padrão do ecossistema tokio | `ring` compila C e assembly no build | Escolhida (D-01) |
| `rustls` + `aws-lc-rs` | Provedor padrão do `rustls` 0.23; certificação FIPS disponível | Build exige cmake e mais tempo de compilação | Descartada |
| `native-tls` (OpenSSL) | Familiar; usa o repositório do sistema | Biblioteca de sistema na máquina-alvo (contra o RNF de implantação) | Descartada |

### 2.2 Fonte das CAs

A decisão L-3 do usuário fixou a combinação de `webpki-roots` e `ca_file`. O `rustls-native-certs` ficou de fora porque leria o repositório do sistema operacional.

### 2.3 Onde configurar o TLS

| Opção | Veredito |
|---|---|
| Bloco `source.tls` no YAML | Escolhida: validada pelo serde, com linha e campo no erro, e documentada no contrato |
| Parâmetros `sslmode`/`sslrootcert` na URL | Recusados (D-07): a URL vem de variável de ambiente, e duas fontes de verdade poderiam divergir |

### 2.4 Tradução de erros

O caminho escolhido é percorrer `std::error::Error::source()` e tentar `downcast_ref` para `std::io::Error`, depois `io::Error::get_ref()` até `rustls::Error`, e por fim `tokio_postgres::error::DbError`. O formato exato da cadeia precisa ser confirmado na codificação (risco R-07). Quando nada é reconhecido, a mensagem traz a cadeia inteira de causas.

## 3. Padrões aplicáveis

- Seguro por padrão: não há modo de queda para texto puro (o `Prefer` do libpq é considerado inseguro).
- Verificação completa: a cadeia de certificados e o nome do servidor, o equivalente ao `sslmode=verify-full` do libpq.
- Channel binding do SCRAM-SHA-256 (`tls-server-end-point`): fornecido pelo `tokio-postgres-rustls`, liga a autenticação ao canal TLS.
- Falha cedo: o `ca_file` é lido no `build`, antes de qualquer conexão (RF-05).

## 4. Fontes externas

- Documentação do libpq, "SSL Support": https://www.postgresql.org/docs/current/libpq-ssl.html
- Parâmetros de conexão do libpq: https://www.postgresql.org/docs/current/libpq-connect.html
- `rustls`: https://docs.rs/rustls/0.23
- `tokio-postgres-rustls`: https://crates.io/crates/tokio-postgres-rustls
- `webpki-roots`: https://crates.io/crates/webpki-roots

## 5. Experimentos sugeridos

1. Na codificação, um servidor PostgreSQL 16 local com `ssl=on` e certificado gerado por uma CA de teste, para os casos de RF-01, RF-03 (vencido, CA desconhecida, nome divergente) e RF-04.
2. No benchmark de homologação, a mesma carga com `verify-full` e com `disable`, registrando a diferença de duração (sem meta própria, por decisão do usuário).
