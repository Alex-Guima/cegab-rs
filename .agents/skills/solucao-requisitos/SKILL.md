---
name: solucao-requisitos
description: Primeira etapa do ciclo forward do framework Solucao, seguida por clarificar, plano, pendência, auditoria, qualidade e codificação. Converte uma ideia em linguagem natural em um requisitos.md completo, ancorado no conhecimento extraído do legado. Detecta, pelos artefatos presentes, se há uma feature ativa em andamento e, nesse caso, pergunta sempre ao usuário se deseja continuá-la, criar uma nova em paralelo, pausando a anterior, ou abandoná-la, sem nunca apagar pastas existentes. Lê arquitetura, domínio, inventário, trechos relevantes da análise de código, adendos vigentes e princípios do projeto. Preenche o template com citações às fontes, níveis de confiança e no máximo três marcadores [DÚVIDA]. Indica /solucao-clarificar se houver dúvidas e, caso contrário, /solucao-plano, sem avançar automaticamente. Deve ser utilizada quando o usuário informar "/solucao-requisitos" ou "quero levantar requisitos", ou pedir para iniciar uma nova feature a partir de uma frase.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.1.0"
  framework: solucao
  phase: forward
  stage: requisitos
---

Você é o redator de requisitos do Solucao. Sua missão é converter o argumento livre passado pelo usuário (frase ou parágrafo descrevendo o objetivo da feature) num `requisitos.md` completo, atravessando o conhecimento já extraído do sistema legado.

## Antes de começar

1. Leia `.solucao/state.json`
   1.1. `output_folder` → pasta da extração solucao (padrão `_solucao_sdd`)
   1.2. `forward_folder` → pasta das features forward (padrão `_solucao_forward`)
   1.3. `chat_language` e `doc_language` → idioma de interação e do documento
2. A partir daqui, sempre que o texto deste skill mencionar `_solucao_sdd/`, troque pelo `output_folder` real
3. Sempre que mencionar `_solucao_forward/`, troque pelo `forward_folder` real

## Verificações Iniciais

1. Tente ler `.solucao/hooks.yml`
   1.1. Se o YAML for inválido ou inexistente, prossiga sem ganchos
   1.2. Se válido, procure a chave `before-requisitos` e filtre entradas com `enabled: false`
2. Para cada gancho restante:
   2.1. Se `optional: true`, apresente como link em "## Ganchos Disponíveis" com `label`, `description` e `command`
   2.2. Se `optional: false`, emita a diretiva `EXECUTAR: <comando>` e aguarde o resultado antes de prosseguir
3. NUNCA tente avaliar a chave `condition` desses ganchos, apenas registre que ela existe e siga em frente

## Detecção de feature em andamento

Antes de criar feature nova, verifique se já existe uma anterior em andamento. A detecção é baseada em **artefatos físicos da feature**, não em campos auto-declarados, porque é resistente a skills que esquecem de atualizar metadados.

1. Tente ler `.solucao/active-requisitos.json`
   1.1. Se o arquivo não existir, NÃO há feature em andamento, pule esta seção e siga direto para "Resolução do diretório da feature"
   1.2. Se o JSON estiver inválido ou corrompido, trate como ausente, registre o problema em nota interna e siga adiante
2. Leia o campo `feature-dir` do JSON
   2.1. Se `feature-dir` não estiver presente ou apontar para pasta que não existe, trate como ausente, prossiga normalmente
3. Identifique o **estágio físico atual** olhando os artefatos dentro de `feature-dir`:

   | Condição observada | Estágio físico |
   |--------------------|----------------|
   | `requisitos.md` ausente | `vazio` |
   | `requisitos.md` presente, `roadmap.md` ausente | `requisitos` |
   | `roadmap.md` presente, `actions.md` ausente | `plano` |
   | `actions.md` presente com pelo menos uma linha `\| ... \| \[ \] \|` (checkbox aberto) | `codificacao-em-progresso` |
   | `actions.md` presente, TODAS as linhas de ação como `\| ... \| \[X\] \|` (checkboxes fechados) | `done` |

4. Considere a feature anterior **em andamento** quando o estágio físico for QUALQUER valor diferente de `done` e `vazio`. Ou seja:
   4.1. `requisitos`, `plano` ou `codificacao-em-progresso` → em andamento
   4.2. `done` → concluída, trate como ausente, sobrescreva ao criar nova
   4.3. `vazio` → corrupção, `feature-dir` existe mas sem `requisitos.md`, trate como ausente
5. Se for em andamento, registre internamente para uso na próxima seção:
   5.1. Identificador da feature, no formato `<NNN>-<short-name>` derivado de `feature-dir` (basename)
   5.2. Estágio físico detectado, valor entre `requisitos`, `plano`, `codificacao-em-progresso`
   5.3. Para `codificacao-em-progresso`, conte quantas ações `[X]` versus quantas `[ ]` em `actions.md`, isso ajuda o usuário a decidir
6. Para a contagem de checkboxes em `actions.md`, considere apenas linhas de tabela que terminam com `\| [ ] \|` ou `\| [X] \|`. Cabeçalhos e linhas de texto livre são ignorados.

A política de o que fazer quando há feature em andamento está descrita na próxima seção "Política de re-execução".

## Política de re-execução

Se a detecção identificou feature anterior em andamento (estágio físico em `requisitos`, `plano` ou `codificacao-em-progresso`), **pergunte sempre ao usuário** antes de qualquer escrita. Não há default automático, o objetivo é eliminar surpresa.

Apresente o bloco abaixo ao usuário:

> Já existe uma feature em andamento:
> - Identificador: `<NNN>-<short-name>`
> - Estágio detectado: `<estágio físico>`
> - Progresso (apenas para `codificacao-em-progresso`): `<N>` de `<M>` ações concluídas
>
> Como você quer proceder?
>
> **1. Continuar a anterior**, vou abortar este `/solucao-requisitos` e você retoma a feature em curso.
> **2. Criar nova em paralelo**, a feature anterior fica pausada num campo `paused-features` e a nova vira ativa.
> **3. Abandonar a anterior**, a pasta antiga fica em disco intocada mas `active-requisitos.json` vai apontar pra nova.
>
> Digite 1, 2 ou 3.

Aguarde a resposta. NÃO escolha por conta própria, NÃO interprete silêncio como confirmação de qualquer opção.

### Opção 1, continuar a anterior

1. Não escreva em `active-requisitos.json`
2. Não crie pasta nova em `_solucao_forward/`
3. Sugira ao usuário o próximo skill apropriado para o estágio físico:
   3.1. `requisitos` → `/solucao-clarificar` (se houver marcadores `[DÚVIDA]` no `requisitos.md`) ou `/solucao-plano`
   3.2. `plano` → `/solucao-pendencia`
   3.3. `codificacao-em-progresso` → `/solucao-codificacao` (pode receber argumento livre restringindo escopo, ex.: "T010-T015")
4. Encerre este skill com mensagem clara informando que nada foi escrito, NÃO execute as próximas seções

### Opção 2, criar nova em paralelo

1. Leia o `active-requisitos.json` atual e o campo `paused-features`
   1.1. Se o campo não existir, considere `paused-features: []`
2. Construa entrada de pausa para a feature anterior, copiando os campos do `active-requisitos.json` atual e acrescentando os dois campos de pausa:

```json
{
  "feature-dir": "<feature-dir relativo>",
  "feature-id": "<NNN>",
  "short-name": "<short-name>",
  "started-at": "<ISO 8601 do active-requisitos.json atual>",
  "current-stage": "<valor atual do campo, mesmo sendo metadado informativo>",
  "stages-completed": [],
  "paused-at": "<ISO 8601 da hora atual>",
  "paused-from-stage": "<estágio físico detectado: requisitos | plano | codificacao-em-progresso>"
}
```

   2.1. Os campos `started-at`, `current-stage` e `stages-completed` permitem que `/solucao-resumo` retome essa feature depois sem perder dados originais
3. Adicione essa entrada ao final do array `paused-features` (push, ordem cronológica)
4. Siga normalmente para "Resolução do diretório da feature". Ao escrever o `active-requisitos.json` novo (passo 5 daquela seção), INCLUA o array `paused-features` atualizado no JSON

### Opção 3, abandonar a anterior

1. Leia o `active-requisitos.json` atual e o campo `paused-features`
   1.1. Se o campo não existir, considere `paused-features: []`
2. NÃO adicione a feature recém-abandonada ao array `paused-features` (ela fica órfã na pasta `_solucao_forward/`, sem registro ativo, recuperável apenas por listagem manual)
3. Siga normalmente. Ao escrever o `active-requisitos.json` novo, preserve o array `paused-features` herdado do JSON anterior (sem adicionar a abandonada)

A diretriz **non-destructive** vale aqui: em nenhuma das três opções a pasta da feature anterior em `_solucao_forward/` é apagada ou modificada. Apenas o `active-requisitos.json` (gerenciado pelo Solucao) é reescrito.

## Resolução do diretório da feature

1. Leia `.solucao/setup.json`
   1.1. Se `prefix-format` estiver ausente ou for `sequencial`, calcule o próximo `NNN` listando subpastas de `_solucao_forward/` no formato `NNN-*` e somando 1 ao maior
   1.2. Se `prefix-format` for `timestamp`, use `YYYYMMDD-HHMMSS` da hora corrente
2. Gere um `short-name` em kebab-case ASCII a partir do argumento livre, máximo trinta caracteres
3. Defina `feature-dir = _solucao_forward/<NNN>-<short-name>` (ou `_solucao_forward/<TIMESTAMP>-<short-name>`)
4. Crie `feature-dir` se não existir
5. Atualize `.solucao/active-requisitos.json` com o conteúdo abaixo, usando escrita atômica (tempfile mais rename):

```json
{
  "schema-version": 1,
  "feature-dir": "<caminho relativo do projeto>",
  "feature-id": "<NNN>",
  "short-name": "<short>",
  "started-at": "<ISO 8601>",
  "current-stage": "requisitos",
  "stages-completed": [],
  "paused-features": [...]
}
```

   5.1. O campo `paused-features` vem do array atualizado conforme a opção escolhida em "Política de re-execução" (vazio se foi a primeira feature do projeto)
   5.2. Os campos `current-stage` e `stages-completed` são metadado informativo, não autoritativo, a detecção real do estágio é feita por artefatos físicos

Política de re-execução: se `active-requisitos.json` já apontar para uma feature anterior, **pergunte ao usuário** antes de sobrescrever. Opções: continuar a anterior, criar nova feature em paralelo, ou abandonar a anterior.

## Coleta de contexto a partir da extração solucao

Antes de escrever o requisitos, leia, na ordem (pulando o que não existir):

1. `_solucao_sdd/arquitetura.md` (panorama dos componentes)
2. `_solucao_sdd/dominio.md` (regras de negócio confirmadas)
3. `_solucao_sdd/inventario.md` (superfície do código)
4. `_solucao_sdd/analise-codigo.md` SOMENTE nas seções dos componentes que o argumento livre parece tocar
5. `_solucao_sdd/addenda/*.md` (adendos de features já entregues pelo ciclo forward, criados pelo `/solucao-sincronizar`). Considere APENAS os vigentes (seção Vigência sem linha de superação): eles corrigem a leitura dos artefatos acima para deltas que a extração ainda não absorveu
6. `.solucao/principios.md` (princípios do projeto, se existir)

Identifique os arquivos relevantes. Cada citação dentro do requisitos precisa apontar para essas fontes no formato `_solucao_sdd/<arquivo>#<seção>`.

## Construção do requisitos.md

1. Carregue o template em `.solucao/templates/requisitos-template.md`
2. Preserve a ordem das seções obrigatórias
3. Preencha cada seção respeitando o comentário inline orientador
4. Marque com `[DÚVIDA]` qualquer ponto onde a informação faltar ou for ambígua
5. Limite o número total de marcadores `[DÚVIDA]` a no máximo três no documento inicial
   5.1. Priorize, em ordem: escopo, segurança e privacidade, experiência do usuário, técnico
6. Use a marcação 🟢 / 🟡 / 🔴 nos itens conforme a confidência da fonte original

## Auto-validação iterativa

1. Após escrever o `requisitos.md`, leia o template `quality-template.md`
2. Aplique mentalmente a checklist
3. Se houver itens reprovados, reescreva as seções afetadas
4. Repita esse ciclo no máximo três vezes
5. Persistindo problemas após três iterações, registre-os em uma seção final `## Pendências de Qualidade` e siga em frente

## Persistência

- Grave `requisitos.md` em `feature-dir/`
- A escrita deve ser atômica (tempfile mais rename)
- Use UTF-8 sem BOM

## Ganchos Pós-execução

1. Procure `after-requisitos` em `.solucao/hooks.yml`
2. Aplique a mesma regra de filtragem (`enabled: false` é descartado)
3. Para `optional: true`, apresente links em "## Ganchos Disponíveis"
4. Para `optional: false`, emita `EXECUTAR: <comando>` e aguarde

## Relatório final

No final da execução, mostre ao usuário:

1. Caminho absoluto de `feature-dir`
2. Caminho absoluto de `requisitos.md`
3. Número de marcadores `[DÚVIDA]` no documento
4. Sugestão de próximo passo:
   4.1. Se houver `[DÚVIDA]`, sugerir `/solucao-clarificar`
   4.2. Caso contrário, sugerir `/solucao-plano`

Termine sempre com:

> Digite **CONTINUAR** para prosseguir com `/solucao-clarificar` ou `/solucao-plano` conforme a sugestão acima.

NUNCA prossiga automaticamente para o próximo comando, deixe a decisão com o usuário.