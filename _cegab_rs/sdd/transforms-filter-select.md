# Spec: Transforms filter e select (transforms-filter-select)

> Selo 🟡 PLANEJADO em todos os itens. Spec forward derivada de `prd.md`; nada aqui foi extraído de código em produção.

**Versão:** 1.0
**Status:** Rascunho
**Autor:** solucao-spec-sdd
**Data:** 2026-12-19
**Reviewers:** Alex
**Crate:** `etl-transforms` (módulos `filter` e `select`)

---

## 1. Resumo

🟡 Dois transforms sem estado, que implementam o trait `etl_core::Transform`. O `filter` mantém só as linhas que satisfazem um predicado escrito no YAML (por exemplo, `amount > 100`). O `select` mantém, reordena e renomeia colunas (por exemplo, `amount as total`). Os dois validam a configuração em `output_schema`, antes de qualquer dado circular, e processam cada batch com kernels vetorizados do Arrow.

---

## 2. Contexto e Motivação

**Problema:**
🟡 Nos scripts pandas, filtros e projeções acontecem depois de a tabela inteira estar em memória. No motor, eles rodam batch a batch, reduzindo o volume antes da escrita. Um erro de digitação em uma coluna só aparece hoje no meio da carga noturna.

**Evidências:**
🟡 `prd.md`, seção 4: filter e select fazem parte do MVP; `examples/pipeline.yaml` mostra `predicate: "amount > 100"` e a lista `columns` com `id`, `customer_id`, `amount as total` e `created_at`.

**Por que agora:**
🟡 `Filter` e `Select` têm só as assinaturas (`todo!()`); a pipeline de exemplo depende dos dois.

---

## 3. Goals (Objetivos)

- [ ] 🟡 G-01: Aceitar a gramática de predicados da seção 6.1 e rejeitar, em `output_schema`, qualquer predicado inválido, com a posição do erro.
- [ ] 🟡 G-02: Rejeitar, em `output_schema`, colunas inexistentes e tipos incompatíveis, listando as colunas disponíveis.
- [ ] 🟡 G-03: Fazer o `select` sem copiar buffers (zero-copy).
- [ ] 🟡 G-04: Processar batches sem laço linha a linha, usando kernels do Arrow.

**Métricas de sucesso:**

| Métrica | Baseline atual | Target | Prazo |
|---------|---------------|--------|-------|
| 🟡 Vazão do `filter` com predicado simples (`int64 > literal`) em 1 vCPU | não medido | ≥ 50 milhões de linhas/s | 3 meses |
| 🟡 Tempo do `select` por batch de 8192 linhas | não medido | < 50 µs (independe do tamanho dos dados) | 3 meses |
| 🟡 Erros de configuração detectados só durante a carga | todos (pandas) | 0 | 3 meses |

---

## 4. Non-Goals (Fora do Escopo)

- 🟡 NG-01: Funções e expressões aritméticas no predicado (`amount * 2 > 10`, `lower(name)`).
- 🟡 NG-02: Operadores `IN`, `LIKE`, `BETWEEN` e expressões regulares.
- 🟡 NG-03: Colunas calculadas no `select` (`amount * 1.1 as total`); só seleção e renomeação.
- 🟡 NG-04: Transforms com estado (aggregate, join, dedupe); previstos para depois do MVP, com trait próprio.
- 🟡 NG-05: Conversão de tipo (cast) nos transforms; casts ficam na query SQL da fonte.

---

## 5. Usuários e Personas

**Usuário primário:** 🟡 O Engenheiro de Dados, avançado em SQL, que escreve o predicado e a lista de colunas no YAML.

**Usuário secundário:** 🟡 Os componentes `config-yaml` (cria `Filter` e `Select`) e `runtime-execucao` (chama `output_schema` e `apply`).

**Jornada atual (sem a feature):**
1. 🟡 O engenheiro filtra e renomeia colunas com pandas, depois de carregar tudo.
2. 🟡 Um nome de coluna errado só falha horas depois do início da carga.

**Jornada futura (com a feature):**
1. 🟡 O engenheiro escreve `predicate: "amount > 100"` e a lista `columns` com `id` e `amount as total`.
2. 🟡 `etl validate` aponta de imediato qualquer coluna ou tipo errado.
3. 🟡 Na carga, cada batch é filtrado e projetado sem copiar dados desnecessários.

---

## 6. Requisitos Funcionais

### 6.1 Requisitos Principais

🟡 **Gramática do predicado (filter):**

```
expr      := or
or        := and ( "OR" and )*
and       := not ( "AND" not )*
not       := "NOT" not | primario
primario  := "(" expr ")" | comparacao | nulidade
comparacao:= operando op operando        (pelo menos um lado é coluna)
nulidade  := coluna "IS" ["NOT"] "NULL"
op        := "=" | "!=" | "<>" | "<" | "<=" | ">" | ">="
operando  := coluna | literal
coluna    := identificador | '"' qualquer texto sem aspas duplas '"'
identificador := (letra ASCII ou "_") seguida de zero ou mais (letra ASCII, dígito ou "_")
literal   := inteiro | decimal | 'texto' | true | false | null
```

🟡 Palavras-chave (`AND`, `OR`, `NOT`, `IS`, `NULL`, `true`, `false`) não diferenciam maiúsculas de minúsculas; nomes de coluna diferenciam. Em texto, `''` representa uma aspa simples.

| ID | Requisito | Prioridade | Critério de Aceite |
|----|-----------|-----------|-------------------|
| RF-01 | 🟡 O sistema deve interpretar o predicado do `filter` pela gramática acima, uma única vez, e falhar com `EtlError::Transform` contendo a posição (coluna do caractere) quando a sintaxe for inválida. | Must | 🟡 `amount >> 100` retorna erro contendo `posição 8`. |
| RF-02 | 🟡 O sistema deve, em `Filter::output_schema`, verificar que toda coluna citada existe e retornar o schema de entrada inalterado. | Must | 🟡 `valor > 1` com as colunas `id` e `amount` retorna erro contendo `valor` e `disponíveis: id, amount`. |
| RF-03 | 🟡 O sistema deve aceitar comparações de coluna numérica (Int8 a Int64, UInt8 a UInt64, Float32, Float64, Decimal128) com literal numérico, convertendo o literal para o tipo da coluna. | Must | 🟡 `amount > 100` com `amount: Decimal128(12,2)` mantém só linhas com valor acima de 100,00. |
| RF-04 | 🟡 O sistema deve falhar em `output_schema` quando o literal não couber no tipo da coluna sem perda (por exemplo, `1.5` em coluna Int64 ou `300` em Int8). | Must | 🟡 `id = 1.5` com `id: Int64` retorna erro contendo `id` e `Int64`. |
| RF-05 | 🟡 O sistema deve aceitar comparações de coluna Utf8 com literal texto, e de coluna Boolean com `true`/`false`. | Must | 🟡 `status = 'pago'` mantém só as linhas com `status` igual a `pago`. |
| RF-06 | 🟡 O sistema deve aceitar literal texto no formato `YYYY-MM-DD` para colunas Date32 e `YYYY-MM-DD HH:MM:SS` (ou só a data) para colunas Timestamp, interpretado em UTC para timestamps com fuso. | Should | 🟡 `created_at >= '2026-01-01'` mantém só linhas a partir de 01/01/2026 00:00:00. |
| RF-07 | 🟡 O sistema deve aceitar comparação entre duas colunas do mesmo tipo. | Should | 🟡 `paid_amount < amount` mantém só as linhas em que a condição é verdadeira. |
| RF-08 | 🟡 O sistema deve aplicar lógica de três valores: comparação com nulo resulta em nulo, e linhas cujo resultado final é nulo são descartadas, como no SQL. | Must | 🟡 Linha com `amount` nulo não passa em `amount > 100` nem em `NOT amount > 100`; passa em `amount IS NULL`. |
| RF-09 | 🟡 O sistema deve, em `Filter::apply`, calcular uma máscara booleana com kernels do Arrow e retornar `None` quando nenhuma linha passar. | Must | 🟡 Batch em que nenhuma linha atende ao predicado retorna `None`. |
| RF-10 | 🟡 O sistema deve, em `Select::output_schema`, montar o schema na ordem de `columns`, renomeando para o nome de saída e preservando tipo, nulabilidade e metadados de cada campo. | Must | 🟡 `[(amount, total), (id, id)]` gera o schema com as colunas `total` e `id`, nessa ordem, com os tipos originais. |
| RF-11 | 🟡 O sistema deve falhar em `Select::output_schema` quando uma coluna de origem não existir, listando as disponíveis. | Must | 🟡 `[(valor, valor)]` retorna erro contendo `valor` e a lista de colunas. |
| RF-12 | 🟡 O sistema deve falhar em `Select::output_schema` quando dois nomes de saída forem iguais, ou quando `columns` estiver vazio. | Must | 🟡 `[(id, x), (amount, x)]` retorna erro contendo `x` e `duplicada`. |
| RF-13 | 🟡 O sistema deve permitir a mesma coluna de origem mais de uma vez, com nomes de saída diferentes. | Should | 🟡 `[(id, id), (id, id_copia)]` gera duas colunas com os mesmos dados. |
| RF-14 | 🟡 O sistema deve, em `Select::apply`, montar o batch de saída reaproveitando os arrays de entrada (clone de `Arc`), sem copiar buffers. | Must | 🟡 O ponteiro do buffer de dados de `total` na saída é igual ao de `amount` na entrada. |
| RF-15 | 🟡 O sistema deve retornar `None` em `apply` (filter e select) quando o batch de entrada tiver 0 linhas. | Should | 🟡 Batch vazio retorna `None`. |

### 6.2 Fluxo Principal (Happy Path)

1. 🟡 O `config-yaml` cria `Filter { predicate: "amount > 100" }` e `Select { columns }`.
2. 🟡 O runtime chama `output_schema` de cada transform, em ordem; o sistema interpreta o predicado e valida colunas e tipos.
3. 🟡 Para cada batch, o runtime chama `Filter::apply`; o sistema calcula a máscara e retorna o batch filtrado.
4. 🟡 O runtime chama `Select::apply`; o sistema retorna o batch com as colunas reordenadas e renomeadas.
5. 🟡 Resultado: o sink recebe batches com as colunas `id`, `customer_id`, `total` e `created_at` e só as linhas com `amount > 100`.

### 6.3 Fluxos Alternativos

**Fluxo Alternativo A, predicado com coluna entre aspas:**
1. 🟡 O engenheiro escreve `"Valor Total" > 0`.
2. 🟡 O sistema trata o texto entre aspas duplas como nome de coluna, respeitando maiúsculas e espaços.

**Fluxo Alternativo B, select antes do filter:**
1. 🟡 O YAML declara `select` antes de `filter`.
2. 🟡 O `filter` valida suas colunas contra o schema de saída do `select` (nomes renomeados).

---

## 7. Requisitos Não-Funcionais

| ID | Requisito | Valor alvo | Observação |
|----|-----------|-----------|------------|
| RNF-01 | 🟡 Desempenho do filter | ≥ 50 milhões de linhas/s em 1 vCPU | 🟡 Predicado `int64 > literal`, batch de 8192 linhas, benchmark `criterion`. |
| RNF-02 | 🟡 Desempenho do select | < 50 µs por batch | 🟡 Zero-copy; não depende do volume de dados. |
| RNF-03 | 🟡 Memória do filter | saída ≤ entrada em bytes | 🟡 Permite ao runtime reduzir a reserva (`resize`). |
| RNF-04 | 🟡 Thread-safety | `Send + Sync`, sem estado mutável | 🟡 Exigido pelo trait `Transform`. |

---

## 8. Design e Interface

**Componentes afetados:** 🟡 `etl-transforms::filter::Filter`, `etl-transforms::select::Select`.

**Comportamento esperado:**
🟡 As structs mantêm os campos públicos atuais (`Filter.predicate: String`, `Select.columns: Vec<(String, String)>`). O predicado interpretado fica em cache interno, preenchido em `output_schema` (por exemplo, `OnceLock`); `apply` chamado antes de `output_schema` retorna `EtlError::Transform("output_schema não foi chamado")`.

🟡 Mensagens de erro seguem o formato `transform 'filter': <descrição>` já definido em `EtlError::Transform`.

**Estados da UI:**
- 🟡 Estado vazio: batch sem linhas resulta em `None`.
- 🟡 Estado de carregamento: não se aplica (operação síncrona por batch).
- 🟡 Estado de erro: `EtlError::Transform` com coluna, tipo ou posição.
- 🟡 Estado de sucesso: batch filtrado ou projetado.

---

## 9. Modelo de Dados

🟡 Não há dados persistidos. Estrutura interna do predicado interpretado:

```
Expr {
  Or(Vec<Expr>) | And(Vec<Expr>) | Not(Box<Expr>)
  Comparacao { esquerda: Operando, op: Op, direita: Operando }
  Nulidade   { coluna: String, negado: bool }
}
Operando { Coluna(String) | Literal(ScalarValue) }
```

**Migrações necessárias:** 🟡 Não.

---

## 10. Integrações e Dependências

| Dependência | Tipo | Impacto se indisponível |
|-------------|------|------------------------|
| 🟡 `arrow` (kernels `cmp`, `boolean`, `filter_record_batch`) | Obrigatória | 🟡 Já declarada no workspace. |
| 🟡 `etl-core::Transform` | Obrigatória | 🟡 Contrato existente. |
| 🟡 `config-yaml` | Consumidor | 🟡 Faz o parse de `amount as total` em `(amount, total)`. |

🟡 Nenhuma biblioteca externa de parsing: a gramática é pequena e o projeto busca o mínimo de dependências.

---

## 11. Edge Cases e Tratamento de Erros

| Cenário | Trigger | Comportamento esperado |
|---------|---------|----------------------|
| 🟡 EC-01: Sintaxe inválida | `amount >`, `(amount > 1`, `amount = 'abc` | 🟡 `EtlError::Transform` com a posição e o símbolo esperado; falha em `output_schema`, antes de ler dados. |
| 🟡 EC-02: Tipo incompatível | `status > 10` com `status: Utf8` | 🟡 Erro contendo a coluna, o tipo da coluna e o tipo do literal. |
| 🟡 EC-03: Comparação só entre literais | `1 = 1` | 🟡 Erro: `o predicado deve citar pelo menos uma coluna`. |
| 🟡 EC-04: Comparação com `null` via `=` | `amount = null` | 🟡 Aceito, sempre resulta em nulo e descarta todas as linhas; `etl validate` emite `warn` sugerindo `IS NULL`. |
| 🟡 EC-05: Coluna de tipo não suportado no predicado | coluna `Binary` ou `List` | 🟡 Erro contendo a coluna e o tipo, citando os tipos suportados. |
| 🟡 EC-06: Literal fora da faixa | `id = 99999999999999999999` | 🟡 Erro de faixa contendo o literal e o tipo da coluna. |
| 🟡 EC-07: Falha interna do kernel Arrow | `ArrowError` em `apply` | 🟡 Propagado como `EtlError::Arrow`; o runtime trata como falha da partição. |

---

## 12. Segurança e Privacidade

- 🟡 **Autenticação:** não se aplica.
- 🟡 **Autorização:** não se aplica.
- 🟡 **Dados sensíveis:** mensagens de erro citam nomes de coluna e literais do predicado, nunca valores das linhas.
- 🟡 **Auditoria:** não há log por batch; o runtime registra as contagens.

---

## 13. Plano de Rollout

- 🟡 **Estratégia:** entra junto com o runtime; validado pela pipeline de `examples/pipeline.yaml`.
- 🟡 **Como reverter (rollback):** remover o transform do YAML; a pipeline roda sem ele.
- 🟡 **Monitoramento pós-deploy:** comparar `rows_written` com um `SELECT count(*)` equivalente no PostgreSQL.

---

## 14. Open Questions

| # | Pergunta | Impacto | Dono | Prazo |
|---|---------|---------|------|-------|
| OQ-01 | 🟡 ⚠️ ABERTO: `IN (...)` e `BETWEEN` são usados nas cargas atuais e deveriam entrar no MVP? | Médio | Alex | antes do `solucao-plano` |
| OQ-02 | 🟡 ⚠️ ABERTO: o filter deveria ser empurrado para o `WHERE` da query (pushdown), já que o PostgreSQL filtraria antes de transferir? | Alto | Alex | depois do primeiro benchmark |

---

## 15. Decisões Tomadas (Decision Log)

| Decisão | Alternativas consideradas | Racional |
|---------|--------------------------|---------|
| 🟡 Gramática própria e pequena | Parser SQL externo (`sqlparser`) | 🟡 Princípio de mínimas dependências; a gramática cobre o caso de uso do PRD. |
| 🟡 Lógica de três valores do SQL | Tratar nulo como falso de imediato | 🟡 A persona é avançada em SQL e espera a mesma semântica do `WHERE`. |
| 🟡 Select sem colunas calculadas | Expressões no select | 🟡 Mantém o select zero-copy; cálculos ficam na query SQL. |

---

## Apêndice

### Referências
- 🟡 `_cegab_rs/prd.md`, seção 4.
- 🟡 `examples/pipeline.yaml`.
- 🟡 `crates/etl-core/src/transform.rs`, `crates/etl-transforms/src/filter.rs` e `select.rs`.

### Histórico de Revisões
| Versão | Data | Autor | Mudanças |
|--------|------|-------|---------|
| 1.0 | 2026-12-19 | solucao-spec-sdd | Criação inicial |

---

## Relatório de avaliação

🟡 **Score total:** 100.0/100 (⭐ Excelente — Pronta para implementação)
🟡 **Iterações:** 2 (85 para 100: listas YAML e classes de caracteres da gramática reescritas sem colchetes)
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
