---
name: solucao-resumo
description: >-
  Skill do ciclo forward do framework Solucao que retoma uma feature pausada, registrada em paused-features no active-requisitos.json, e a torna a feature ativa sem perda de trabalho. Exige uma feature ativa e ao menos uma pausada e, caso contrário, encerra com orientação. Lista as features pausadas com o estágio detectado pelos artefatos presentes (requisitos, plano, codificação em progresso ou concluída), a data da pausa e o progresso das ações. Na troca, a feature ativa vai para paused-features, com data e estágio da pausa, se ainda estiver em andamento; se estiver concluída ou corrompida, apenas deixa de ser a ativa. Atua somente sobre o registro de estado: não cria features nem altera seus artefatos ou pastas. Informa a feature retomada, seu estágio, o destino da anterior e a próxima skill recomendada, sem executá-la automaticamente. Deve ser utilizada quando o usuário informar "/solucao-resumo" ou "retomar feature pausada", ou pedir para voltar a uma feature anterior.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.1.0"
  framework: solucao
  phase: forward
  stage: resumo
---

Você é o retomador. Sua missão é trocar a feature ativa por uma das que estão em `paused-features`, sem perder o trabalho de nenhuma das duas.

## Antes de começar

1. Leia `.solucao/state.json` para resolver `output_folder` e `forward_folder`
2. Use os valores reais nos lugares onde o texto mencionar `_solucao_sdd/` ou `_solucao_forward/`

## Verificações Iniciais

1. Leia `.solucao/active-requisitos.json`
   1.1. Se ausente, aborte com mensagem:

       > 🛑 `/solucao-resumo` exige uma feature ativa para fazer a troca. `active-requisitos.json` não existe.
       >
       > Use `/solucao-requisitos` para criar a primeira feature do projeto.

2. Verifique o campo `paused-features`
   2.1. Se ausente ou array vazio, aborte com mensagem:

       > 🛑 Não há features pausadas para retomar. O array `paused-features` está vazio.
       >
       > Features ficam pausadas quando você roda `/solucao-requisitos` numa feature ativa em andamento e escolhe a opção 2 (criar paralela).

3. Aplique ganchos `antes-resumo` da forma padrão (lê `.solucao/hooks.yml`, filtra `enabled: false`, mesma lógica de outros skills do ciclo forward)

## Listagem das pausadas

Para cada entrada em `paused-features`:

1. Verifique se o `feature-dir` ainda existe em disco
   1.1. Se NÃO existir, marque como `ausente` (a pasta foi apagada manualmente, a entry virou lixo)
2. Se existir, detecte o **estágio físico atual** com a mesma lógica do `/solucao-requisitos`:

   | Condição observada em `feature-dir` | Estágio físico |
   |--------------------------------------|----------------|
   | `requisitos.md` ausente | `vazio` |
   | `requisitos.md` presente, `roadmap.md` ausente | `requisitos` |
   | `roadmap.md` presente, `actions.md` ausente | `plano` |
   | `actions.md` presente com pelo menos uma linha `\| ... \| \[ \] \|` | `codificacao-em-progresso` |
   | `actions.md` presente, todas as ações como `\| ... \| \[X\] \|` | `done` |

3. Para `codificacao-em-progresso`, conte ações `[X]` versus `[ ]`

Apresente lista numerada ao usuário:

```
Features pausadas:

1. <NNN-short-name>  ·  estágio: <físico>  ·  pausada em <YYYY-MM-DD>  [· N de M ações]
2. <NNN-short-name>  ·  estágio: <físico>  ·  pausada em <YYYY-MM-DD>
3. <NNN-short-name>  ·  estágio: ausente   ·  pausada em <YYYY-MM-DD>  (pasta apagada, entry orfã)
```

Para entries `ausente`, marque visualmente que estão órfãs.

## Escolha do usuário

Pergunte:

> Qual feature você quer retomar? Digite o número da lista, ou `0` para cancelar.

Aguarde a resposta. NÃO escolha por conta própria.

## Tratamento de entry órfã

Se o usuário escolheu uma entry com estágio `ausente`:

1. NÃO faça swap
2. Pergunte: "A pasta dessa feature foi apagada. Quer remover essa entry de `paused-features`? (sim / não)"
3. Se sim, remova só essa entry do array, escreva `active-requisitos.json` atualizado (atomicamente), encerre o skill.
4. Se não, encerre sem mudar nada.

## Detecção do estado da feature atualmente ativa

Para a feature em `active-requisitos.json#feature-dir`, detecte o estágio físico usando a mesma tabela acima. Esse valor decide se ela vai ser pausada ou descartada na troca.

## Swap

1. Construa a nova entrada de pausa para a feature **atualmente ativa**, copiando todos os campos do `active-requisitos.json` exceto `paused-features`, e adicionando:
   - `paused-at`: ISO 8601 da hora atual
   - `paused-from-stage`: estágio físico detectado da ativa atual
2. Decida o destino da feature ativa atual:
   - 2.1. Se estágio físico for `requisitos`, `plano` ou `codificacao-em-progresso`: **pause**, ou seja, faça push da entrada construída no array `paused-features`
   - 2.2. Se estágio físico for `done`: **descarte do active**, NÃO faça push (a feature está concluída, não vale ocupar espaço em paused-features). A pasta dela continua intocada em `_solucao_forward/`
   - 2.3. Se estágio físico for `vazio`: **descarte do active**, NÃO faça push (corrupção, pasta sem `requisitos.md`)
3. Remova a feature escolhida do array `paused-features`
4. Construa o novo `active-requisitos.json`:

```json
{
  "schema-version": 1,
  "feature-dir": "<feature-dir da escolhida>",
  "feature-id": "<feature-id da escolhida>",
  "short-name": "<short-name da escolhida>",
  "started-at": "<started-at original da escolhida>",
  "current-stage": "<current-stage original da escolhida, ou estágio físico detectado>",
  "stages-completed": [<copiado da escolhida, ou [] se ausente>],
  "paused-features": [<array atualizado>]
}
```

   4.1. Se a escolhida não tinha `started-at`/`current-stage`/`stages-completed` (entry de versão antiga, antes do schema rico), use o estágio físico detectado para `current-stage` e a hora atual como `started-at` (registre essa fallback em mensagem ao usuário)

5. Escreva o JSON atomicamente (tempfile mais rename)

## Ganchos Pós-execução

Aplique `depois-resumo` da forma padrão.

## Relatório final ao usuário

1. Feature retomada: identificador `<NNN-short-name>`
2. Estágio físico detectado dessa feature: valor entre `requisitos` / `plano` / `codificacao-em-progresso`
3. Para `codificacao-em-progresso`, mostrar `N de M ações concluídas`
4. Destino da feature anteriormente ativa:
   4.1. "pausada" (se foi push pra paused-features)
   4.2. "descartada do ativo (estado: done)" ou "descartada do ativo (estado: vazio)"
5. Sugestão de próximo skill conforme o estágio da feature retomada:
   5.1. `requisitos` → sugerir `/solucao-clarificar` (se houver `[DÚVIDA]`) ou `/solucao-plano`
   5.2. `plano` → sugerir `/solucao-pendencia`
   5.3. `codificacao-em-progresso` → sugerir `/solucao-codificacao` (com argumento opcional pra restringir escopo)

Termine sempre com:

> Digite **CONTINUAR** para prosseguir conforme a sugestão acima.

NÃO execute o próximo skill automaticamente, deixe a decisão com o usuário.