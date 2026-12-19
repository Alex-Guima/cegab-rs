# Contrato: diretório de destino Parquet

> Tipo: arquivos no sistema de arquivos local
> Produtor: `etl run` (`etl-sinks::parquet`) | Consumidores: área de negócio e suas ferramentas (pyarrow, DuckDB, Spark)
> Spec de origem: `_cegab_rs/sdd/sink-parquet.md`

## 1. Layout

```
<dir>/
  part-00000.parquet       um por partição com pelo menos 1 linha
  part-00003.parquet       índices podem ter lacunas (partições vazias não geram arquivo)
  _SUCCESS                 criado por último; indica carga completa
  _staging/                só durante a execução
    .lock                  PID do processo dono
    part-NNNNN.parquet     arquivos em escrita
```

## 2. Conteúdo

- Arquivos Parquet com o schema Arrow embutido (metadado `ARROW:schema`), compressão zstd por padrão e row groups de até 131072 linhas ou 64 MB codificados.
- Tipos conforme `data-delta.md`, seção 3. As colunas mascaradas (`cpf`, `email`, `telefone` e as de `masking.columns`) são `Utf8`, com 64 caracteres hexadecimais ou nulo.
- `_SUCCESS`:

```json
{"pipeline": "orders_daily", "finished_at": "2026-12-20T01:12:05Z", "files": 16, "rows": 899123}
```

## 3. Garantias ao consumidor

| Garantia | Detalhe |
|---|---|
| Completude | Se `_SUCCESS` existe, os `part-*.parquet` de `<dir>` são exatamente os da carga registrada nele |
| Falha | Uma carga com falha não altera `<dir>`: arquivos e `_SUCCESS` continuam os da carga anterior |
| Janela do commit | Entre apagar os arquivos antigos e criar o `_SUCCESS` novo, a pasta fica incompleta. Isso é aceito porque a leitura só acontece em horário comercial (requisitos, Q5) |
| Arquivos alheios | Arquivos que não seguem `part-*.parquet`, `_SUCCESS` ou `_staging/` nunca são alterados |

## 4. Erros

| Situação | Efeito no diretório | Código de saída da CLI |
|---|---|---|
| Disco cheio | `_staging/` removido; carga anterior intacta | 1 |
| Sem permissão de escrita | nada criado | 1 |
| `<dir>` é um arquivo comum | nada criado | 1 |
| Destino em uso por outro processo vivo | nada alterado | 1 |
| Trava órfã (PID inexistente) | trava removida; a carga segue | conforme o resultado da carga |

## 5. Idempotência e concorrência

- Reexecutar a mesma carga produz o mesmo conjunto de linhas. Os nomes dos arquivos podem mudar se o número de partições mudar.
- Leitores concorrentes fora da janela do commit sempre veem uma carga completa.
- Timeouts: não se aplica.
