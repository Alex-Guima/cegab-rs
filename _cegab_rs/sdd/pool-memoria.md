# Spec: Pool de memória (pool-memoria)

> Selo 🟡 PLANEJADO em todos os itens. Spec forward derivada de `prd.md`; nada aqui foi extraído de código em produção.

**Versão:** 1.0
**Status:** Rascunho
**Autor:** solucao-spec-sdd
**Data:** 2026-12-19
**Reviewers:** Alex
**Crate:** `etl-core` (módulo `memory`)

---

## 1. Resumo

🟡 O pool de memória é um orçamento de bytes compartilhado por toda a pipeline. Todo batch Arrow em trânsito, da leitura na fonte até a escrita no sink, ocupa uma reserva do pool. Quando o orçamento está cheio, quem pede memória aguarda a liberação, e é isso que faz um sink lento frear uma fonte rápida (backpressure). O objetivo é garantir a métrica do PRD: o uso de memória nunca ultrapassa o limite configurado.

---

## 2. Contexto e Motivação

**Problema:**
🟡 Os scripts pandas atuais carregam a tabela inteira em memória e estouram nas cargas noturnas de tabelas grandes. Sem um teto explícito, um motor paralelo repete o problema: com 4 partições lendo do PostgreSQL mais depressa do que o Parquet grava, os batches se acumulam até esgotar a RAM.

**Evidências:**
🟡 `ideation.md` e `prd.md`: cargas de até 42 h, com estouro de memória; a máquina-alvo tem no máximo 6 GB de RAM e 4 vCPUs.

**Por que agora:**
🟡 O pool é a peça de que o runtime, o sink e a métrica de memória dependem. Hoje `MemoryPool::new` e `MemoryPool::reserve` são `todo!()`.

---

## 3. Goals (Objetivos)

- [ ] 🟡 G-01: O total de bytes reservados nunca ultrapassa `limit_bytes`, em nenhum instante da execução.
- [ ] 🟡 G-02: Quem pede memória com o orçamento cheio aguarda, sem erro e sem ocupar CPU, até haver espaço.
- [ ] 🟡 G-03: A memória volta ao orçamento de forma automática quando a reserva é descartada (drop), inclusive em caminhos de erro e cancelamento.
- [ ] 🟡 G-04: O pool expõe uso atual, limite e pico, para os logs de observabilidade.

**Métricas de sucesso:**

| Métrica | Baseline atual | Target | Prazo |
|---------|---------------|--------|-------|
| 🟡 Ultrapassagens do limite do pool em uma carga completa | sem pool (estoura a RAM) | 0 | 3 meses |
| 🟡 Bytes vazados após o fim da execução (`used()` com zero reservas vivas) | não medido | 0 bytes | 3 meses |
| 🟡 Custo de `reserve` sem contenção | não medido | < 5 µs por chamada (p99) | 3 meses |

---

## 4. Non-Goals (Fora do Escopo)

- 🟡 NG-01: Spill para disco quando o orçamento esgota. O módulo já prevê o ponto de extensão; fica para depois do MVP (operadores com estado, como aggregate e join).
- 🟡 NG-02: Contabilizar a memória interna do driver `tokio-postgres` ou os buffers internos do writer Parquet; o pool conta apenas os batches Arrow em trânsito (ver spec `sink-parquet`, que limita os buffers do writer por configuração).
- 🟡 NG-03: Pools separados por partição ou por estágio. Há um único orçamento global por pipeline.
- 🟡 NG-04: Prioridade entre partições. A ordem de atendimento é FIFO.

---

## 5. Usuários e Personas

**Usuário primário:** 🟡 O Engenheiro de Dados (ver `personas.md`), que define `execution.memory_limit_mb` no YAML e espera que a carga nunca passe desse valor.

**Usuário secundário:** 🟡 Os componentes internos `runtime-execucao` (pede e libera reservas por batch) e `cli` (lê uso, limite e pico para os logs).

**Jornada atual (sem a feature):**
1. 🟡 O engenheiro dispara a carga em pandas.
2. 🟡 O processo cresce até a RAM da máquina e morre por OOM.
3. 🟡 Pela manhã, encontra a carga incompleta e precisa reexecutar.

**Jornada futura (com a feature):**
1. 🟡 O engenheiro define `memory_limit_mb: 3072` no YAML.
2. 🟡 Durante a carga, o motor desacelera a leitura sempre que o orçamento enche.
3. 🟡 O log final mostra o pico do pool abaixo de 3072 MB e a carga concluída.

---

## 6. Requisitos Funcionais

### 6.1 Requisitos Principais

| ID | Requisito | Prioridade | Critério de Aceite |
|----|-----------|-----------|-------------------|
| RF-01 | 🟡 O sistema deve criar o pool com `MemoryPool::new(limit_bytes)`, guardando o limite em bytes exatos. | Must | 🟡 `MemoryPool::new(1_048_576).limit()` retorna `1_048_576`. |
| RF-02 | 🟡 O sistema deve conceder de imediato `reserve(bytes)` quando `used() + bytes <= limit()`, somando `bytes` a `used()`. | Must | 🟡 Pool de 1000 bytes: `reserve(600)` conclui sem aguardar e `used()` passa a 600. |
| RF-03 | 🟡 O sistema deve suspender (await) `reserve(bytes)` quando `used() + bytes > limit()`, até que liberações tornem o pedido possível. | Must | 🟡 Pool de 1000 com 600 reservados: `reserve(500)` só conclui depois que a reserva de 600 é descartada. |
| RF-04 | 🟡 O sistema deve devolver ao pool os bytes de uma `Reservation` quando ela é descartada (drop). | Must | 🟡 Após o drop da reserva de 600, `used()` volta a 0. |
| RF-05 | 🟡 O sistema deve falhar de imediato com `EtlError::Execution` quando `bytes > limit()`, sem aguardar, com mensagem contendo `bytes` e `limit()`. | Must | 🟡 Pool de 1000: `reserve(1001)` retorna erro cuja mensagem contém `1001` e `1000`. |
| RF-06 | 🟡 O sistema deve atender os pedidos suspensos em ordem FIFO, sem que um pedido pequeno ultrapasse um grande que chegou antes. | Must | 🟡 Pool de 1000 cheio; chegam `reserve(800)` e depois `reserve(100)`; ao liberar 1000, o de 800 conclui antes do de 100. |
| RF-07 | 🟡 O sistema deve compartilhar o mesmo orçamento entre todos os clones de `MemoryPool`. | Must | 🟡 `a = pool.clone()`; após `a.reserve(600)`, `pool.used()` retorna 600. |
| RF-08 | 🟡 O sistema deve permitir ajustar uma reserva com `Reservation::resize(new_bytes)`: reduzir devolve a diferença de imediato; aumentar aguarda como em RF-03 e falha como em RF-05. | Must | 🟡 Reserva de 600 com `resize(200)` deixa `used()` em 200; `resize(1200)` em pool de 1000 retorna erro. |
| RF-09 | 🟡 O sistema deve expor `used()`, `limit()`, `peak()` e `Reservation::size()`, sem bloqueio. | Must | 🟡 Após reservar 600, liberar e reservar 300, `peak()` retorna 600 e `used()` retorna 300. |
| RF-10 | 🟡 O sistema deve conceder `reserve(0)` de imediato, sem alterar `used()`. | Should | 🟡 `reserve(0)` conclui com o pool cheio. |
| RF-11 | 🟡 O sistema deve oferecer `try_reserve(bytes)` síncrono, que retorna `None` em vez de aguardar. | Could | 🟡 Pool cheio: `try_reserve(1)` retorna `None`. |

### 6.2 Fluxo Principal (Happy Path)

1. 🟡 O runtime cria `MemoryPool::new(memory_limit_mb × 1_048_576)` no início do `Pipeline::run`.
2. 🟡 O runtime clona o pool para cada tarefa leitora de partição.
3. 🟡 A tarefa leitora recebe um batch da fonte e pede `reserve(batch.get_array_memory_size())`.
4. 🟡 O sistema concede a reserva; o batch segue pelo canal limitado junto com a sua `Reservation`.
5. 🟡 A tarefa escritora grava o batch no sink e descarta a reserva; o sistema devolve os bytes ao orçamento.
6. 🟡 Resultado: ao fim da carga, `used()` é 0 e `peak()` é menor ou igual a `limit()`.

### 6.3 Fluxos Alternativos

**Fluxo Alternativo A, orçamento cheio (backpressure):**
1. 🟡 No passo 3, `used() + bytes > limit()`.
2. 🟡 O sistema suspende a tarefa leitora, que deixa de puxar batches da fonte; o cursor do PostgreSQL fica parado.
3. 🟡 Quando a escritora libera reservas, o sistema retoma o pedido mais antigo da fila.

**Fluxo Alternativo B, transform reduz o batch:**
1. 🟡 Após o `filter`, o batch de saída ocupa menos bytes que o de entrada.
2. 🟡 A tarefa leitora chama `resize(novo_tamanho)` e o sistema devolve a diferença ao orçamento antes do envio pelo canal.

---

## 7. Requisitos Não-Funcionais

| ID | Requisito | Valor alvo | Observação |
|----|-----------|-----------|------------|
| RNF-01 | 🟡 Desempenho de `reserve` sem contenção | p99 < 5 µs | 🟡 Medido em benchmark com 1 milhão de chamadas. |
| RNF-02 | 🟡 Faixa de limites suportados | de 1 byte até 64 GiB | 🟡 Reservas individuais de até `limit()`; a máquina-alvo usa até 6 GB. |
| RNF-03 | 🟡 Segurança de concorrência | `Send + Sync`; uso por até 64 tarefas simultâneas | 🟡 Verificado com teste de estresse de 64 tarefas por 10 s. |
| RNF-04 | 🟡 Cancelamento seguro | 0 bytes vazados | 🟡 Um `reserve` suspenso cujo future é descartado não deixa bytes reservados. |

---

## 8. Design e Interface

**Componentes afetados:** 🟡 `etl-core::memory` (`MemoryPool`, `Reservation`); consumidores: `etl-core::runtime` e `etl-cli`.

**Comportamento esperado:**
🟡 API pública (assinaturas existentes mais as novas):

```rust
impl MemoryPool {
    pub fn new(limit_bytes: usize) -> Self;                         // existente
    pub async fn reserve(&self, bytes: usize) -> Result<Reservation>; // existente
    pub fn try_reserve(&self, bytes: usize) -> Option<Reservation>;   // novo (Could)
    pub fn used(&self) -> usize;                                      // novo
    pub fn limit(&self) -> usize;                                     // novo
    pub fn peak(&self) -> usize;                                      // novo
}
impl Reservation {
    pub fn size(&self) -> usize;                                      // novo
    pub async fn resize(&mut self, new_bytes: usize) -> Result<()>;   // novo
}
impl Drop for Reservation { /* devolve size() ao pool */ }
```

**Estados da UI:**
- 🟡 Estado vazio: `used() == 0`, sem reservas vivas.
- 🟡 Estado de carregamento: há reservas vivas e `used() <= limit()`.
- 🟡 Estado de erro: `reserve` com `bytes > limit()` retorna `EtlError::Execution`.
- 🟡 Estado de sucesso: ao fim da execução, `used() == 0` e `peak() <= limit()`.

---

## 9. Modelo de Dados

🟡 Não há dados persistidos. Estado em memória:

```
MemoryPool {
  limit: usize        // teto em bytes, imutável
  used: usize         // bytes reservados agora
  peak: usize         // maior valor de used desde a criação
  fila: FIFO          // pedidos suspensos, por ordem de chegada
}
Reservation {
  size: usize         // bytes desta reserva
  pool: MemoryPool    // referência ao orçamento compartilhado
}
```

**Migrações necessárias:** 🟡 Não.

---

## 10. Integrações e Dependências

| Dependência | Tipo | Impacto se indisponível |
|-------------|------|------------------------|
| 🟡 `tokio` (primitivas `sync`) | Obrigatória | 🟡 Sem ela não há espera assíncrona; já declarada no workspace. |
| 🟡 `arrow` (`RecordBatch::get_array_memory_size`) | Obrigatória | 🟡 Fonte do tamanho de cada batch; já declarada. |
| 🟡 `runtime-execucao` | Consumidor | 🟡 Sem o runtime, o pool não é exercitado em produção. |

---

## 11. Edge Cases e Tratamento de Erros

| Cenário | Trigger | Comportamento esperado |
|---------|---------|----------------------|
| 🟡 EC-01: Batch maior que o pool | `reserve(bytes)` com `bytes > limit()` | 🟡 Falha imediata com `EtlError::Execution("batch de N bytes excede o limite do pool de M bytes; reduza batch_size ou aumente memory_limit_mb")`. Sem isso, a tarefa aguardaria para sempre (deadlock). |
| 🟡 EC-02: Cancelamento durante a espera | Future de `reserve` descartado (pipeline abortada após falha em outra partição) | 🟡 O pedido sai da fila sem reservar bytes; `used()` não muda. |
| 🟡 EC-03: Pânico com reserva viva | Pânico na tarefa que segura a `Reservation` | 🟡 O unwinding executa o `Drop` e devolve os bytes ao pool. |
| 🟡 EC-04: Inanição de pedido grande | Fluxo contínuo de pedidos pequenos com um pedido grande na fila | 🟡 FIFO (RF-06): o pedido grande é atendido antes dos que chegaram depois dele. |
| 🟡 EC-05: Limite zero | `MemoryPool::new(0)` | 🟡 Todo `reserve(bytes > 0)` falha por EC-01. A validação do YAML (spec `config-yaml`) impede `memory_limit_mb` menor que 1. |
| 🟡 EC-06: Falha do sink que nunca libera | Writer travado segurando reservas | 🟡 O pool não tem timeout próprio; a falha do writer encerra a partição e o drop das reservas devolve os bytes. |

---

## 12. Segurança e Privacidade

- 🟡 **Autenticação:** não se aplica; componente interno da biblioteca.
- 🟡 **Autorização:** não se aplica.
- 🟡 **Dados sensíveis:** o pool não lê o conteúdo dos batches, apenas os tamanhos.
- 🟡 **Auditoria:** uso, limite e pico vão para os logs de progresso (spec `runtime-execucao`).

---

## 13. Plano de Rollout

- 🟡 **Estratégia:** big bang interno; o pool entra junto com o runtime, já que hoje nada o usa.
- 🟡 **Como reverter (rollback):** reverter o commit do módulo `memory`; não há estado persistido.
- 🟡 **Monitoramento pós-deploy:** comparar `peak()` com o limite e com o RSS do processo nas primeiras cargas noturnas.

---

## 14. Open Questions

| # | Pergunta | Impacto | Dono | Prazo |
|---|---------|---------|------|-------|
| OQ-01 | 🟡 ⚠️ ABERTO: os buffers internos do writer Parquet devem entrar no pool (hoje ficam fora, limitados por `max_row_group_bytes`)? | Alto | Alex | antes do `solucao-plano` |
| OQ-02 | 🟡 ⚠️ ABERTO: `get_array_memory_size()` conta buffers compartilhados entre batches mais de uma vez; a superestimativa é aceitável no MVP? | Médio | Alex | antes do `solucao-plano` |

---

## 15. Decisões Tomadas (Decision Log)

| Decisão | Alternativas consideradas | Racional |
|---------|--------------------------|---------|
| 🟡 Orçamento global único por pipeline | Orçamento por partição | 🟡 A métrica do PRD é sobre o total; um orçamento global aproveita melhor a memória quando as partições têm tamanhos desiguais. |
| 🟡 Erro imediato para pedido maior que o limite | Aguardar indefinidamente; conceder acima do limite | 🟡 Aguardar causa deadlock; conceder viola G-01. |
| 🟡 Atendimento FIFO | Primeiro que couber | 🟡 Evita inanição de batches grandes. |
| 🟡 Contabilidade em bytes exatos, com limites acima de 4 GiB | Blocos de 1 KiB | 🟡 O limite de 6 GB da máquina exige suportar valores acima de `u32::MAX`; a unidade interna é livre desde que RNF-02 seja cumprido. |

---

## Apêndice

### Referências
- 🟡 `_cegab_rs/prd.md`, seções 3, 4 e 6.
- 🟡 `crates/etl-core/src/memory.rs` (assinaturas atuais).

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

**Observação de revisão:** 🟡 o scorer mede a estrutura da spec, não o mérito técnico. Há 2 questão(ões) em aberto (seção 14) que precisam de decisão humana antes do `solucao-plano`.

---
Gerado por solucao-spec-sdd em 2026-12-19T15:41:11-03:00
Fonte: prd.md
