# Contrato: bloco `source.tls` do arquivo de pipeline YAML v1

> Tipo: arquivo de configuração, delta sobre `_solucao_forward/001-mvp-motor-etl/interfaces/pipeline-yaml.md`
> Produtor: Engenheiro de Dados | Consumidor: `etl-config::PipelineSpec`
> Requisitos: RF-04 a RF-08 e RF-12 (Won't) de `_solucao_forward/002-tls-postgres/requisitos.md`

## 1. Estrutura (request)

```yaml
source:
  type: postgres
  url: ${ORDERS_DB_URL}          # sem parâmetros TLS (sslmode, sslrootcert...)
  query: SELECT ...
  tls:                           # opcional; ausente = { mode: verify-full }
    mode: verify-full            # verify-full (padrão) | disable
    ca_file: certs/ca-interna.pem  # opcional; relativo ao YAML; só com verify-full
```

- `verify-full`: exige TLS 1.2 ou superior e verifica a cadeia e o nome do servidor contra as CAs públicas embutidas e as do `ca_file`.
- `disable`: conecta sem TLS e emite aviso em toda validação e execução.
- Não existem `require`, `prefer`, nem campos de certificado de cliente (`cert_file`, `key_file`): todos são erro.

## 2. Erros (response)

Mesmo formato do contrato v1: `<arquivo>:<linha>:<coluna>: <campo>: <mensagem>`. Todos saem com código 2.

| Situação | Exemplo de mensagem |
|---|---|
| Modo desconhecido | `orders.yaml:9:11: source.tls.mode: 'require' não suportado; aceitos: verify-full, disable` |
| Campo desconhecido | `orders.yaml:10:5: source.tls.cert_file: campo desconhecido 'cert_file', esperado um de: mode, ca_file` |
| `ca_file` com `disable` | `orders.yaml: source.tls.ca_file: não use ca_file com mode: disable` |
| `ca_file` inexistente ou inválido | `source.tls.ca_file: não foi possível ler /etc/etl/ca.pem: <causa>` ou `...: nenhum certificado PEM encontrado` |
| Parâmetro TLS na URL | `orders.yaml:7:8: source.url: o parâmetro 'sslmode' não é aceito na URL; configure o TLS em source.tls` |

## 3. Idempotência e compatibilidade

- O mesmo arquivo com as mesmas variáveis de ambiente produz sempre a mesma política TLS.
- **Mudança de comportamento:** YAMLs da v1 sem `source.tls` passam a exigir TLS. A migração está em `roadmap.md#8-plano-de-migração`.
