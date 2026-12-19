# Spec: Sink Parquet (sink-parquet)

> Selo 🟡 PLANEJADO em todos os itens. Spec forward derivada de `prd.md`; nada aqui foi extraído de código em produção.

**Versão:** 1.0
**Status:** Rascunho
**Autor:** solucao-spec-sdd
**Data:** 2026-12-19
**Reviewers:** Alex
**Crate:** `etl-sinks` (módulo `parquet`)

---

## 1. Resumo

🟡 O sink Parquet grava a saída da pipeline em um diretório, com um arquivo por partição. Durante a execução, os arquivos ficam em `<dir>/_staging`; só no commit eles vão para `<dir>`, substituindo a carga anterior, e um marcador `_SUCCESS` é criado. Se a execução falhar, o abort apaga o staging e a carga anterior continua intacta. O writer limita o tamanho dos row groups em memória, para caber no envelope de 6 GB da máquina-alvo.

---

## 2. Contexto e Motivação

**Problema:**
🟡 A área de negócio consome o resultado da carga noturna. Se a carga falha no meio, ela não pode encontrar uma mistura de arquivos novos e antigos. E um writer Parquet que acumula row groups grandes em memória pode estourar a RAM, mesmo com o pool de memória controlando os batches em trânsito.

**Evidências:**
🟡 `prd.md`, seção 4: Parquet é o destino do MVP; seção 8: risco de buffers do writer fora do pool, com mitigação por limite de row group.

**Por que agora:**
🟡 `ParquetSink::open`, `commit` e `abort` são `todo!()`; o sink é o último elo da jornada da persona (disponibilizar os dados).

---

## 3. Goals (Objetivos)

- [ ] 🟡 G-01: Gravar um arquivo Parquet por partição, legível por ferramentas padrão (pyarrow, DuckDB, Spark).
- [ ] 🟡 G-02: Expor no destino só cargas completas: tudo ou nada, com marcador `_SUCCESS`.
- [ ] 🟡 G-03: Limitar a memória de cada writer a `max_row_group_bytes` (padrão 64 MiB) de dados em buffer.
- [ ] 🟡 G-04: Preservar no Parquet os tipos Arrow da fonte, incluindo `Decimal128` e timestamps com fuso.

**Métricas de sucesso:**

| Métrica | Baseline atual | Target | Prazo |
|---------|---------------|--------|-------|
| 🟡 Buffer de um writer em memória | não se aplica | ≤ 64 MiB (padrão) mais um batch | 3 meses |
| 🟡 Vazão de escrita por writer com zstd | não medido | ≥ 100 MB/s de dados Arrow em 1 vCPU | 3 meses |
| 🟡 Cargas com falha que alteram o destino | não se aplica | 0 | 3 meses |

---

## 4. Non-Goals (Fora do Escopo)

- 🟡 NG-01: Particionamento estilo Hive por valor de coluna (`dt=2026-12-19/`).
- 🟡 NG-02: Formatos de tabela (Delta Lake, Iceberg) e destinos em armazenamento de objetos (S3, GCS); previstos para depois do MVP.
- 🟡 NG-03: Gravação incremental (append) sobre a carga anterior; cada execução substitui a saída.
- 🟡 NG-04: Outros sinks (bancos de dados, Kafka); previstos para depois do MVP.
- 🟡 NG-05: Troca atômica do diretório inteiro; a substituição é arquivo a arquivo, sinalizada por `_SUCCESS` (ver OQ-01).

---

## 5. Usuários e Personas

**Usuário primário:** 🟡 O Engenheiro de Dados, que configura `sink.path` no YAML e entrega a pasta à área de negócio.

**Usuário secundário:** 🟡 Os consumidores dos dados (área de negócio e suas ferramentas), que leem `<dir>` depois de ver `_SUCCESS`; e o `runtime-execucao`, que chama `open`, `commit` e `abort`.

**Jornada atual (sem a feature):**
1. 🟡 O script pandas grava a saída direto no destino.
2. 🟡 Uma falha no meio deixa arquivos parciais, e o negócio não sabe se a carga terminou.

**Jornada futura (com a feature):**
1. 🟡 O motor grava em `_staging` durante a carga.
2. 🟡 No commit, os arquivos vão para `<dir>` e o `_SUCCESS` é criado.
3. 🟡 O negócio lê a pasta sabendo que a carga está completa.

---

## 6. Requisitos Funcionais

### 6.1 Requisitos Principais

| ID | Requisito | Prioridade | Critério de Aceite |
|----|-----------|-----------|-------------------|
| RF-01 | 🟡 O sistema deve, antes de abrir o primeiro writer da execução, criar `<dir>` e `<dir>/_staging` se não existirem e apagar o conteúdo remanescente de `<dir>/_staging`. | Must | 🟡 Com `_staging/part-00007.parquet` de uma execução anterior, após o primeiro `open` o arquivo não existe mais. |
| RF-02 | 🟡 O sistema deve, em `open(schema, partition)`, criar o writer de `<dir>/_staging/part-<partition com 5 dígitos>.parquet`, sem tocar no disco até o primeiro `write`. | Must | 🟡 `open(schema, 7)` seguido de um `write` cria `_staging/part-00007.parquet`. |
| RF-03 | 🟡 O sistema deve gravar cada batch recebido em `write`, encerrando o row group corrente quando ele atingir `max_row_group_rows` linhas ou `max_row_group_bytes` bytes em buffer, o que vier primeiro. | Must | 🟡 Com `max_row_group_rows: 1000` e 2500 linhas gravadas, o arquivo tem 3 row groups. |
| RF-04 | 🟡 O sistema deve, em `close`, finalizar o arquivo (footer Parquet) e retornar `WriteStats` com linhas e batches gravados. | Must | 🟡 Após `close`, o arquivo abre no pyarrow e `WriteStats.rows` é igual ao número de linhas lidas de volta. |
| RF-05 | 🟡 O sistema deve não criar arquivo para uma partição sem nenhuma linha gravada. | Must | 🟡 `open` seguido de `close` sem `write` não deixa arquivo em `_staging` e retorna `WriteStats { rows: 0, batches: 0 }`. |
| RF-06 | 🟡 O sistema deve, em `commit`, nesta ordem: (1) apagar `<dir>/_SUCCESS`; (2) apagar os `part-*.parquet` de `<dir>`; (3) renomear cada arquivo de `_staging` para `<dir>`; (4) remover `_staging`; (5) criar `<dir>/_SUCCESS`. | Must | 🟡 Carga anterior com 16 arquivos e nova com 12: após o commit, `<dir>` tem 12 `part-*.parquet` e `_SUCCESS`. |
| RF-07 | 🟡 O sistema deve gravar em `_SUCCESS` um JSON com `pipeline`, `finished_at` (RFC 3339, UTC), `files` e `rows`. | Should | 🟡 O conteúdo de `_SUCCESS` é JSON válido com `rows` igual à soma dos `WriteStats`. |
| RF-08 | 🟡 O sistema deve, em `abort`, apagar `<dir>/_staging` e não alterar nenhum outro arquivo de `<dir>`. | Must | 🟡 Após uma falha, `<dir>` mantém os arquivos e o `_SUCCESS` da carga anterior, byte a byte. |
| RF-09 | 🟡 O sistema deve aplicar a compressão configurada (`zstd` padrão, `snappy` ou `none`) a todas as colunas. | Must | 🟡 Os metadados do arquivo indicam `ZSTD` com a configuração padrão. |
| RF-10 | 🟡 O sistema deve gravar o schema Arrow nos metadados do Parquet, preservando `Decimal128(p, s)`, `Timestamp` com fuso (UTC) e nulabilidade. | Must | 🟡 Coluna `numeric(12,2)` do PostgreSQL volta como `Decimal128(12,2)` na leitura com pyarrow. |
| RF-11 | 🟡 O sistema deve permitir writers concorrentes, um por partição, sem coordenação entre eles. | Must | 🟡 Teste com 8 writers paralelos gera 8 arquivos íntegros. |
| RF-12 | 🟡 O sistema deve oferecer o construtor `ParquetSink::new(dir, ParquetOptions)` com os padrões da seção 9. | Must | 🟡 `ParquetSink::new(dir, ParquetOptions::default())` usa zstd, 131072 linhas e 64 MiB por row group. |

### 6.2 Fluxo Principal (Happy Path)

1. 🟡 O runtime chama `open(schema, i)` para cada partição; o sistema prepara `_staging` (RF-01) e cria o writer.
2. 🟡 O runtime chama `write(batch)` repetidas vezes; o sistema acumula e encerra row groups pelos limites (RF-03).
3. 🟡 O runtime chama `close()`; o sistema grava o footer e retorna `WriteStats`.
4. 🟡 Com todas as partições fechadas, o runtime chama `commit()`.
5. 🟡 O sistema substitui os arquivos de `<dir>` e cria `_SUCCESS` (RF-06).
6. 🟡 Resultado: `<dir>` contém só os arquivos da carga nova e o `_SUCCESS`.

### 6.3 Fluxos Alternativos

**Fluxo Alternativo A, falha durante a carga:**
1. 🟡 Uma partição falha e o runtime chama `abort()`.
2. 🟡 O sistema apaga `_staging`; a carga anterior em `<dir>` continua válida, com o `_SUCCESS` antigo.

**Fluxo Alternativo B, primeira execução:**
1. 🟡 `<dir>` não existe.
2. 🟡 O sistema cria `<dir>` e `_staging` (RF-01); no commit, os passos 1 e 2 de RF-06 não encontram nada para apagar.

---

## 7. Requisitos Não-Funcionais

| ID | Requisito | Valor alvo | Observação |
|----|-----------|-----------|------------|
| RNF-01 | 🟡 Memória por writer | ≤ `max_row_group_bytes` mais um batch | 🟡 Com 4 writers e o padrão de 64 MiB, ≤ 256 MiB fora do pool. |
| RNF-02 | 🟡 Desempenho | ≥ 100 MB/s por writer com zstd | 🟡 Benchmark com dados de `orders`. |
| RNF-03 | 🟡 Compatibilidade | arquivos legíveis por pyarrow ≥ 15, DuckDB ≥ 1.0 e Spark ≥ 3.5 | 🟡 Teste de leitura com pyarrow na CI. |
| RNF-04 | 🟡 Atomicidade por arquivo | rename no mesmo sistema de arquivos | 🟡 `_staging` fica dentro de `<dir>` para garantir isso. |

---

## 8. Design e Interface

**Componentes afetados:** 🟡 `etl-sinks::parquet::ParquetSink` e um novo `ParquetWriter` (impl `SinkWriter`).

**Comportamento esperado:**

```rust
pub struct ParquetOptions {
    pub compression: Compression,     // Zstd (padrão) | Snappy | None
    pub max_row_group_rows: usize,    // padrão 131_072
    pub max_row_group_bytes: usize,   // padrão 64 MiB
}
impl ParquetSink {
    pub fn new(dir: impl Into<PathBuf>, options: ParquetOptions) -> Self;
}
```

🟡 Layout do diretório de saída:

```
<dir>/
  part-00000.parquet
  part-00001.parquet
  ...
  _SUCCESS              (criado por último no commit)
  _staging/             (existe só durante a execução)
```

**Estados da UI:** (estado do diretório)
- 🟡 Estado vazio: carga sem linhas; `<dir>` só com `_SUCCESS` (`files: 0`, `rows: 0`).
- 🟡 Estado de carregamento: `_staging` existe; `<dir>` mantém a carga anterior.
- 🟡 Estado de erro: `_staging` removido; carga anterior intacta.
- 🟡 Estado de sucesso: arquivos novos em `<dir>` e `_SUCCESS` atualizado.

---

## 9. Modelo de Dados

🟡 Arquivos persistidos:

```
part-NNNNN.parquet {
  schema: schema Arrow de saída da pipeline (metadado ARROW:schema)
  row groups: ≤ max_row_group_rows linhas e ≤ max_row_group_bytes cada
  compressão: zstd | snappy | none
}
_SUCCESS (JSON) {
  pipeline: string      // nome da pipeline
  finished_at: string   // RFC 3339, UTC
  files: number         // arquivos part-* gravados
  rows: number          // total de linhas
}
```

**Migrações necessárias:** 🟡 Não.

---

## 10. Integrações e Dependências

| Dependência | Tipo | Impacto se indisponível |
|-------------|------|------------------------|
| 🟡 `parquet` (ArrowWriter, features `arrow`, `snap`, `zstd`) | Obrigatória | 🟡 Já declarada no workspace. |
| 🟡 Sistema de arquivos local de destino | Obrigatória | 🟡 Sem permissão ou sem espaço, a escrita falha (EC-01, EC-02). |
| 🟡 `tokio` (`spawn_blocking` para I/O de arquivo) | Obrigatória | 🟡 Já declarada. |
| 🟡 `runtime-execucao` | Consumidor | 🟡 Chama `open`, `commit` e `abort`. |

---

## 11. Edge Cases e Tratamento de Erros

| Cenário | Trigger | Comportamento esperado |
|---------|---------|----------------------|
| 🟡 EC-01: Disco cheio | `write` ou `close` com erro de I/O `ENOSPC` | 🟡 `EtlError::Sink` com o caminho do arquivo; o runtime chama `abort`, que apaga `_staging`. |
| 🟡 EC-02: Sem permissão | `<dir>` sem permissão de escrita | 🟡 Falha no primeiro `open` com `EtlError::Sink` citando o caminho; nenhum dado é lido além do primeiro batch. |
| 🟡 EC-03: `path` aponta para arquivo | `<dir>` existe e é um arquivo comum | 🟡 Falha no primeiro `open`: `sink 'parquet': <dir> não é um diretório`. |
| 🟡 EC-04: Falha no meio do commit | Erro ao renomear um arquivo no passo 3 de RF-06 | 🟡 `commit` retorna erro; `_SUCCESS` não é criado, sinalizando carga incompleta; os arquivos ainda em `_staging` ficam para a próxima execução limpar (RF-01). |
| 🟡 EC-05: Outros arquivos em `<dir>` | Arquivos que não seguem `part-*.parquet` nem `_SUCCESS` | 🟡 O commit não os apaga nem os altera. |
| 🟡 EC-06: Tipo Arrow sem mapeamento | Coluna de tipo não suportado pelo ArrowWriter | 🟡 Falha em `open` com a coluna e o tipo, antes de gravar dados. |
| 🟡 EC-07: Duas execuções simultâneas no mesmo `<dir>` | Agendamento sobreposto | 🟡 O sistema cria `<dir>/_staging/.lock` com o PID; uma segunda execução falha em `open` com `diretório em uso pelo processo N`. |

---

## 12. Segurança e Privacidade

- 🟡 **Autenticação:** não se aplica; usa as permissões do usuário do sistema operacional.
- 🟡 **Autorização:** arquivos criados com a umask do processo.
- 🟡 **Dados sensíveis:** o Parquet contém os dados da fonte sem mascaramento; a política de acesso à pasta fica com a equipe (compliance pendente no PRD).
- 🟡 **Auditoria:** `_SUCCESS` registra pipeline, horário, arquivos e linhas.

---

## 13. Plano de Rollout

- 🟡 **Estratégia:** gravar em um `<dir>` novo, ao lado da saída do pandas, durante 3 noites de execução paralela.
- 🟡 **Como reverter (rollback):** apontar os consumidores de volta para a saída do pandas.
- 🟡 **Monitoramento pós-deploy:** presença de `_SUCCESS` antes do expediente, `rows` contra a origem e tamanho total dos arquivos.

---

## 14. Open Questions

| # | Pergunta | Impacto | Dono | Prazo |
|---|---------|---------|------|-------|
| OQ-01 | 🟡 ⚠️ ABERTO: entre os passos 2 e 3 do commit, um consumidor que leia `<dir>` sem checar `_SUCCESS` vê a pasta incompleta. É aceitável, ou o MVP precisa de diretório versionado com ponteiro? | Alto | Alex | antes do `solucao-plano` |
| OQ-02 | 🟡 ⚠️ ABERTO: os buffers do writer devem entrar no pool de memória (spec `pool-memoria`, OQ-01)? | Médio | Alex | antes do `solucao-plano` |

---

## 15. Decisões Tomadas (Decision Log)

| Decisão | Alternativas consideradas | Racional |
|---------|--------------------------|---------|
| 🟡 Staging dentro de `<dir>` | Staging em `/tmp` | 🟡 O rename só é atômico no mesmo sistema de arquivos. |
| 🟡 zstd como compressão padrão | snappy | 🟡 Arquivos menores para o negócio; ambos já estão nas features do workspace. |
| 🟡 Substituir a carga anterior | Append | 🟡 A carga noturna é completa; append duplicaria dados. |
| 🟡 Marcador `_SUCCESS` | Sem marcador | 🟡 Convenção conhecida por Spark e Hadoop; sinal simples para os consumidores. |

---

## Apêndice

### Referências
- 🟡 `_cegab_rs/prd.md`, seções 4 e 8.
- 🟡 `crates/etl-sinks/src/parquet.rs` e `crates/etl-core/src/sink.rs`.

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
