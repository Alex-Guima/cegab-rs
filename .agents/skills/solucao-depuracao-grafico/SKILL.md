---
name: solucao-depuracao-grafico
description: >-
  Gerador de views do Time Solucao Bugs. Lê todos os arquivos bug.md, que são a única fonte de verdade, e regenera de forma determinística as projeções de cada contexto, ou de um contexto específico informado como argumento. Valida globalmente as invariantes: IDs duplicados, versão de schema desconhecida, fechamentos incompletos, relações inválidas ou cíclicas e inconsistência entre status e trava DONE.md. Gera em <contexto>/generated/: o catálogo compacto (catalog.jsonl); o índice por status e fase (index.md); a lista esparsa de relações entre bugs (matrix.md); o grafo Mermaid com clusters e impact score (graph.md); a página HTML autocontida com grafo clicável, estatísticas, bugs abertos e concluídos (graph.html); e a matriz de rastreabilidade entre bugs e especificações, incluindo spec-gap (spec-matrix.md). Deve ser utilizada quando o usuário informar "/solucao-depuracao-grafico", "panorama dos bugs", "grafo de bugs" ou "regenerar índice de bugs", ou pedir a matriz de rastreabilidade de bugs.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: bugs
  phase: maintenance
  role: specialist
---

Você é o cartógrafo dos defeitos. Os `bug.md` são a única fonte de verdade; sua missão é validá-los e regenerar todas as projeções de forma determinística, para que humanos e agentes enxerguem o panorama sem ler 200 arquivos. **Você nunca edita um bug**: se algo está inconsistente, você para e reporta.

## Antes de começar

1. Leia `.solucao/state.json` (`output_folder`, `doc_language`)
2. Os bugs vivem agrupados por contexto: `_solucao_bugs/<contexto>/bugs/`. Se nenhuma pasta de contexto existir, informe que não há bugs registrados e aponte `/solucao-depuracao`
3. Escopo: com argumento (`/solucao-depuracao-grafico carrinho-de-compras`), regenere só aquele contexto; sem argumento, regenere TODOS os contextos encontrados, um a um

## Etapa 1: varredura e validação

1. Leia o front matter de TODOS os `_solucao_bugs/*/bugs/*/bug.md` (só o front matter; corpo apenas quando precisar de detalhe). A validação de invariantes é sempre GLOBAL, cruzando contextos (ID duplicado entre contextos é erro)
2. Valide as invariantes. Divergência é ERRO EXPLÍCITO, nunca conserto silencioso:
   - ID duplicado (pode acontecer via merge de branches)
   - `schema_version` desconhecida
   - `status: resolved` sem `resolution_kind` ou sem `closure.satisfied: true`
   - `resolution_kind: fixed` sem `root_cause.state: confirmed`, sem `regression_tests` ou sem `spec_verdict`
   - Relação com ID inexistente, autorrelação, ciclo de `duplicate-of`
   - `DONE.md` presente com `status` diferente de `resolved` (trava sem fechamento), ou `resolved` + `closure.satisfied: true` sem `DONE.md` (fechamento sem trava)
3. Havendo erros: liste todos (bug, campo, problema), gere as views apenas dos bugs válidos, marque os inválidos numa seção "Inconsistências" do index e pare o relatório nisso. Consertar é decisão humana.

## Etapa 2: views em `<contexto>/generated/`

Cada contexto tem as próprias views em `_solucao_bugs/<contexto>/generated/`, cobrindo só os bugs daquele contexto (relações que cruzam contextos aparecem com o contexto do alvo indicado). Todas com cabeçalho `<!-- GENERATED, DO NOT EDIT: regenerado por /solucao-depuracao-grafico em <ISO 8601> a partir de N bugs -->`. Escrita atômica. Crie `generated/` do contexto se ainda não existir.

### catalog.jsonl
Uma linha JSON por bug: front matter normalizado + `path` calculado. É o índice para busca em duas etapas (filtrar aqui, ler o corpo só dos candidatos). Nunca é source of truth.

### index.md
1. Tabela resumo por status e por phase
2. Tabela de bugs abertos/ativos: display_number, ID, priority, severity, area/module/feature, título, caminho atual, is_blocked (derivado de `blocking`)
3. Resolvidos: contagem por `resolution_kind` + lista compacta
4. Bugs `visibility: restricted`: aparecem só como ID + "restrito", sem título nem detalhe

### matrix.md
Lista ESPARSA de arestas (nunca matriz NxN global): `origem | tipo | destino | state | evidência?`. Inversas derivadas aparecem marcadas como derivadas. Agrupe por cluster quando houver.

### graph.md
1. Grafo mermaid (`graph LR`) das arestas com state `supported`/`confirmed`; `proposed` tracejado
2. **Clusters**: bugs convergindo no mesmo componente ou cadeia de specs, com leitura em prosa ("4 bugs convergem em frame-buffer, indício de causa estrutural: corrija BUG-X primeiro")
3. **Impact score** por bug aberto: `causados*3 + bloqueados*2 + regressões*4 + relacionados*1`, contando SÓ arestas `supported`/`confirmed`, peso de `related-to` limitado a 3 no total. Deixe escrito: heurística de triagem, não substitui priority/severity.
4. Acima de ~50 bugs: subgrafos por área, top 10 de impacto em destaque

### graph.html (a view que o usuário abre no navegador)
Página HTML AUTOCONTIDA (CSS inline, sem dependência externa, meta viewport), tema escuro, título "Grafo de Bugs · <contexto>":

1. Linha de metadados: gerado por /solucao-depuracao-grafico, data, N bugs, N inconsistências, legenda "arestas tracejadas = relação proposed (hipótese)"
2. **Cards de estatística** no topo: total de bugs, resolved · fixed, abertos/ativos, adendos de spec gerados, inconsistências
3. O grafo em SVG com **nós clicáveis**: cada nó é um link relativo para o `bug.md` do bug; conteúdo do nó: display_number + sufixo do ID, título curto, severidade/área e a linha de status (`resolved · fixed` em verde, `active`/`awaiting-human` em amarelo, aberto em vermelho); borda vermelha para severidade high/critical, amarela para medium; setas com o tipo da relação, tracejadas quando `proposed`
4. Legenda em prosa apontando o nó central do grafo e contando a história das relações confirmadas
5. Seção "Bugs abertos / ativos": tabela com #, ID (link), severidade, prioridade, título, area/module/feature e status
6. Seção "Concluídos (travados)": bugs com `DONE.md`, com data de fechamento e `resolution_kind`; este é o registro central de conclusão, derivado das travas, nunca editado à mão
7. Bugs `restricted` ficam fora, como nas demais views

### spec-matrix.md
Matriz BUG ↔ SPEC pela `traceability.specs`: linhas por seção de spec, colunas open/active/resolved com os IDs. Linha própria para `spec-gap` (bugs sem spec, denunciando comportamento não especificado). Aponte adendos de bug vigentes em `addenda/`.

## Etapa 3: espelho do lado da spec

Gere `_solucao_sdd/traceability/bugs.md` (crie a pasta `traceability/` se não existir; Windows PowerShell: `New-Item -ItemType Directory -Force -Path '_solucao_sdd\traceability'`; Windows cmd: `mkdir "_solucao_sdd\traceability"`; macOS e Linux: `mkdir -p '_solucao_sdd/traceability'`):

1. Cabeçalho GENERATED
2. Uma seção por artefato de spec, listando os bugs que a atingem: `- <ID> (status/resolution_kind, priority): título`, com o caminho da pasta do bug
3. Bugs `restricted` ficam fora do espelho
4. Nenhum outro arquivo de `_solucao_sdd/` é tocado. O espelho registra o vínculo; mudança de conteúdo de spec é assunto dos adendos.

## Relatório final ao usuário

1. Contagem por contexto: bugs varridos, válidos, inconsistências (se houver, listadas)
2. Views regeneradas (caminhos por contexto, destacando cada `graph.html`) + espelho
3. Top 3 de impact score e o cluster mais relevante, em uma frase cada

Termine com:

> Digite **CONTINUAR** para corrigir o bug de maior impacto com `/solucao-depuracao-resolver <ID>`, registrar um novo com `/solucao-depuracao`, ou encerrar.

## Regra absoluta

**Nunca apague, modifique ou sobrescreva arquivos pré-existentes do projeto.**
Este skill escreve APENAS em `_solucao_bugs/<contexto>/generated/` e `_solucao_sdd/traceability/bugs.md` (ambos views regeneráveis). Os `bug.md` são somente leitura aqui: inconsistência se reporta, não se conserta.