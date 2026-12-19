# PRD: Motor ETL (cegab-rs)

> Selo 🟡 PLANEJADO. Documento gerado a partir de ideation + personas.

**Versão:** 1.0
**Data:** 2026-12-19T15:30:55-03:00
**Autor:** solucao-desenhista-tecnico
**Status:** rascunho

---

## 1. Problema

🟡 As cargas noturnas de tabelas grandes do PostgreSQL rodam hoje em scripts Python com pandas, que carregam todo o conjunto de dados em memória. O resultado é duplo: os jobs **estouram a memória** e **demoram demais**, chegando a **42 horas** de execução. Os dados chegam à área de negócio com dias de atraso.

🟡 Além disso, a equipe quer **declarar as pipelines em arquivos YAML**, em vez de codificar cada carga em um script.

🟡 A evolução proposta é completar o Motor ETL em Rust sobre Apache Arrow. O motor processa os dados em batches com memória limitada por um pool, sem depender de engines externas.

### Quem sente
🟡 **O Engenheiro de Dados**, ao chegar de manhã e encontrar a carga noturna ainda rodando ou interrompida por estouro de memória.

🟡 **A área de negócio**, de forma indireta: recebe os dados atualizados com atraso de horas ou dias.

---

## 2. Personas-alvo

🟡 Referência completa em [`personas.md`](./personas.md). Resumo:

- **Engenheiro de Dados**: 🟡 avançado em SQL e Python; define pipelines em YAML e as executa via CLI. Sua dor é que os ETLs em pandas carregam tudo em memória: são lentos e estouram nas cargas noturnas de tabelas grandes.

---

## 3. Métricas de sucesso

🟡 As métricas vêm do `ideation.md`. A meta de tempo vale para a máquina-alvo descrita na seção 6.

| Métrica | Unidade | Alvo | Prazo |
|---|---|---|---|
| 🟡 Duração da carga noturna de referência, de ponta a ponta | horas | 🟡 < 4 h (hoje: 42 h) | 🟡 3 meses |
| 🟡 Uso de memória frente ao limite configurado no pool | número de ultrapassagens do limite | 🟡 0 (nunca ultrapassar) | 🟡 3 meses |
| 🟡 Pico de memória do processo na máquina-alvo | GB | 🟡 ≤ 6 GB (limite físico da máquina) | 🟡 3 meses |
| 🟡 Volume da carga de referência | linhas / GB | 🟡 [INDEFINIDO, validar com usuário] | 🟡 antes da medição |

---

## 4. Escopo (in)

🟡 O MVP cobre a jornada da persona, do YAML até os dados entregues, com origem PostgreSQL e destino Parquet. O formato-alvo do YAML é o de `examples/pipeline.yaml`.

- 🟡 **Fonte PostgreSQL** (já funcional): schema derivado da consulta, partições por faixa de chave inteira, cursor no servidor, saída em `RecordBatch` Arrow.
- 🟡 **Runtime de execução**: as partições rodam em paralelo, com uma tarefa leitora (que aplica os transforms) ligada a uma tarefa escritora por um canal limitado.
- 🟡 **Pool de memória**: limita os bytes em trânsito e aplica backpressure, de modo que sinks lentos freiem fontes rápidas e o limite configurado nunca seja ultrapassado.
- 🟡 **Transforms `filter` e `select`**: predicado sobre colunas, e projeção com renomeação (`amount as total`).
- 🟡 **Sink Parquet**: escrita em diretório de saída, com compressão (snappy e zstd disponíveis no workspace).
- 🟡 **Configuração YAML**: nome da pipeline, `execution.parallelism`, `execution.memory_limit_mb`, `source`, `transforms` e `sink`; variáveis de ambiente expandidas (por exemplo, `${ORDERS_DB_URL}`).
- 🟡 **CLI `etl validate`**: valida o YAML e o schema antes do agendamento (jornada, passo 2).
- 🟡 **CLI `etl run`**: executa a pipeline e pode ser chamada por um agendador (jornada, passo 4).
- 🟡 **Observabilidade da execução**: registros (logs) de progresso por partição, linhas e batches processados e consumo de memória frente ao limite do pool (jornada, passo 5).

---

## 5. Não-objetivos (out)

🟡 Os itens abaixo ficam **fora do MVP**, mas **não são descartados**: entram no roadmap depois que o MVP for validado contra as métricas da seção 3.

- 🟡 Streaming com Kafka e checkpoints (pós-MVP).
- 🟡 Fontes além do PostgreSQL: MySQL e arquivos (pós-MVP).
- 🟡 Transforms além de filter/select: aggregate, join e dedupe (pós-MVP).
- 🟡 Sinks além do Parquet: bancos de dados, Kafka, Delta e Iceberg (pós-MVP).
- 🟡 Uso de engines externas de execução, como DataFusion ou Polars (descartado por princípio, conforme o `ideation.md` e o README).

---

## 6. Restrições

| Tipo | Descrição |
|---|---|
| 🟡 Técnica | 🟡 Rust (edition 2024, rust-version 1.85) sobre Apache Arrow, com engine de execução própria e o mínimo de dependências externas. |
| 🟡 Infraestrutura | 🟡 A máquina da carga noturna tem **no máximo 6 GB de memória e 4 vCPUs**. O limite do pool e o paralelismo devem caber nesse envelope. |
| 🟡 Prazo | 🟡 Métricas de sucesso avaliadas em 3 meses (conforme o `ideation.md`). |
| 🟡 Compliance | 🟡 [INDEFINIDO, validar com usuário] |
| 🟡 Orçamento | 🟡 [INDEFINIDO, validar com usuário] |

---

## 7. Dependências externas

- 🟡 **Banco PostgreSQL de origem**, acessado pela rede (a CI testa contra o PostgreSQL 16).
- 🟡 **Sistema de arquivos de destino** para os arquivos Parquet.
- 🟡 **Agendador** da carga noturna (cron ou orquestrador): [INDEFINIDO, validar com usuário].
- 🟡 **Bibliotecas Rust** já declaradas no workspace: `arrow`, `parquet`, `tokio`, `tokio-postgres`, `serde_yaml_ng`, `clap` e `tracing`.

---

## 8. Riscos

| Risco | Impacto | Probabilidade | Mitigação proposta |
|---|---|---|---|
| 🟡 O gargalo está no PostgreSQL ou na rede, e não no processamento (premissa do `ideation.md`) | 🟡 alto | 🟡 [INDEFINIDO] | 🟡 Medir cedo o tempo de leitura pura da tabela de referência (por exemplo, com o `pg_preview`) antes de otimizar o processamento. |
| 🟡 A tabela de referência não tem coluna inteira para particionar e cai em partição única | 🟡 alto | 🟡 média | 🟡 Verificar o schema da tabela; se necessário, prever outra estratégia de particionamento no roadmap. |
| 🟡 Buffers de escrita do Parquet (row groups) consomem memória fora da contabilidade do pool | 🟡 alto | 🟡 média | 🟡 Contabilizar no pool os buffers do writer e limitar o tamanho dos row groups. |
| 🟡 Com 4 vCPUs e 6 GB, o paralelismo não basta para sair de 42 h e chegar a menos de 4 h | 🟡 alto | 🟡 [INDEFINIDO] | 🟡 Definir o volume de referência e fazer um benchmark de vazão (linhas/s por partição) logo no primeiro incremento. |
| 🟡 Colunas de tipos não suportados quebram o schema | 🟡 médio | 🟡 média | 🟡 `etl validate` acusa o erro antes do agendamento; documentar o cast na query (`col::text`). |
| 🟡 Falha no meio da carga obriga a reiniciar tudo | 🟡 médio | 🟡 [INDEFINIDO] | 🟡 [INDEFINIDO, validar com usuário]: definir se o MVP precisa de reexecução por partição. |

---

## 9. Critérios de aceite (alto nível)

- 🟡 **Dado** um YAML válido no formato de `examples/pipeline.yaml`, **Quando** o Engenheiro de Dados roda `etl validate`, **Então** a CLI confirma a validade ou aponta o erro (campo, tipo ou schema) sem iniciar a carga.
- 🟡 **Dado** a carga noturna de referência na máquina de 6 GB e 4 vCPUs, **Quando** o Engenheiro de Dados roda `etl run`, **Então** a carga termina em menos de 4 h e gera os arquivos Parquet no destino.
- 🟡 **Dado** um `memory_limit_mb` configurado, **Quando** o sink é mais lento que a fonte, **Então** o motor aplica backpressure e o uso de memória do pool nunca ultrapassa o limite.
- 🟡 **Dado** uma execução em andamento, **Quando** o Engenheiro de Dados consulta os logs, **Então** vê o progresso por partição e o consumo de memória frente ao limite.

---

## Pendências de cobertura

- 🟡 Volume da carga de referência (linhas e GB), necessário para medir a meta de menos de 4 h.
- 🟡 Probabilidade de o gargalo estar no PostgreSQL ou na rede (validar a premissa por medição).
- 🟡 Compliance (por exemplo, LGPD sobre os dados extraídos).
- 🟡 Orçamento.
- 🟡 Agendador da carga noturna.
- 🟡 Necessidade de reexecução ou retomada por partição em caso de falha.

---

Gerado por solucao-desenhista-tecnico em 2026-12-19T15:30:55-03:00
Fontes: ideation.md, personas.md, respostas de cobertura do usuário; contexto técnico de README.md, Cargo.toml e examples/pipeline.yaml
