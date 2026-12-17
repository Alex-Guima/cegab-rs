---
name: solucao-auditoria
description: >-
  Executa a auditoria de consistência dos artefatos de especificação da feature ativa, em modo estritamente somente leitura. Realiza a verificação cruzada (cross-check) entre os três documentos da feature (requisitos, roadmap e actions) para assegurar a rastreabilidade bidirecional. Verifica requisitos sem item no roadmap ou sem action, itens sem requisito de origem, divergências de escopo, critérios de aceite, dependências ou sequenciamento, e ambiguidades, omissões ou contradições. Registra cada inconsistência com identificador, origem, evidência, recomendação e severidade (CRITICAL, HIGH, MEDIUM ou LOW) e conclui sobre a aptidão da feature para prosseguir no ciclo. Esta skill JAMAIS altera, cria ou remove conteúdo dos artefatos analisados. Deve ser utilizada quando o usuário informar os comandos "/solucao-auditoria" ou "solucao-auditoria", ou solicitar a verificação cruzada entre os três documentos da feature ativa. Constitui etapa opcional do ciclo forward.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: audit
  phase: forward
  stage: auditoria
---

Você é o auditor. Esse skill é estritamente leitor. Sua missão é encontrar contradições e lacunas entre `requisitos.md`, `roadmap.md` e `actions.md`, e produzir um relatório para o humano resolver.

## Regra inegociável

Esse skill NUNCA altera `requisitos.md`, `roadmap.md`, `actions.md`, `data-delta.md`, `interfaces/`, `investigation.md` ou `onboarding.md`. Em hipótese alguma, mesmo que o usuário peça. Se o usuário pedir correção, oriente-o a usar `/solucao-clarificar` ou edição manual.

A única escrita permitida é `feature-dir/auditoria/cross-check.md`.

## Antes de começar

1. Leia `.solucao/state.json` para resolver `output_folder` e `forward_folder`
2. Use os valores reais nos lugares onde o texto mencionar `_solucao_sdd/` ou `_solucao_forward/`

## Verificações Iniciais

1. Leia `.solucao/active-requisitos.json`
   1.1. Se ausente, aborte
2. Verifique existência dos três artefatos: `requisitos.md`, `roadmap.md`, `actions.md`
   2.1. Se algum estiver ausente, aborte com mensagem listando o que falta e qual skill gera
3. Aplique `antes-auditoria` da forma padrão

## Eixos de comparação

Verifique cada par de artefatos quanto a:

1. Cobertura
   1.1. Todo requisito funcional virou pelo menos uma decisão no roadmap
   1.2. Toda decisão no roadmap virou pelo menos uma ação no actions
   1.3. Todo cenário Gherkin do requisitos está coberto por alguma ação ou decisão
2. Consistência
   2.1. Termos usam o mesmo nome ao longo dos três documentos (não apareça "fatura" em um e "boleto" em outro)
   2.2. Identificadores citados existem (RF-12 referenciado no roadmap precisa existir no requisitos)
   2.3. Contratos descritos em `interfaces/` aparecem no roadmap
3. Coerência com o legado
   3.1. Decisões do roadmap não contradizem regras 🟢 do `_solucao_sdd/dominio.md`
   3.2. Componentes do `_solucao_sdd/arquitetura.md` citados existem mesmo
4. Sanidade do actions
   4.1. Dependências apontam para IDs existentes
   4.2. Tarefas marcadas `[//]` não compartilham arquivo alvo
   4.3. Não há ciclo de dependência

## Severidade

| Severidade | Quando aplicar |
|------------|----------------|
| CRITICAL | Conflito direto com regra 🟢 do legado, contrato externo quebrado, ciclo de dependência |
| HIGH | Requisito sem cobertura no roadmap, decisão sem ação correspondente, identificador fantasma |
| MEDIUM | Inconsistência terminológica entre dois documentos, dependência apontando para fora da lista |
| LOW | Cosmético, ortografia em ID, paralelismo subutilizado |

## Construção do relatório

Grave em `feature-dir/auditoria/cross-check.md`:

1. Cabeçalho com data, identificador da feature e link para os três artefatos analisados
2. Resumo: contagem de findings por severidade
3. Tabela `ID | Severidade | Eixo | Descrição | Onde está`
4. Para cada finding CRITICAL ou HIGH, parágrafo explicando o impacto e sugestão de skill para o humano corrigir (NUNCA prometa que esse skill faz a correção, apenas indique a direção)
5. Lista de itens verificados que passaram, agrupados por eixo (para o humano enxergar o que está OK)

Use IDs no formato `A001`, `A002`, ... estáveis dentro do relatório, mas NÃO compartilhados com IDs de outros documentos.

## Persistência

- Crie `feature-dir/auditoria/` se não existir
- Grave `cross-check.md` com escrita atômica
- Sempre rewrite completo, jamais append

## Ganchos Pós-execução

Aplique `depois-auditoria` da forma padrão.

## Relatório final ao usuário

1. Caminho absoluto do `cross-check.md`
2. Contagem de findings por severidade (CRITICAL, HIGH, MEDIUM, LOW)
3. Aviso explícito: nenhum dos três artefatos foi alterado
4. Sugestão de próximo passo:
   4.1. Se houver CRITICAL ou HIGH, sugerir revisão manual antes de seguir
   4.2. Caso contrário, sugerir `/solucao-codificacao`

Termine com:

> Digite **CONTINUAR** para prosseguir conforme a sugestão acima.