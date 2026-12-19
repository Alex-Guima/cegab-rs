# Vigilância de regressão: 001-mvp-motor-etl

> Selo 🟡 PLANEJADO. **Feature:** `001-mvp-motor-etl` | Gerado por `/solucao-codificacao` em 2026-12-19.
>
> Feature greenfield: não há regras 🟢 extraídas de código existente para vigiar, então o watch principal está vazio. Os comportamentos implementados estão em "Observações", sem peso de regressão. Eles ganham peso quando uma futura extração `/solucao` sobre o código novo os confirmar como 🟢.

## Watch principal

| ID | Origem (arquivo, seção) | Regra esperada após mudança | Tipo de verificação | Sinal de violação |
|---|---|---|---|---|

## Observações

| ID | Origem (arquivo, seção) | Regra esperada após mudança | Tipo de verificação | Sinal de violação |
|---|---|---|---|---|
| W001 | `sdd/pool-memoria.md`, RF-02 a RF-06 | 🟡 `used()` nunca passa de `limit()`; a espera é FIFO; um batch maior que o limite falha de imediato | presença | Teste de estresse do pool com `used > limit`, ou espera sem fim de pedido grande |
| W002 | `sdd/runtime-execucao.md`, RF-04 e RF-06 | 🟡 No máximo `parallelism` partições ativas; `peak_memory_bytes` ≤ `memory_limit_bytes` | presença | `max_active > parallelism` ou pico do pool acima do limite |
| W003 | `sdd/runtime-execucao.md`, RF-10 e RF-11 | 🟡 Um commit no sucesso; na primeira falha, um abort, nenhum commit e erro com `partição N` | presença | Commit após falha, abort duplicado ou erro sem índice da partição |
| W004 | `sdd/runtime-execucao.md`, RF-15 | 🟡 Descartar o future de `run` encerra as tarefas e devolve toda a memória do pool | presença | `pool.used() > 0` ou escrita após o descarte |
| W005 | `sdd/transforms-filter-select.md`, RF-08 | 🟡 Lógica de três valores: comparação com nulo é nula e a linha sai do filtro; `= null` nunca casa e gera aviso | presença | Linha com nulo mantida pelo filter |
| W006 | `sdd/transforms-filter-select.md`, RF-01, RF-02 e RF-04 | 🟡 Erros de predicado (sintaxe, coluna, literal com perda) falham no `plan`, antes de mover dados | presença | Erro de predicado só aparece durante a leitura |
| W007 | `requisitos.md`, RF-24 e RF-25; RN-07 | 🟡 `cpf`, `email` e `telefone` (sem diferenciar maiúsculas) são sempre mascarados com hex HMAC-SHA-256 de 64 caracteres, depois do último transform; nulos continuam nulos | presença | Valor original de coluna pessoal no Parquet de destino |
| W008 | `requisitos.md`, RF-26 | 🟡 Sem `ETL_MASK_SECRET` válido (32+ caracteres) e com coluna a mascarar, a validação falha com código 2, sem ler dados | presença | Carga roda sem segredo ou falha com outro código |
| W009 | `sdd/sink-parquet.md`, RF-06 e RF-08 | 🟡 Commit substitui só `part-*.parquet` e grava `_SUCCESS` por último; abort só remove `_staging` e preserva a carga anterior byte a byte | presença | Arquivo alheio apagado, `_SUCCESS` antes dos dados ou carga anterior alterada após falha |
| W010 | `sdd/sink-parquet.md`, EC-07 | 🟡 Segunda execução no mesmo destino é recusada com `diretório em uso pelo processo N`, sem apagar o staging da outra | presença | Duas execuções gravando no mesmo `_staging` |
| W011 | `sdd/config-yaml.md`, RF-03 e RF-04 | 🟡 Campo desconhecido e valor fora da faixa são erros com `arquivo:linha:coluna: campo` | presença | YAML com erro de digitação aceito em silêncio |
| W012 | `sdd/config-yaml.md`, RF-10; `requisitos.md`, RN-06 e RF-20 | 🟡 A senha da URL nunca aparece em `Debug`, logs, stdout ou stderr | ausência | Senha literal em qualquer saída do `etl` |
| W013 | `sdd/cli.md`, RF-05 | 🟡 Códigos de saída: 0 sucesso, 1 execução, 2 configuração, 3 conexão no planejamento | presença | Código diferente para o mesmo tipo de erro |
| W014 | `sdd/cli.md`, RF-06 | 🟡 SIGINT ou SIGTERM: saída em menos de 30 s com 130 ou 143, `_staging` removido e carga anterior intacta | presença | Processo pendurado, código 1 ou carga anterior alterada |
| W015 | `actions.md`, Notas de execução | 🟡 `masking.secret_env` não existe; o segredo vem sempre de `ETL_MASK_SECRET` | ausência | Chave `secret_env` aceita no YAML |

## Histórico de re-extrações

_(vazio; preenchido pelo agente reverso quando `/solucao` rodar de novo)_

## Arquivadas

_(vazio)_
