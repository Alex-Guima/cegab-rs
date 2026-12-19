# Spec: Configuração YAML (config-yaml)

> Selo 🟡 PLANEJADO em todos os itens. Spec forward derivada de `prd.md`; nada aqui foi extraído de código em produção.

**Versão:** 1.0
**Status:** Rascunho
**Autor:** solucao-spec-sdd
**Data:** 2026-12-19
**Reviewers:** Alex
**Crate:** `etl-config`

---

## 1. Resumo

🟡 O componente lê um arquivo YAML de pipeline no formato de `examples/pipeline.yaml`, expande variáveis de ambiente `${VAR}`, valida todos os campos com mensagens que apontam arquivo, linha e campo, e monta a `etl_core::Pipeline` com a fonte PostgreSQL, os transforms e o sink Parquet. É o que permite ao Engenheiro de Dados declarar a carga em vez de programá-la.

---

## 2. Contexto e Motivação

**Problema:**
🟡 Hoje cada carga é um script Python. O PRD pede que as pipelines sejam especificadas em YAML. Um YAML mal escrito não pode ser descoberto só às 3 h da manhã, no meio da carga noturna.

**Evidências:**
🟡 `ideation.md` (pipeline em YAML) e `prd.md`, seção 4; `examples/pipeline.yaml` define o formato-alvo, hoje não interpretado.

**Por que agora:**
🟡 `PipelineSpec::from_file` e `build` são `todo!()`; sem eles a CLI não executa nenhuma pipeline.

---

## 3. Goals (Objetivos)

- [ ] 🟡 G-01: Aceitar sem alterações o arquivo `examples/pipeline.yaml`.
- [ ] 🟡 G-02: Rejeitar 100% dos campos desconhecidos, tipos errados e valores fora da faixa, com arquivo, linha e caminho do campo.
- [ ] 🟡 G-03: Expandir `${VAR}` em qualquer valor de texto, sem expor credenciais em logs ou erros.
- [ ] 🟡 G-04: Montar a `Pipeline` sem abrir conexões (a conexão fica para `plan`/`run`).

**Métricas de sucesso:**

| Métrica | Baseline atual | Target | Prazo |
|---------|---------------|--------|-------|
| 🟡 Tempo de `from_file` mais `build` para um YAML de até 100 KB | não medido | < 10 ms | 3 meses |
| 🟡 Erros de configuração que chegam à execução noturna | não medido | 0 | 3 meses |
| 🟡 Senhas exibidas em logs ou mensagens de erro | não medido | 0 ocorrências | 3 meses |

---

## 4. Non-Goals (Fora do Escopo)

- 🟡 NG-01: Vários pipelines em um mesmo arquivo, ou includes entre arquivos YAML.
- 🟡 NG-02: Templates com lógica (condicionais, laços) além da expansão `${VAR}`.
- 🟡 NG-03: Leitura de segredos de cofres externos (Vault, AWS Secrets Manager); só variáveis de ambiente.
- 🟡 NG-04: Tipos de fonte, transform e sink além de `postgres`, `filter`, `select` e `parquet`; os demais vêm depois do MVP.
- 🟡 NG-05: Valores padrão definidos em arquivo global de configuração.

---

## 5. Usuários e Personas

**Usuário primário:** 🟡 O Engenheiro de Dados, que escreve o YAML da pipeline (passo 1 da jornada em `personas.md`).

**Usuário secundário:** 🟡 O componente `cli`, que chama `from_file` e `build` em `etl validate` e `etl run`.

**Jornada atual (sem a feature):**
1. 🟡 O engenheiro copia e adapta um script pandas para cada carga.
2. 🟡 Credenciais e parâmetros ficam espalhados no código.

**Jornada futura (com a feature):**
1. 🟡 O engenheiro escreve um YAML de cerca de 20 linhas, com a URL do banco em `${ORDERS_DB_URL}`.
2. 🟡 `etl validate` aponta qualquer erro com arquivo, linha e campo.
3. 🟡 O mesmo arquivo é agendado com `etl run`.

---

## 6. Requisitos Funcionais

### 6.1 Requisitos Principais

🟡 **Formato do arquivo (campos, tipos e padrões):**

| Campo | Tipo | Obrigatório | Padrão | Regra |
|---|---|---|---|---|
| 🟡 `name` | texto | sim | | 1 a 64 caracteres: letras ASCII, dígitos, `_` ou `-` |
| 🟡 `execution.parallelism` | inteiro | não | 4 | 1 a 256 |
| 🟡 `execution.memory_limit_mb` | inteiro | não | 1024 | 1 a 65536 |
| 🟡 `execution.channel_capacity` | inteiro | não | 4 | 1 a 1024 |
| 🟡 `execution.progress_interval_secs` | inteiro | não | 30 | 1 a 3600 |
| 🟡 `source.type` | texto | sim | | `postgres` |
| 🟡 `source.url` | texto | sim | | começa com `postgres://` ou `postgresql://` após a expansão |
| 🟡 `source.query` | texto | sim | | não vazio; não termina com `;` |
| 🟡 `source.partition_column` | texto | não | ausente (partição única) | nome de coluna inteira |
| 🟡 `source.batch_size` | inteiro | não | 8192 | 1 a 1048576 |
| 🟡 `transforms` | lista | não | lista vazia | cada item tem `type` |
| 🟡 `transforms[].type: filter` | | | | exige `predicate` (texto não vazio) |
| 🟡 `transforms[].type: select` | | | | exige `columns` (lista de texto, ≥ 1 item) |
| 🟡 `sink.type` | texto | sim | | `parquet` |
| 🟡 `sink.path` | texto | sim | | caminho do diretório de saída |
| 🟡 `sink.compression` | texto | não | `zstd` | `zstd`, `snappy` ou `none` |
| 🟡 `sink.max_row_group_rows` | inteiro | não | 131072 | 1 a 16777216 |
| 🟡 `sink.max_row_group_mb` | inteiro | não | 64 | 1 a 1024 |

| ID | Requisito | Prioridade | Critério de Aceite |
|----|-----------|-----------|-------------------|
| RF-01 | 🟡 O sistema deve ler o arquivo com `PipelineSpec::from_file(path)` e também oferecer `PipelineSpec::from_yaml_str(texto, origem)` para testes. | Must | 🟡 `from_file("examples/pipeline.yaml")` retorna `Ok` com `name == "orders_daily"`. |
| RF-02 | 🟡 O sistema deve aplicar os padrões da tabela de formato a todo campo opcional ausente. | Must | 🟡 YAML sem `execution` resulta em `parallelism = 4` e `memory_limit_mb = 1024`. |
| RF-03 | 🟡 O sistema deve rejeitar campos desconhecidos em qualquer nível, com o caminho do campo e a linha. | Must | 🟡 Campo `paralelism` em `execution` retorna erro contendo `execution.paralelism`, a linha e a sugestão `parallelism`. |
| RF-04 | 🟡 O sistema deve rejeitar tipos errados e valores fora da faixa da tabela, citando o campo, o valor recebido e a faixa válida. | Must | 🟡 `memory_limit_mb: 0` retorna erro contendo `execution.memory_limit_mb`, `0` e `1 a 65536`. |
| RF-05 | 🟡 O sistema deve substituir `${NOME}` em valores de texto pelo valor da variável de ambiente `NOME`, depois do parse do YAML; `$${` produz um `${` literal. | Must | 🟡 Com `ORDERS_DB_URL=postgres://u:p@h/db`, `source.url` vale `postgres://u:p@h/db`. |
| RF-06 | 🟡 O sistema deve falhar quando uma variável citada não estiver definida, citando o nome da variável e o campo. | Must | 🟡 Sem `ORDERS_DB_URL`, o erro contém `ORDERS_DB_URL` e `source.url`. |
| RF-07 | 🟡 O sistema deve interpretar cada entrada de `select.columns` como `origem` ou `origem as destino` (`as` sem diferenciar maiúsculas, com espaços em volta), gerando os pares `(origem, destino)` do `Select`. | Must | 🟡 `amount AS total` gera `("amount", "total")`; `id` gera `("id", "id")`. |
| RF-08 | 🟡 O sistema deve resolver `sink.path` relativo ao diretório do arquivo YAML, não ao diretório corrente. | Must | 🟡 YAML em `/etc/etl/orders.yaml` com `path: out/orders` grava em `/etc/etl/out/orders`. |
| RF-09 | 🟡 O sistema deve, em `build()`, montar a `Pipeline` com `PostgresSource::new`, os transforms na ordem do YAML, `ParquetSink::new` e o `ExecConfig` convertido (MB para bytes), sem abrir conexão. | Must | 🟡 `build()` conclui com o PostgreSQL desligado. |
| RF-10 | 🟡 O sistema deve mascarar a senha da URL (`postgres://u:***@h/db`) em todo `Debug`, `Display`, log ou mensagem de erro que inclua a configuração. | Must | 🟡 `format!("{:?}", spec)` não contém a senha. |
| RF-11 | 🟡 O sistema deve reportar todos os erros de validação encontrados, não só o primeiro, até o máximo de 20. | Should | 🟡 YAML com 3 campos inválidos gera um erro que lista os 3. |
| RF-12 | 🟡 O sistema deve gerar avisos (não erros) quando `memory_limit_mb` mais `parallelism × max_row_group_mb` passar de 6144 MB, o limite da máquina-alvo do PRD. | Could | 🟡 `memory_limit_mb: 6000` com `parallelism: 4` gera aviso contendo `6256 MB`. |

### 6.2 Fluxo Principal (Happy Path)

1. 🟡 A CLI chama `PipelineSpec::from_file("orders.yaml")`.
2. 🟡 O sistema lê o arquivo, faz o parse do YAML e verifica campos, tipos e faixas.
3. 🟡 O sistema expande as variáveis `${VAR}` e aplica os padrões.
4. 🟡 A CLI chama `spec.build()`; o sistema monta fonte, transforms, sink e `ExecConfig`.
5. 🟡 Resultado: a CLI recebe uma `Pipeline` pronta para `plan` ou `run`.

### 6.3 Fluxos Alternativos

**Fluxo Alternativo A, YAML com erros:**
1. 🟡 No passo 2, o sistema encontra campos inválidos.
2. 🟡 O sistema retorna `EtlError::Config` com uma linha por problema: `orders.yaml:4:3: execution.memory_limit_mb: esperado inteiro de 1 a 65536, recebido "1GB"`.

**Fluxo Alternativo B, pipeline sem transforms:**
1. 🟡 O YAML omite `transforms`.
2. 🟡 O sistema monta a `Pipeline` com a lista de transforms vazia; os dados vão da fonte ao sink sem alteração.

---

## 7. Requisitos Não-Funcionais

| ID | Requisito | Valor alvo | Observação |
|----|-----------|-----------|------------|
| RNF-01 | 🟡 Desempenho | < 10 ms para `from_file` mais `build` | 🟡 YAML de até 100 KB. |
| RNF-02 | 🟡 Segurança | 0 senhas em logs e erros | 🟡 RF-10. |
| RNF-03 | 🟡 Codificação | UTF-8 | 🟡 Arquivo com BOM é aceito, com o BOM ignorado. |
| RNF-04 | 🟡 Dependências | só `serde` e `serde_yaml_ng` | 🟡 Já declaradas no workspace. |

---

## 8. Design e Interface

**Componentes afetados:** 🟡 `etl-config::PipelineSpec` e as novas structs `ExecutionSpec`, `SourceSpec`, `TransformSpec`, `SinkSpec`.

**Comportamento esperado:**

```rust
pub struct PipelineSpec {
    pub name: String,
    pub execution: ExecutionSpec,
    pub source: SourceSpec,              // enum com tag `type`: Postgres { .. }
    pub transforms: Vec<TransformSpec>,  // enum com tag `type`: Filter { predicate } | Select { columns }
    pub sink: SinkSpec,                  // enum com tag `type`: Parquet { .. }
    pub base_dir: PathBuf,               // diretório do arquivo YAML
}
impl PipelineSpec {
    pub fn from_file(path: impl AsRef<Path>) -> Result<Self>;       // existente
    pub fn from_yaml_str(yaml: &str, origin: &Path) -> Result<Self>; // novo
    pub fn build(&self) -> Result<Pipeline>;                         // existente
    pub fn warnings(&self) -> Vec<String>;                           // novo (RF-12)
}
```

🟡 Exemplo válido, equivalente a `examples/pipeline.yaml`:

```yaml
name: orders_daily
execution:
  parallelism: 4
  memory_limit_mb: 3072
source:
  type: postgres
  url: ${ORDERS_DB_URL}
  query: SELECT id, customer_id, amount, created_at FROM orders
  partition_column: id
transforms:
  - type: filter
    predicate: "amount > 100"
  - type: select
    columns:
      - id
      - customer_id
      - amount as total
      - created_at
sink:
  type: parquet
  path: out/orders
```

**Estados da UI:** (resultado do parse)
- 🟡 Estado vazio: arquivo vazio gera o erro `arquivo de pipeline vazio`.
- 🟡 Estado de carregamento: não se aplica (operação síncrona).
- 🟡 Estado de erro: `EtlError::Config` com uma linha por problema, no formato `arquivo:linha:coluna: campo: mensagem`.
- 🟡 Estado de sucesso: `PipelineSpec` válido e, opcionalmente, avisos.

---

## 9. Modelo de Dados

🟡 O arquivo YAML é a única entrada persistida, mantida pelo usuário (formato na seção 6.1). O componente não grava arquivos.

**Migrações necessárias:** 🟡 Não. Mudanças futuras de formato devem manter compatibilidade com o formato desta versão.

---

## 10. Integrações e Dependências

| Dependência | Tipo | Impacto se indisponível |
|-------------|------|------------------------|
| 🟡 `serde` e `serde_yaml_ng` | Obrigatória | 🟡 Já declaradas no workspace. |
| 🟡 `etl-sources` (`PostgresSource::new`) | Obrigatória | 🟡 Fonte já funcional. |
| 🟡 `transforms-filter-select` e `sink-parquet` | Obrigatória | 🟡 Construtores usados em `build`. |
| 🟡 Variáveis de ambiente do processo | Obrigatória quando citadas | 🟡 Ausência gera erro (RF-06). |

---

## 11. Edge Cases e Tratamento de Erros

| Cenário | Trigger | Comportamento esperado |
|---------|---------|----------------------|
| 🟡 EC-01: Arquivo inexistente ou sem permissão | `from_file` com caminho inválido | 🟡 `EtlError::Config("não foi possível ler <caminho>: <causa>")`. |
| 🟡 EC-02: YAML sintaticamente inválido | Indentação errada, aspas não fechadas | 🟡 Erro com arquivo, linha e coluna da falha de parse. |
| 🟡 EC-03: Variável de ambiente ausente | `${ORDERS_DB_URL}` sem definição | 🟡 RF-06; nenhuma conexão é tentada. |
| 🟡 EC-04: Query terminando com `;` | `query: SELECT * FROM orders;` | 🟡 Erro em `source.query`: `remova o ';' final; a query é usada como subconsulta`. |
| 🟡 EC-05: `type` desconhecido | `source.type: mysql` | 🟡 Erro listando os tipos aceitos nesta versão (`postgres`). |
| 🟡 EC-06: Entrada de `select` malformada | `amount as` ou `as total` | 🟡 Erro em `transforms[1].columns[2]` com o texto recebido e o formato esperado. |
| 🟡 EC-07: Senha com caracteres especiais na URL | `@` ou `:` não codificados | 🟡 Falha no parse da URL com a URL mascarada e a dica de usar percent-encoding. |

---

## 12. Segurança e Privacidade

- 🟡 **Autenticação:** credenciais do PostgreSQL vêm de variáveis de ambiente, nunca escritas no YAML versionado.
- 🟡 **Autorização:** o arquivo YAML é lido com as permissões do usuário do processo.
- 🟡 **Dados sensíveis:** senha mascarada em toda saída (RF-10); valores de variáveis de ambiente não aparecem em erros.
- 🟡 **Auditoria:** a CLI registra o caminho do YAML e o nome da pipeline no log de início.

---

## 13. Plano de Rollout

- 🟡 **Estratégia:** o formato de `examples/pipeline.yaml` passa a ser o contrato v1; os testes de aceite usam esse arquivo.
- 🟡 **Como reverter (rollback):** manter o script pandas agendado até a validação do MVP.
- 🟡 **Monitoramento pós-deploy:** taxa de falhas de `etl validate` na CI do repositório de pipelines.

---

## 14. Open Questions

| # | Pergunta | Impacto | Dono | Prazo |
|---|---------|---------|------|-------|
| OQ-01 | 🟡 ⚠️ ABERTO: o arquivo deve ter um campo `version: 1` para permitir evoluções do formato? | Médio | Alex | antes do `solucao-plano` |
| OQ-02 | 🟡 ⚠️ ABERTO: além da URL completa, aceitar `host`, `user` e `password` em campos separados? | Baixo | Alex | depois do MVP |

---

## 15. Decisões Tomadas (Decision Log)

| Decisão | Alternativas consideradas | Racional |
|---------|--------------------------|---------|
| 🟡 Expandir `${VAR}` depois do parse | Expandir o texto antes do parse | 🟡 Um valor com `:` ou `#` não quebra o YAML, e o erro aponta o campo certo. |
| 🟡 `sink.path` relativo ao YAML | Relativo ao diretório corrente | 🟡 O agendador pode rodar a CLI de qualquer diretório. |
| 🟡 Campos desconhecidos são erro | Ignorar com aviso | 🟡 Um erro de digitação em `memory_limit_mb` silenciaria o limite de memória. |
| 🟡 `max_row_group_mb` no YAML em MB | Bytes | 🟡 Coerente com `memory_limit_mb`. |

---

## Apêndice

### Referências
- 🟡 `_cegab_rs/prd.md`, seções 4 e 6.
- 🟡 `examples/pipeline.yaml`, `crates/etl-config/src/lib.rs`, `crates/etl-sources/src/postgres/mod.rs`.

### Histórico de Revisões
| Versão | Data | Autor | Mudanças |
|--------|------|-------|---------|
| 1.0 | 2026-12-19 | solucao-spec-sdd | Criação inicial |

---

## Relatório de avaliação

🟡 **Score total:** 100.0/100 (⭐ Excelente — Pronta para implementação)
🟡 **Iterações:** 2 (93 para 100: assinatura `&[String]` trocada por `Vec<String>`)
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
