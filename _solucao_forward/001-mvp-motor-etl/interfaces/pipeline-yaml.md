# Contrato: arquivo de pipeline YAML v1

> Tipo: arquivo de configuração, lido por `etl validate` e `etl run`
> Produtor: Engenheiro de Dados | Consumidor: `etl-config::PipelineSpec`
> Spec de origem: `_cegab_rs/sdd/config-yaml.md` (mais o bloco `masking`, novo neste plano)

## 1. Estrutura (request)

```yaml
name: orders_daily                      # obrigatório; 1 a 64 caracteres: letras ASCII, dígitos, _ ou -
execution:                              # opcional
  parallelism: 4                        # 1 a 256; padrão 4
  memory_limit_mb: 3072                 # 1 a 65536; padrão 1024
  channel_capacity: 4                   # 1 a 1024; padrão 4
  progress_interval_secs: 30            # 1 a 3600; padrão 30
source:                                 # obrigatório
  type: postgres                        # único valor aceito no MVP
  url: ${ORDERS_DB_URL}                 # postgres:// ou postgresql:// após a expansão
  query: SELECT ... FROM orders         # não vazia; sem ';' no fim
  partition_column: id                  # opcional; coluna inteira
  batch_size: 8192                      # 1 a 1048576; padrão 8192
transforms:                             # opcional; aplicados na ordem
  - type: filter
    predicate: "amount > 100"           # gramática em _cegab_rs/sdd/transforms-filter-select.md
  - type: select
    columns:                            # "origem" ou "origem as destino"
      - id
      - amount as total
masking:                                # opcional
  columns:                              # colunas extras; cpf, email e telefone entram sempre
    - nome_mae
  secret_env: ETL_MASK_SECRET           # padrão ETL_MASK_SECRET
sink:                                   # obrigatório
  type: parquet                         # único valor aceito no MVP
  path: out/orders                      # relativo ao diretório do arquivo YAML
  compression: zstd                     # zstd | snappy | none; padrão zstd
  max_row_group_rows: 131072            # 1 a 16777216
  max_row_group_mb: 64                  # 1 a 1024
```

## 2. Regras de interpretação

- `${NOME}` em qualquer campo de texto é substituído pela variável de ambiente; `$${` produz um `${` literal.
- Campo desconhecido em qualquer nível é erro.
- O mascaramento é aplicado depois do último transform, com as colunas `cpf`, `email`, `telefone` (sem diferenciar maiúsculas) e as de `masking.columns`, quando presentes na saída.
- Não existe forma de retirar `cpf`, `email` ou `telefone` do mascaramento; a chave `masking.exclude` não existe e gera erro de campo desconhecido, com uma mensagem específica sobre as colunas obrigatórias.
- Uma coluna de `masking.columns` ausente da saída é erro de configuração.

## 3. Erros (response)

Formato de cada linha: `<arquivo>:<linha>:<coluna>: <caminho.do.campo>: <mensagem>`

| Situação | Exemplo de mensagem |
|---|---|
| Campo desconhecido | `orders.yaml:3:3: execution: campo desconhecido 'paralelism', esperado um de: parallelism, memory_limit_mb, channel_capacity, progress_interval_secs` |
| Fora da faixa | `orders.yaml:4:20: execution.memory_limit_mb: esperado inteiro de 1 a 65536, recebido 0` |
| Variável ausente | `orders.yaml:7:8: source.url: variável de ambiente ORDERS_DB_URL não definida` |
| Segredo ausente ou curto | `masking: variável ETL_MASK_SECRET não definida ou com menos de 32 caracteres` |
| Tipo desconhecido | `orders.yaml:6:9: source.type: 'mysql' não suportado; aceitos: postgres` |

## 4. Idempotência e compatibilidade

- Ler o mesmo arquivo com as mesmas variáveis de ambiente produz sempre a mesma `Pipeline`.
- O formato v1 é o contrato do MVP. Campos novos em versões futuras serão opcionais, com padrão que preserve o comportamento de v1.
- Timeouts: não se aplica (a leitura é local e síncrona).
