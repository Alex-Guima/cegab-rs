# Contrato: CLI `etl`, delta de TLS

> Tipo: interface de processo, delta sobre `_solucao_forward/001-mvp-motor-etl/interfaces/cli-etl.md`
> Requisitos: RF-02, RF-03, RF-09 a RF-11 de `_solucao_forward/002-tls-postgres/requisitos.md`

## 1. Invocação (request)

Não muda. As variáveis de ambiente lidas também não mudam; só os testes usam `ETL_TEST_PG_TLS_URL` e `ETL_TEST_PG_TLS_CA`.

## 2. Saída (response)

- `validate`, texto: nova linha `tls: verify-full (CAs públicas embutidas)`, `tls: verify-full (CA: <caminho absoluto>)` ou `tls: desligado`.
- `validate`, JSON: novo objeto `"source": {"type": "postgres", "tls_mode": "verify-full" | "disable", "ca_file": <caminho absoluto> | null}`.
- `run`: o log de início (`etl run`) ganha o campo `tls`. Com `disable`, um aviso no stderr em `validate` (`aviso: ...`) e em `run` (`WARN`).

## 3. Códigos de saída (erros)

| Situação | Código | Mensagem em stderr (`erro: ...`) |
|---|---|---|
| Servidor sem TLS, modo `verify-full` | 3 | `fonte 'postgres': o servidor não aceitou TLS; para conectar sem criptografia declare source.tls.mode: disable` |
| Certificado vencido | 3 | `fonte 'postgres': falha no TLS com <host>: certificado vencido` |
| CA não confiável | 3 | `fonte 'postgres': falha no TLS com <host>: certificado emitido por CA não confiável (declare source.tls.ca_file se a CA for interna)` |
| Nome divergente | 3 | `fonte 'postgres': falha no TLS com <host>: o nome do certificado não confere com o host` |
| Conexão recusada ou sem rota | 3 | `fonte 'postgres': conexão recusada em <host>:<porta>: <causa>` |
| Autenticação | 3 | `fonte 'postgres': autenticação falhou: <mensagem do servidor>` |
| `ca_file` inválido, parâmetro TLS na URL, modo desconhecido | 2 | ver `interfaces/pipeline-yaml-tls.md` |

Essas falhas, quando acontecem depois do planejamento, durante a leitura de uma partição, saem com código 1, como na v1. A senha da URL nunca aparece; a CLI continua trocando a senha literal por `***`.

## 4. Conexão com o PostgreSQL (protocolo)

- `verify-full`: requisição `SSLRequest` obrigatória; se o servidor responder `N`, a conexão falha (sem texto puro). Handshake TLS 1.2 ou 1.3, com SNI (Server Name Indication) igual ao host da URL e verificação da cadeia e do nome. A autenticação SCRAM usa channel binding quando o servidor oferece.
- `disable`: nenhum `SSLRequest`; protocolo em texto puro.
- Todas as conexões da execução (schema, limites e cada partição) usam o mesmo modo.
- Timeouts: os padrões do driver, como na v1.
