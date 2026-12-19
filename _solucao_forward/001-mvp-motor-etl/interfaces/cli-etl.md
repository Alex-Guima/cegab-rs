# Contrato: CLI `etl`

> Tipo: interface de processo (argumentos, stdout, stderr, código de saída)
> Consumidores: Engenheiro de Dados no terminal; agendador (cron ou orquestrador)
> Spec de origem: `_cegab_rs/sdd/cli.md`

## 1. Invocação (request)

```
etl validate <arquivo> [--format text|json] [--log-format text|json]
etl run      <arquivo> [--format text|json] [--log-format text|json] [--quiet]
etl --version | --help
```

Variáveis de ambiente lidas:
- `RUST_LOG`: nível dos logs, padrão `info`.
- As citadas no YAML, como `ORDERS_DB_URL`.
- `ETL_MASK_SECRET`, ou a definida em `masking.secret_env`.

## 2. Saída (response)

- **stdout:** só o resultado, em texto ou em um único objeto JSON com `--format json`.
- **stderr:** logs (`tracing`), avisos e a linha final `erro: <mensagem>` em caso de falha.

JSON de `run`:

```json
{
  "pipeline": "orders_daily",
  "status": "ok",
  "partitions": 16,
  "rows_read": 1000000,
  "rows_written": 899123,
  "elapsed_secs": 42.7,
  "peak_memory_bytes": 268435456,
  "error": null
}
```

`status` vale `ok`, `error` ou `interrupted`. Em `validate`, o JSON traz `pipeline`, `execution`, `schema` (lista de `{name, type, nullable}`), `masked_columns` e `warnings`.

## 3. Códigos de saída (erros)

| Código | Significado | Ação sugerida ao agendador |
|---|---|---|
| 0 | Sucesso | nenhuma |
| 1 | Falha de execução (fonte durante a leitura, transform, sink ou runtime) | alertar; reexecutar a carga inteira (RN-08) |
| 2 | Erro de uso ou de configuração | alertar; não repetir sem corrigir o YAML |
| 3 | Falha ao conectar à fonte durante a validação ou o planejamento | pode repetir depois de um intervalo |
| 130 | SIGINT | nenhuma (interrupção manual) |
| 143 | SIGTERM | conferir o timeout do agendador |

## 4. Idempotência

- `validate` não altera nada: só lê o YAML e consulta o schema no banco.
- `run` é idempotente no destino: cada execução bem-sucedida substitui a anterior por completo (RN-03), e uma execução com falha deixa a anterior intacta (RN-02). Duas execuções simultâneas no mesmo destino são recusadas (RF-22).

## 5. Timeouts e sinais

- No primeiro SIGINT ou SIGTERM, a CLI cancela a carga, chama `sink.abort()` e termina em menos de 30 s.
- No segundo sinal, sai de imediato com o mesmo código.
- A CLI não tem timeout próprio de carga; ele fica com o agendador. A conexão ao banco usa o timeout padrão do driver.
