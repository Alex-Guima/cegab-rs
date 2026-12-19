# Spec: Runtime de execução (runtime-execucao)

> Selo 🟡 PLANEJADO em todos os itens. Spec forward derivada de `prd.md`; nada aqui foi extraído de código em produção.

**Versão:** 1.0
**Status:** Rascunho
**Autor:** solucao-spec-sdd
**Data:** 2026-12-19
**Reviewers:** Alex
**Crate:** `etl-core` (módulo `runtime`)

---

## 1. Resumo

🟡 O runtime executa uma `Pipeline` linear (uma fonte, uma cadeia de transforms, um sink). `Pipeline::plan` resolve o schema de saída sem mover dados. `Pipeline::run` divide a fonte em partições e processa até `parallelism` delas ao mesmo tempo. Cada partição tem uma tarefa leitora, que aplica os transforms, e uma tarefa escritora, ligadas por um canal limitado e pelo pool de memória. No fim, o runtime faz commit do sink se tudo deu certo, ou abort se algo falhou, e devolve `RunStats`.

---

## 2. Contexto e Motivação

**Problema:**
🟡 A carga noturna em pandas processa a tabela de forma sequencial e com tudo em memória, levando até 42 h. O motor precisa usar as 4 vCPUs da máquina-alvo em paralelo, sem perder o controle de memória e sem deixar saída parcial quando uma partição falha.

**Evidências:**
🟡 `prd.md`: meta de menos de 4 h; máquina de 6 GB e 4 vCPUs; critério de aceite de backpressure. A fonte PostgreSQL já entrega partições por faixa de chave e batches Arrow.

**Por que agora:**
🟡 `Pipeline::plan` e `Pipeline::run` são `todo!()`; sem o runtime, nenhuma pipeline roda de ponta a ponta.

---

## 3. Goals (Objetivos)

- [ ] 🟡 G-01: Executar a carga de referência em menos de 4 h na máquina de 4 vCPUs e 6 GB.
- [ ] 🟡 G-02: Manter até `parallelism` partições em execução simultânea durante toda a carga, até restarem menos partições pendentes.
- [ ] 🟡 G-03: Garantir tudo ou nada no sink: commit só se todas as partições terminarem com sucesso; abort em qualquer falha.
- [ ] 🟡 G-04: Detectar erros de configuração (coluna inexistente, tipo inválido) em `plan`, antes de ler qualquer linha.
- [ ] 🟡 G-05: Registrar progresso e consumo de memória em logs, em intervalo fixo.

**Métricas de sucesso:**

| Métrica | Baseline atual | Target | Prazo |
|---------|---------------|--------|-------|
| 🟡 Duração da carga de referência | 42 h | < 4 h | 3 meses |
| 🟡 Uso médio de CPU durante a carga (4 vCPUs) | não medido | ≥ 70% | 3 meses |
| 🟡 Pico de memória do processo (RSS) | estoura a RAM | ≤ 6 GB | 3 meses |
| 🟡 Execuções com falha que deixam arquivos no destino final | não se aplica | 0 | 3 meses |

---

## 4. Non-Goals (Fora do Escopo)

- 🟡 NG-01: Retomar uma execução interrompida a partir da última partição concluída; uma falha exige reexecutar a carga inteira (ver OQ-01).
- 🟡 NG-02: Pipelines em grafo (várias fontes, joins, ramificações); só pipelines lineares.
- 🟡 NG-03: Streaming contínuo (Kafka) com checkpoints; previsto para depois do MVP.
- 🟡 NG-04: Retentativa automática de partições que falharam.
- 🟡 NG-05: Execução distribuída em mais de uma máquina.

---

## 5. Usuários e Personas

**Usuário primário:** 🟡 O Engenheiro de Dados, que roda `etl run` e espera a carga concluída antes do expediente.

**Usuário secundário:** 🟡 Os componentes `cli` (chama `plan` e `run`) e `config-yaml` (monta a `Pipeline` com o `ExecConfig`).

**Jornada atual (sem a feature):**
1. 🟡 O script pandas lê a tabela inteira em um único processo.
2. 🟡 Transforma e grava em sequência, usando um único núcleo.
3. 🟡 A carga leva até 42 h ou morre por falta de memória.

**Jornada futura (com a feature):**
1. 🟡 `etl run` chama `plan` e confirma o schema de saída.
2. 🟡 O runtime processa 4 partições em paralelo, com backpressure pelo pool.
3. 🟡 O sink faz commit e os logs mostram a duração, as linhas e o pico de memória.

---

## 6. Requisitos Funcionais

### 6.1 Requisitos Principais

| ID | Requisito | Prioridade | Critério de Aceite |
|----|-----------|-----------|-------------------|
| RF-01 | 🟡 O sistema deve validar o `ExecConfig` antes de tudo: `parallelism >= 1`, `channel_capacity >= 1` e `memory_limit_bytes >= 1`; caso contrário retorna `EtlError::Config` com o nome do campo. | Must | 🟡 `parallelism: 0` faz `plan` e `run` retornarem `EtlError::Config` contendo `parallelism`. |
| RF-02 | 🟡 O sistema deve, em `plan`, obter `source.schema()` e aplicar `output_schema` de cada transform em ordem, retornando o schema final sem ler linhas. | Must | 🟡 Com uma fonte de teste que conta leituras, `plan` retorna o schema e a contagem de `read` é 0. |
| RF-03 | 🟡 O sistema deve, em `run`, executar `plan` primeiro e abortar sem abrir writers se ele falhar. | Must | 🟡 Transform com coluna inexistente: `run` retorna o erro e `sink.open` não é chamado. |
| RF-04 | 🟡 O sistema deve pedir à fonte `partitions(parallelism × 4)` e processar no máximo `parallelism` partições ao mesmo tempo. | Must | 🟡 Fonte de teste com 16 partições e `parallelism: 4`: em nenhum instante há mais de 4 partições ativas. |
| RF-05 | 🟡 O sistema deve, para cada partição, abrir `sink.open(schema, partition.index)`, criar uma tarefa leitora e uma escritora, e ligá-las por um canal limitado a `channel_capacity` batches. | Must | 🟡 Escritora artificialmente lenta: a leitora nunca tem mais de `channel_capacity` batches enfileirados. |
| RF-06 | 🟡 O sistema deve, na tarefa leitora, reservar `batch.get_array_memory_size()` no pool antes de aplicar os transforms e ajustar a reserva (`resize`) ao tamanho de saída. | Must | 🟡 Em teste com pool de 10 MB e batches de 1 MB, `pool.peak()` não passa de 10 MB. |
| RF-07 | 🟡 O sistema deve aplicar os transforms em ordem, descartando o batch (e a reserva) quando um transform retornar `None`. | Must | 🟡 Filter que elimina tudo: `rows_written` é 0 e `pool.used()` termina em 0. |
| RF-08 | 🟡 O sistema deve verificar que cada batch produzido tem o schema planejado e falhar com `EtlError::Execution` em caso de divergência. | Must | 🟡 Fonte de teste que muda o tipo de uma coluna no 2º batch: `run` falha citando a partição e a coluna. |
| RF-09 | 🟡 O sistema deve, na tarefa escritora, chamar `writer.write(batch)` e só então descartar a reserva; ao fim do canal, chamar `writer.close()`. | Must | 🟡 `pool.used()` cai após cada `write` concluído. |
| RF-10 | 🟡 O sistema deve chamar `sink.commit()` uma única vez, após todas as partições fecharem com sucesso. | Must | 🟡 Com 16 partições bem-sucedidas, o sink de teste registra 1 commit e 0 abort. |
| RF-11 | 🟡 O sistema deve, na primeira falha de qualquer partição, cancelar as demais, chamar `sink.abort()` uma única vez e retornar o primeiro erro, prefixado com o índice da partição. | Must | 🟡 Falha na partição 3: `run` retorna erro contendo `partição 3`, o sink registra 1 abort e 0 commit. |
| RF-12 | 🟡 O sistema deve retornar `RunStats` com `partitions`, `rows_read` (linhas vindas da fonte), `rows_written` (soma de `WriteStats.rows`) e `elapsed`. | Must | 🟡 Fonte de 1000 linhas com filter que mantém 400: `rows_read = 1000`, `rows_written = 400`. |
| RF-13 | 🟡 O sistema deve emitir log `info` no início (nome, partições, parallelism, limite do pool), ao fim de cada partição (índice, linhas, batches, duração) e no fim da execução (`RunStats` e `pool.peak()`). | Must | 🟡 Execução de teste com 4 partições gera 1 log de início, 4 de partição e 1 de fim. |
| RF-14 | 🟡 O sistema deve emitir log `info` de progresso a cada `progress_interval` (padrão 30 s), com linhas lidas e gravadas, partições concluídas/total e `used`/`limit`/`peak` do pool. | Should | 🟡 Com intervalo de 1 s e uma carga de 5 s, há pelo menos 4 logs de progresso. |
| RF-15 | 🟡 O sistema deve encerrar todas as tarefas quando o future de `run` for descartado (cancelamento pela CLI). | Must | 🟡 Após descartar o future, nenhuma tarefa da pipeline continua ativa e `pool.used()` volta a 0. |
| RF-16 | 🟡 O sistema deve executar os transforms fora das threads de I/O do tokio (por exemplo, `spawn_blocking` ou pool dedicado), para não travar a leitura do PostgreSQL. | Should | 🟡 Transform de teste que gasta 100 ms de CPU por batch não atrasa o recebimento de dados das demais partições. |

### 6.2 Fluxo Principal (Happy Path)

1. 🟡 A CLI chama `pipeline.run()`.
2. 🟡 O sistema valida o `ExecConfig` e executa `plan`, obtendo o schema de saída.
3. 🟡 O sistema cria o `MemoryPool` e pede `partitions(parallelism × 4)` à fonte.
4. 🟡 O sistema inicia até `parallelism` partições; cada uma abre o writer, lê, reserva memória, transforma e envia pelo canal.
5. 🟡 A tarefa escritora grava cada batch e libera a reserva; ao fim, fecha o writer.
6. 🟡 Quando uma partição termina, o sistema inicia a próxima pendente.
7. 🟡 Com todas concluídas, o sistema chama `sink.commit()` e registra o log final.
8. 🟡 Resultado: `run` retorna `Ok(RunStats)` e os arquivos estão no destino.

### 6.3 Fluxos Alternativos

**Fluxo Alternativo A, fonte sem coluna de partição:**
1. 🟡 A fonte retorna uma única partição (`Partition::whole()`).
2. 🟡 O sistema executa essa partição sozinha; o log de início registra `partições: 1` com aviso `warn` de que não haverá paralelismo.

**Fluxo Alternativo B, falha em uma partição:**
1. 🟡 Uma leitora ou escritora retorna erro.
2. 🟡 O sistema cancela as outras partições, chama `sink.abort()` e retorna o erro (RF-11).

---

## 7. Requisitos Não-Funcionais

| ID | Requisito | Valor alvo | Observação |
|----|-----------|-----------|------------|
| RNF-01 | 🟡 Desempenho | carga de referência < 4 h | 🟡 Na máquina de 4 vCPUs e 6 GB; o volume de referência está pendente no PRD. |
| RNF-02 | 🟡 Memória | RSS ≤ 6 GB; `pool.peak()` ≤ limite | 🟡 Inclui os buffers do sink (spec `sink-parquet`). |
| RNF-03 | 🟡 Sobrecarga do runtime | ≤ 5% do tempo total | 🟡 Medido contra uma pipeline sem transforms, em benchmark. |
| RNF-04 | 🟡 Observabilidade | log de progresso a cada 30 s por padrão | 🟡 Via `tracing`, em stderr. |

---

## 8. Design e Interface

**Componentes afetados:** 🟡 `etl-core::runtime` (`Pipeline`, `ExecConfig`, `RunStats`); usa `Source`, `Transform`, `Sink`, `SinkWriter` e `MemoryPool`.

**Comportamento esperado:**
🟡 Mudanças de interface:

```rust
pub struct ExecConfig {
    pub parallelism: usize,           // existente
    pub channel_capacity: usize,      // existente
    pub memory_limit_bytes: usize,    // existente
    pub progress_interval: Duration,  // novo, padrão 30 s
}
pub struct RunStats {
    pub partitions: usize,            // existente
    pub rows_read: u64,               // existente
    pub rows_written: u64,            // existente
    pub elapsed: Duration,            // existente
    pub peak_memory_bytes: usize,     // novo, pool.peak()
}
```

**Estados da UI:** (saída em logs)
- 🟡 Estado vazio: fonte sem linhas; log final com `rows_read = 0`, commit executado.
- 🟡 Estado de carregamento: logs de progresso periódicos (RF-14).
- 🟡 Estado de erro: log `error` com partição e causa; `run` retorna `Err`.
- 🟡 Estado de sucesso: log final com `RunStats` e pico do pool.

---

## 9. Modelo de Dados

🟡 Não há dados persistidos pelo runtime. O estado em memória é o `RunStats` acumulado e as filas de partições pendentes, ativas e concluídas.

**Migrações necessárias:** 🟡 Não.

---

## 10. Integrações e Dependências

| Dependência | Tipo | Impacto se indisponível |
|-------------|------|------------------------|
| 🟡 `pool-memoria` | Obrigatória | 🟡 Sem pool não há backpressure; a meta de memória fica sem garantia. |
| 🟡 Fonte PostgreSQL (`etl-sources`, já funcional) | Obrigatória | 🟡 Falha de conexão aborta a execução (EC-01). |
| 🟡 `sink-parquet` | Obrigatória no MVP | 🟡 Falha de escrita aborta a execução (EC-03). |
| 🟡 `transforms-filter-select` | Opcional | 🟡 A pipeline roda sem transforms. |
| 🟡 `tokio` (rt-multi-thread) | Obrigatória | 🟡 Já declarada. |

---

## 11. Edge Cases e Tratamento de Erros

| Cenário | Trigger | Comportamento esperado |
|---------|---------|----------------------|
| 🟡 EC-01: PostgreSQL indisponível | Falha de conexão ou timeout em `schema`, `partitions` ou `read` | 🟡 Erro `EtlError::Source` com a causa; se ocorrer em `read`, aplica RF-11 (abort). Sem retentativa no MVP. |
| 🟡 EC-02: Conexão cai no meio da partição | Erro no stream de batches | 🟡 A partição falha; RF-11. |
| 🟡 EC-03: Disco cheio ou falha de escrita | `writer.write` ou `close` retorna erro | 🟡 RF-11; o abort do sink remove o staging. |
| 🟡 EC-04: Zero partições | `partitions` retorna lista vazia | 🟡 `run` chama `commit` e retorna `RunStats` com `partitions = 0`. |
| 🟡 EC-05: Batch maior que o pool | `reserve` falha (spec `pool-memoria`, EC-01) | 🟡 RF-11, com a mensagem do pool orientando a reduzir `batch_size`. |
| 🟡 EC-06: Pânico em transform ou writer | Pânico em tarefa | 🟡 Tratado como falha da partição (`EtlError::Execution("pânico na partição N")`); RF-11. |
| 🟡 EC-07: Falha no próprio abort | `sink.abort()` retorna erro | 🟡 O erro original é retornado; a falha do abort vai para log `error`. |
| 🟡 EC-08: Falha no commit | `sink.commit()` retorna erro | 🟡 `run` retorna o erro do commit; o runtime chama `abort` para limpar o staging. |

---

## 12. Segurança e Privacidade

- 🟡 **Autenticação:** não se aplica ao runtime; credenciais ficam na configuração da fonte.
- 🟡 **Autorização:** não se aplica.
- 🟡 **Dados sensíveis:** o runtime não registra valores de linhas nos logs, apenas contagens e tamanhos.
- 🟡 **Auditoria:** os logs de início e fim registram nome da pipeline, horário, linhas e resultado.

---

## 13. Plano de Rollout

- 🟡 **Estratégia:** rodar a carga de referência em paralelo ao script pandas por pelo menos 3 noites, comparando contagem de linhas e duração.
- 🟡 **Como reverter (rollback):** voltar o agendamento para o script pandas; o motor não altera a fonte.
- 🟡 **Monitoramento pós-deploy:** duração total, `rows_written` contra a contagem da origem, pico do pool e RSS.

---

## 14. Open Questions

| # | Pergunta | Impacto | Dono | Prazo |
|---|---------|---------|------|-------|
| OQ-01 | 🟡 ⚠️ ABERTO: o MVP precisa retomar por partição após falha (pendência do PRD)? | Alto | Alex | antes do `solucao-plano` |
| OQ-02 | 🟡 ⚠️ ABERTO: o fator 4 em `partitions(parallelism × 4)` deve virar campo do YAML? | Baixo | Alex | depois do primeiro benchmark |
| OQ-03 | 🟡 ⚠️ ABERTO: qual é o volume da carga de referência (linhas e GB) para medir RNF-01? | Alto | Alex | antes da medição |

---

## 15. Decisões Tomadas (Decision Log)

| Decisão | Alternativas consideradas | Racional |
|---------|--------------------------|---------|
| 🟡 Pedir `parallelism × 4` partições | Exatamente `parallelism` | 🟡 Partições menores equilibram faixas de chave desiguais; uma partição lenta não segura uma vCPU sozinha no fim da carga. |
| 🟡 Tudo ou nada (commit/abort global) | Commit por partição | 🟡 Evita entregar ao negócio dados parciais sem aviso. |
| 🟡 Reservar memória antes dos transforms | Reservar só depois | 🟡 O batch de entrada já ocupa memória; reservar depois deixaria picos fora da contabilidade. |
| 🟡 Logs via `tracing` em stderr | Métricas Prometheus | 🟡 Atende a jornada da persona sem dependências externas; métricas podem vir depois. |

---

## Apêndice

### Referências
- 🟡 `_cegab_rs/prd.md`, seções 3, 4, 8 e 9.
- 🟡 `crates/etl-core/src/runtime.rs`, `source.rs`, `sink.rs` e `transform.rs`.
- 🟡 Spec `pool-memoria.md`.

### Histórico de Revisões
| Versão | Data | Autor | Mudanças |
|--------|------|-------|---------|
| 1.0 | 2026-12-19 | solucao-spec-sdd | Criação inicial |

---

## Relatório de avaliação

🟡 **Score total:** 100.0/100 (⭐ Excelente — Pronta para implementação)
🟡 **Iterações:** 1 (100 na primeira avaliação)
🟡 **Avaliado por:** `scripts/spec_scorer.py` em 2026-12-19T15:41:11-03:00

| Dimensão | Score | Contribuição |
|---|---|---|
| Completude | 100% | 30.0 |
| Testabilidade | 100% | 25.0 |
| Clareza | 100% | 20.0 |
| Escopo | 100% | 15.0 |
| Edge Cases | 100% | 10.0 |

**Gaps críticos:**
- Nenhum.

**Sugestões do scorer:**
- Nenhuma do scorer automático.

**Observação de revisão:** 🟡 o scorer mede a estrutura da spec, não o mérito técnico. Há 3 questão(ões) em aberto (seção 14) que precisam de decisão humana antes do `solucao-plano`.

---
Gerado por solucao-spec-sdd em 2026-12-19T15:41:11-03:00
Fonte: prd.md
