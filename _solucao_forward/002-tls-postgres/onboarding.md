# Onboarding: testar a conexão TLS (002-tls-postgres)

> Selo 🟡 PLANEJADO. Para quem vai testar a feature pela primeira vez. Use um banco de teste, nunca o de produção.

## 0. Pré-requisitos

- Rust (a toolchain do workspace), `openssl` (só para gerar os certificados de teste) e `docker` ou um PostgreSQL 16 local.
- `ETL_MASK_SECRET` com 32 ou mais caracteres, se as tabelas tiverem `cpf`, `email` ou `telefone`.

## 1. Compilar e rodar os testes

```sh
cargo test --workspace                      # TLS: só o teste de "servidor sem TLS", se ETL_TEST_PG_URL estiver definida
ETL_TEST_PG_URL=postgres://postgres:postgres@localhost/etl_test cargo test --workspace
```

## 2. Subir um PostgreSQL de teste com TLS

```sh
mkdir -p /tmp/pgtls && cd /tmp/pgtls
# CA de teste e certificado do servidor para "localhost"
openssl req -new -x509 -days 30 -nodes -subj "/CN=CA de teste" -keyout ca.key -out ca.pem
openssl req -new -nodes -subj "/CN=localhost" -keyout server.key -out server.csr
printf "subjectAltName=DNS:localhost" > san.ext
openssl x509 -req -in server.csr -CA ca.pem -CAkey ca.key -CAcreateserial -days 30 -extfile san.ext -out server.crt
chmod 600 server.key
docker run -d --name pgtls -p 5433:5432 -e POSTGRES_PASSWORD=postgres \
  -v /tmp/pgtls:/certs postgres:16 \
  -c ssl=on -c ssl_cert_file=/certs/server.crt -c ssl_key_file=/certs/server.key
```

Se o contêiner não conseguir ler a chave, ajuste o dono dos arquivos para o usuário `postgres` do contêiner (uid 999).

## 3. Rodar os testes com TLS

```sh
ETL_TEST_PG_TLS_URL=postgres://postgres:postgres@localhost:5433/postgres \
ETL_TEST_PG_TLS_CA=/tmp/pgtls/ca.pem \
cargo test -p etl-sources --test tls
```

Esperado: conexão verificada, recusa do nome divergente (URL com `127.0.0.1`) e recusa de CA desconhecida (sem `ETL_TEST_PG_TLS_CA`).

## 4. Cenários pela CLI

Use um YAML como o de `examples/pipeline.yaml`, com `url: ${ORDERS_DB_URL}`.

| Cenário | Configuração | Esperado |
|---|---|---|
| RF-01 | Banco com certificado público e sem `source.tls` | `etl validate` sai com 0; o resumo mostra `tls: verify-full` |
| RF-04 | `ORDERS_DB_URL=postgres://postgres:postgres@localhost:5433/postgres`, `source.tls.ca_file: /tmp/pgtls/ca.pem` | `etl validate` sai com 0; `etl run` conclui |
| RF-03 | Igual ao anterior, sem `ca_file` | Código 3: "certificado emitido por CA não confiável" |
| RF-03 | URL com `127.0.0.1` em vez de `localhost`, com `ca_file` | Código 3: "o nome do certificado não confere com o host" |
| RF-02 | Banco sem TLS (o da porta 5432) e sem `source.tls` | Código 3: "o servidor não aceitou TLS", com a dica de `mode: disable` |
| RF-06 | Banco sem TLS e `source.tls.mode: disable` | Código 0 e aviso de conexão sem TLS no stderr |
| RF-05 | `ca_file: nao-existe.pem` | Código 2, citando `source.tls.ca_file` e o caminho |
| RF-08 | URL com `?sslmode=disable` | Código 2, apontando `source.tls` |
| RF-11 | Porta sem banco; depois, senha errada | Código 3: "conexão recusada em localhost:<porta>"; depois "autenticação falhou"; a senha nunca aparece |
| RF-09 | `etl validate --format json` | Objeto `source` com `tls_mode` e `ca_file` |

## 5. Conferir que nenhuma conexão escapa sem TLS (RF-07)

No servidor de teste, rejeite conexões sem TLS: no `pg_hba.conf`, troque as linhas `host` por `hostssl` e recarregue a configuração. Rode uma carga com 16 partições e `verify-full`: ela deve concluir. Depois confira no log do servidor (`log_connections = on`) que todas as conexões foram feitas com SSL.

## 6. Limpeza

```sh
docker rm -f pgtls && rm -rf /tmp/pgtls
```
