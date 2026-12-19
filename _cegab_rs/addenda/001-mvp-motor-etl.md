# Adendo: 001-mvp-motor-etl

> Selo 🟡 PLANEJADO. **Feature:** `001-mvp-motor-etl` | **Data:** 2026-12-19 | **Cenário:** greenfield
>
> Ponte entre a entrega do ciclo forward e a próxima re-extração `/solucao`. Corrige a leitura de `prd.md` e das specs em `sdd/`, que descrevem o produto como planejado, para o código como está hoje. Não altera esses artefatos.

## Vigência

Vigente desde 2026-12-19.

## Resumo da entrega

🟡 O MVP do Motor ETL permite ao Engenheiro de Dados declarar uma carga noturna em YAML, validá-la com `etl validate` e executá-la com `etl run`. A carga lê tabelas grandes do PostgreSQL em partições paralelas, sob um teto de memória que nunca é ultrapassado, e grava Parquet no destino só quando a carga está completa. Colunas com dados pessoais (`cpf`, `email`, `telefone` e as declaradas no YAML) são mascaradas com HMAC-SHA-256 antes da escrita.

🟡 **38 de 38 ações concluídas** (`progress.jsonl`). Pendências fora do código: os testes de ponta a ponta com PostgreSQL ainda precisam passar no CI, o benchmark de aceite ainda não rodou na homologação, e a conexão TLS ficou para a feature `002-tls-postgres`. O MVP só é considerado entregue com ela.

## Impacto por artefato da extração

| Artefato | Seção | Tipo de impacto | Delta |
|---|---|---|---|
| `_cegab_rs/prd.md` | `#4-escopo-in` | componente-novo | 🟡 Todo o escopo in está implementado: runtime, pool, filter, select, sink Parquet, YAML, CLI e logs. O mascaramento LGPD (requisitos RF-24 a RF-26) entrou além do PRD. |
| `_cegab_rs/prd.md` | `#3-métricas-de-sucesso` | componente-novo | 🟡 A meta de menos de 4 h continua não medida: leia como pendente até o registro em `benchmark.md` da feature (script em `examples/bench/orders_synthetic.sql`, tabela `orders_bench`). |
| `_cegab_rs/prd.md` | `#7-dependências-externas` | componente-novo | 🟡 A conexão com o PostgreSQL ainda é sem TLS; o TLS vem na feature `002-tls-postgres`. |
| `_cegab_rs/sdd/pool-memoria.md` | RF-01 a RF-11 | componente-novo | 🟡 Implementado, com dois desvios: a unidade do semáforo é adaptativa (não 1 KiB), e há o novo `Reservation::try_resize`, que cresce a reserva sem esperar. |
| `_cegab_rs/sdd/runtime-execucao.md` | RF-01 a RF-16, EC-01 a EC-08 | componente-novo | 🟡 Implementado. Leia `Pipeline.transforms` como `Vec<Arc<dyn Transform>>`; há também `Pipeline::run_with_pool`, e a leitora e a escritora de cada partição são dois futures unidos por `try_join!`. |
| `_cegab_rs/sdd/transforms-filter-select.md` | RF-01 a RF-15 | componente-novo | 🟡 Implementado; o `Filter` é criado por `Filter::new(predicado)`. |
| `_cegab_rs/sdd/transforms-filter-select.md` | (sem seção: extensão) | componente-novo | 🟡 Novo transform `Mask`, que a configuração acrescenta sempre depois do último transform; ele exige `ETL_MASK_SECRET` (32+ caracteres) só quando há coluna a mascarar. |
| `_cegab_rs/sdd/sink-parquet.md` | RF-01 a RF-12, EC-01 a EC-07 | componente-novo | 🟡 Implementado. `ParquetOptions` ganhou `pipeline_name` para o `_SUCCESS`, e o abort só remove o `_staging` quando a trava é desta execução. |
| `_cegab_rs/sdd/config-yaml.md` | RF-01 a RF-12 | componente-novo | 🟡 Implementado, com novo bloco `masking.columns`. Não existe `masking.secret_env` (o segredo vem sempre de `ETL_MASK_SECRET`). RF-11 é parcial: só os erros semânticos são acumulados. |
| `_cegab_rs/sdd/cli.md` | RF-01 a RF-11, EC-01 a EC-06 | componente-novo | 🟡 Implementado. As mensagens de erro saem em português (`fonte '...'`, `destino '...'`) com a senha trocada por `***`; na interrupção, a CLI espera 200 ms antes do `sink.abort()`. |

## Regras sob vigilância

Watch principal vazio (cenário greenfield). Observações sem peso de regressão: W001, W002, W003, W004, W005, W006, W007, W008, W009, W010, W011, W012, W013, W014 e W015. Ver `_solucao_forward/001-mvp-motor-etl/regression-watch.md`.

## Fontes

- `_solucao_forward/001-mvp-motor-etl/legacy-impact.md`
- `_solucao_forward/001-mvp-motor-etl/regression-watch.md`
- `_solucao_forward/001-mvp-motor-etl/requisitos.md`
- `_solucao_forward/001-mvp-motor-etl/progress.jsonl`
- `_solucao_forward/001-mvp-motor-etl/actions.md` (seção "Notas de execução")
- `_solucao_forward/001-mvp-motor-etl/benchmark.md`
