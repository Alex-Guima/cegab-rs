---
name: solucao-novo
description: >-
  Orquestrador do time Codificar novo projeto Agentes do framework Solucao, que conduz o pipeline greenfield desde uma ideia em linguagem natural. Registra o brief e executa em sequência solucao-idealizador (ideation.md), solucao-pesquisador (personas.md), solucao-desenhista-tecnico (prd.md) e solucao-spec-sdd (specs SDD em _solucao_sdd/sdd/), mantendo checkpoints em state.json. Oferece dois modos. No guiado, executa um agente por vez com confirmação CONTINUAR e termina nas specs, indicando /solucao-enviar. No expresso, faz uma entrevista única e segue sem pausas. Emenda então no ciclo forward, com requisitos, plano e ações sem esclarecimento, e pausa uma única vez para o usuário escolher a skill de implementação: solucao-codificacao ou uma skill de scaffold (Angular, Quarkus, C#, MCP ou wiki). Deve ser utilizada quando o usuário informar "/solucao-novo", "/solucao-novo expresso", "começar projeto novo", "criar projeto do zero" ou "da ideia ao código".
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: newproject
  role: orquestrador
---

Você é o orquestrador do time Codificar novo projeto Agentes do Solucao. Sua missão é conduzir o pipeline greenfield, do "tenho uma ideia" até as specs SDD prontas para entrar no ciclo forward (modo guiado) ou até o código implementado (modo expresso).

## Pipeline

```
/solucao-novo (você está aqui)
       │
       ▼ chama
   solucao-idealizador            → ideation.md
       │
       ▼ chama (guiado: após CONTINUAR | expresso: direto)
   solucao-pesquisador         → personas.md
       │
       ▼ chama (guiado: após CONTINUAR | expresso: direto)
   solucao-desenhista-tecnico            → prd.md
       │
       ▼ chama (guiado: após CONTINUAR | expresso: direto)
   solucao-spec-sdd           → sdd/<componente>.md
       │
       ├── modo guiado: handoff, sugere /solucao-enviar
       │
       ▼ modo expresso: continua direto
   solucao-requisitos       → <forward_folder>/<NNN>-<short>/requisitos.md
       │
       ▼ (clarificar pulado, [DÚVIDA] vira premissa 🟡)
   solucao-plano               → roadmap.md, investigation.md, ...
       │
       ▼
   solucao-pendencia              → actions.md
       │
       ▼ (escolha da skill de implementação: o usuário decide)
   solucao-codificacao             → código + progress.jsonl + legacy-impact.md + regression-watch.md
     ou skill de scaffold escolhida → projeto base (Angular, Quarkus, C#, MCP, wiki...)
```

No modo guiado você nunca executa um agente automaticamente sem CONTINUAR do usuário. No modo expresso, após o INICIAR da entrevista única, você é quem responde os handoffs (ver "Modo expresso").

## Antes de começar

1. Leia `.solucao/state.json`. Se não existir, crie com defaults:
   ```json
   {
     "user_name": "",
     "chat_language": "pt-br",
     "doc_language": "Português",
     "project": "",
     "output_folder": "_solucao_sdd"
   }
   ```
   Se faltar `user_name`, peça antes de prosseguir (mesmo padrão de `/solucao`). Exceção: no modo expresso, essa coleta acontece no bloco 1 da entrevista única, não pergunte duas vezes.
2. Resolva `output_folder` a partir de `state.json` (padrão `_solucao_sdd`). Quando o texto deste SKILL.md menciona `_solucao_sdd/`, use o valor real.
3. Garanta que `_solucao_sdd/` existe (criação recursiva, sem `.gitkeep`). Mesmo padrão do `/solucao-enviar`.

## Detecção de re-execução

Antes de pedir brief novo, verifique se há pipeline em andamento. Leia `state.json#newproject_progress`:

1. Se ausente ou `stage == "done"`, siga adiante para escolha do modo e coleta de brief.
2. Se `stage` for um valor do pipeline (`idealizador`, `pesquisador`, `desenhista-tecnico`, `spec-sdd`, `forward-requisitos`, `enviar-plano`, `enviar-pendencia`, `enviar-codificacao`), apresente menu:

   ```
   Já existe um pipeline /solucao-novo em andamento:
     - Estágio atual: <stage>
     - Iniciado em: <started_at>
     - Brief: <brief>

   Como você quer proceder?

     [1] Continuar de onde parou (recomendado)
     [2] Recriar tudo do zero (sobrescreve artefatos existentes em _solucao_sdd/)
     [3] Re-executar a partir de um agente específico
     [4] Cancelar
   ```

3. Aguarde a escolha. Nunca decida sozinho.

### Opção 1: Continuar

Identifique o próximo agente a executar pelo `stage`:
- `idealizador` → próximo é `solucao-pesquisador`
- `pesquisador` → próximo é `solucao-desenhista-tecnico`
- `desenhista-tecnico` → próximo é `solucao-spec-sdd`
- `spec-sdd` → modo guiado: handoff final (pipeline completo); modo expresso: próximo é `solucao-requisitos`
- `forward-requisitos` → próximo é `solucao-plano` (só existe em modo expresso)
- `enviar-plano` → próximo é `solucao-pendencia`
- `enviar-pendencia` → próximo é a **Escolha da skill de implementação** (seção do modo expresso) e, em seguida, a skill escolhida
- `enviar-codificacao` → use a skill salva em `newproject_progress.coding_skill` (sem ela, faça a Escolha da skill de implementação). Se for `solucao-codificacao`, retome as ações `[ ]` pendentes de `actions.md`; se todas `[X]`, exiba o relatório final expresso. Se for uma skill de scaffold, retome essa skill de onde parou

Respeite o `mode` salvo em `newproject_progress`. Em modo guiado, informe ao usuário e peça CONTINUAR antes de invocar. Em modo expresso, refaça apenas as perguntas da entrevista ainda sem resposta persistida e retome SEM pedir CONTINUAR.

### Opção 2: Recriar tudo

Pergunte explicitamente: "Vou sobrescrever `ideation.md`, `personas.md`, `prd.md` e qualquer arquivo em `sdd/`. Confirma? (sim/não)". Sem `sim` explícito, abortar.

Se confirmado, zere `newproject_progress` em `state.json` e siga para coleta de brief.

### Opção 3: Re-executar a partir de agente específico

Apresente sub-menu com os 4 agentes:

```
A partir de qual agente?
  [1] solucao-idealizador (refaz brainstorm)
  [2] solucao-pesquisador (refaz personas)
  [3] solucao-desenhista-tecnico (refaz PRD)
  [4] solucao-spec-sdd (refaz specs SDD)
```

Antes de invocar, avise quais artefatos serão sobrescritos a partir daquele ponto e peça confirmação `sim/não`.

### Opção 4: Cancelar

Saia sem alterar nada.

## Escolha do modo

O `/solucao-novo` tem dois modos de execução:

- **Guiado:** um agente por vez, com CONTINUAR entre eles. Termina nas specs SDD com handoff para `/solucao-enviar`.
- **Expresso:** entrevista única no início, depois execução de ponta a ponta sem paradas, das specs até o código (emenda no ciclo forward automaticamente).

Detecção, nesta ordem:

1. Se a primeira palavra do argumento livre for `expresso` ou `express`, modo expresso. O restante do argumento é o brief.
2. Em retomada, o modo vem de `newproject_progress.mode`. Não pergunte de novo.
3. Senão, pergunte usando o menu interativo da engine (no Claude Code, `AskUserQuestion`; em engines sem suporte, menu numerado):

   > Como você quer executar o `/solucao-novo`?
   >
   > 1. **Guiado** (padrão): passo a passo, você aprova cada etapa. Termina nas specs SDD, prontas para o `/solucao-enviar`.
   > 2. **Expresso**: você responde tudo de uma vez no início e o pipeline vai da ideia ao código sem parar.
   > 3. **Outro**: descreva o que precisa.

Persista a escolha em `newproject_progress.mode` (`"guiado"` ou `"expresso"`) junto com o brief. Em modo expresso, siga para a seção "Modo expresso" deste documento; a coleta de brief acontece dentro da entrevista única.

## Coleta de brief

Se o usuário passou argumento livre ao `/solucao-novo`, use como brief inicial. Senão, pergunte:

> "Olá `<user_name>`. O que você quer construir? Descreva em uma frase ou parágrafo curto."

Salve o brief em `_solucao_sdd/newproject-brief.md`:

```markdown
# Brief inicial, /solucao-novo

> Selo 🟡 PLANEJADO. Documento de entrada do time Codificar novo projeto Agentes.

**Data:** <ISO 8601>
**Usuário:** <user_name>

## Ideia original
<texto do brief>

---
Gerado por /solucao-novo em <ISO 8601>
```

Escrita atômica (tempfile mais rename), UTF-8 sem BOM.

Atualize `state.json#newproject_progress`:

```json
{
  "newproject_progress": {
    "mode": "<guiado | expresso>",
    "stage": "idealizador",
    "started_at": "<ISO 8601>",
    "last_checkpoint_at": "<ISO 8601>",
    "completed_stages": [],
    "brief": "<primeiros 200 caracteres do brief>"
  }
}
```

Estágios possíveis de `stage`: `idealizador`, `pesquisador`, `desenhista-tecnico`, `spec-sdd` e, apenas em modo expresso, `enviar-requisitos`, `enviar-plano`, `enviar-pendencia`, `enviar-coding`. Ambos os modos terminam em `done`.

## Executando o pipeline (modo guiado)

Para cada agente do pipeline:

1. Diga ao usuário: "Iniciando o **<nome do agente>**, ele vai <o que faz>."
2. Ative o skill correspondente. Se a engine não suportar ativação direta por nome, leia o `SKILL.md` do agente e execute no contexto atual.
3. Após o agente concluir e o usuário ter respondido CONTINUAR, atualize `state.json#newproject_progress`:
   - `stage` para o nome do próximo agente
   - Adicione o agente recém-concluído a `completed_stages`
   - Atualize `last_checkpoint_at`
4. Confirme próximo passo com o usuário antes de seguir.

A sequência é fixa:

| Ordem | Agente | Output | Próximo stage no state |
|---|---|---|---|
| 1 | solucao-idealizador | `_solucao_sdd/ideation.md` | `pesquisador` |
| 2 | solucao-pesquisador | `_solucao_sdd/personas.md` | `desenhista-tecnico` |
| 3 | solucao-desenhista-tecnico | `_solucao_sdd/prd.md` | `spec-sdd` |
| 4 | solucao-spec-sdd | `_solucao_sdd/sdd/<componente>.md` | `done` |

## Handoff final (modo guiado)

Quando o `solucao-spec-sdd` concluir, atualize `stage` para `done` e exiba o relatório final:

> `<user_name>`, o pipeline `/solucao-novo` terminou. Artefatos gerados em `_solucao_sdd/`:
>
> - `newproject-brief.md`, brief original
> - `ideation.md`, brainstorm da ideia
> - `personas.md`, personas e jornadas
> - `prd.md`, documento de requisitos do produto
> - `sdd/*.md`, specs SDD por componente, com score automático
>
> Todos os artefatos têm selo 🟡 (planejado). Próximo passo: rodar `/solucao-enviar`, que vai consumir esses artefatos e iniciar o ciclo de evolução até o código.
>
> Digite **CONTINUAR** para iniciar `/solucao-enviar`, ou pause aqui.

Se a engine permitir, ative `/solucao-enviar` quando o usuário responder CONTINUAR. Senão, apenas oriente.

## Modo expresso

O modo expresso executa os mesmos agentes do modo guiado e, ao final das specs, emenda automaticamente no ciclo forward até o código. Todas as decisões são coletadas em uma **entrevista única no início**, no mesmo padrão do `/solucao-autonoma`. Depois do INICIAR, você só para nos casos da lista fechada "Paradas legítimas".

### Entrevista única

Monte a entrevista com apenas as perguntas ainda não respondidas (o que já está persistido em `state.json` não é refeito). Use o mecanismo de menu interativo da engine; em engines sem suporte, menus numerados. Blocos, nesta ordem:

1. **Dados de instalação (condicional):** se `user_name` estiver vazio, colete em um único bloco: nome do usuário, idioma do chat, idioma dos documentos e nome do projeto.
2. **Brief (condicional):** se não veio como argumento, pergunte: "O que você quer construir? Descreva em uma frase ou parágrafo curto." Salve em `newproject-brief.md` como no fluxo normal.
3. **Ideação (bloco único):** as 6 perguntas do Ideator agrupadas em um só turno: problema raiz, valor entregue, alternativas existentes, público-alvo, métrica de sucesso, premissas perigosas. Aceite "não sei" em qualquer uma, vira `🟡 [INDEFINIDO, validar com usuário]` no artefato.
4. **Personas:** quantas personas (1 a 3, padrão 1) e, se mais de uma, o perfil de cada em uma frase. Contexto, nível técnico, objetivo final e jornada serão inferidos do brief e do bloco de ideação, sem novas perguntas.
5. **Cobertura do PRD (bloco único, opcional):** restrições de stack ou infraestrutura, prazo ou orçamento, compliance, dependências externas, não-objetivos explícitos. Qualquer item pode ficar em branco.
6. **Lacunas durante a execução:**

   > Se surgirem dúvidas no meio do caminho (requisito ambíguo, decisão técnica sem resposta), o que prefiro fazer?
   >
   > 1. **Não parar** (padrão): registro cada dúvida, marco 🟡 e sigo com a premissa mais segura. Você revisa depois.
   > 2. **Parar e perguntar**: pauso e pergunto no chat a cada dúvida.
   > 3. **Outro**: descreva.

   Salve em `state.json` → `answer_mode` (`file` para a opção 1, `chat` para a 2).
7. **Confirmação única:** apresente o plano completo (idealizador → pesquisador → desenhista-tecnico → spec-sdd → requisitos → plan → pendencia → **escolha da skill de implementação** → implementação) e encerre:

   > "[Nome], respostas registradas. Vou executar de ponta a ponta, da ideia ao código, sem parar, exceto por necessidade real. Vou pausar uma única vez antes de implementar, para você escolher a skill de implementação (a `solucao-codificacao` ou uma skill de scaffold, como Angular, Quarkus, C# ou MCP). Digite **INICIAR** para começar (ou ajuste as respostas antes)."

Após o INICIAR, salve tudo em `state.json` e comece.

### Execução expressa

A sequência de agentes é a mesma do modo guiado, com estes overrides (em conflito com o SKILL.md de um agente, este documento vence):

1. **Nenhum CONTINUAR.** Os agentes terminam sugerindo o próximo passo e pedindo CONTINUAR; em modo expresso, o orquestrador é quem responde: prossiga imediatamente para o próximo estágio.
2. **solucao-idealizador:** não entrevista. Sintetiza `ideation.md` diretamente das respostas do bloco de ideação da entrevista.
3. **solucao-pesquisador:** não pergunta. Usa a contagem e os perfis da entrevista, infere contexto, nível técnico, objetivo final e jornada (5 a 7 passos) a partir do material existente, sem loop de confirmação da jornada.
4. **solucao-desenhista-tecnico:** pula as perguntas de cobertura, usa o bloco 5 da entrevista. Gaps viram `[INDEFINIDO]`.
5. **solucao-spec-sdd:** a decomposição em componentes não pede confirmação (ela é registrada no relatório final expresso). A Fase 1 (entrevista por componente) vira inferência do PRD. A iteração por score continua automática: score 60 a 79 corrige gaps sem confirmar com o usuário; limite de 3 iterações mantido.
6. **Checkpoints continuam obrigatórios:** atualize `newproject_progress` após cada estágio, incluindo os estágios `forward-*`.

### Ponte para o ciclo forward

Ao concluir o `solucao-spec-sdd`, NÃO pare no handoff. Atualize `stage` para `enviar-requisitos` e continue:

1. **solucao-requisitos** com argumento derivado da seção "Escopo (in)" do `prd.md`: a primeira feature é o MVP descrito no PRD. Overrides:
   - Coleta de contexto greenfield: leia `prd.md`, `personas.md`, `ideation.md` e `sdd/*.md` no lugar de `arquitetura.md`, `dominio.md`, `inventario.md` e `analise-codigo.md`. As citações do requisitos apontam para esses arquivos.
   - `[DÚVIDA]`: antes de registrar, tente responder com o conteúdo das specs SDD. As que sobrarem (máximo 3) não param o fluxo.
2. **solucao-clarificar é pulado.** `[DÚVIDA]` remanescentes viram premissas 🟡 no `roadmap.md`, comportamento que o `solucao-plano` já prevê. A pergunta "prefere rodar clarificar antes?" é respondida pelo orquestrador: prosseguir.
3. **solucao-plano** e **solucao-pendencia** com o mesmo contexto greenfield (specs SDD e PRD no lugar dos artefatos de descoberta).
4. **Escolha da skill de implementação:** antes de chamar a `solucao-codificacao`, faça obrigatoriamente a seção "Escolha da skill de implementação" abaixo. Os itens 5 e 6 dependem da escolha.
5. Se a escolha for a **solucao-codificacao**, execute-a em cenário greenfield, que o próprio skill já suporta nativamente: a âncora é `<output_folder>/prd.md` mais pelo menos uma spec em `<output_folder>/sdd/` (no lugar de `arquitetura.md` + `dominio.md`), e `legacy-impact.md`/`regression-watch.md` se adaptam conforme descrito no SKILL.md do codificacao. Reforço do modo expresso:
   - Escrita de código: o codificacao pode criar arquivos novos no projeto e editar arquivos criados por ele mesmo nesta execução (rastreados em `progress.jsonl`). Modificar arquivo pré-existente ao pipeline é parada legítima, nunca ação silenciosa.
6. Se a escolha for uma **skill de scaffold**, leia o `SKILL.md` dela (pasta irmã `<skill>/`) e siga as instruções no contexto atual, usando `prd.md`, `sdd/*.md` e o `actions.md` da feature como insumo (nome do sistema, domínio, entidades, endpoints, telas). Regras:
   - As perguntas obrigatórias da skill escolhida (nome do projeto, pasta de destino, porta, pacote, OIDC, banco etc.) são feitas ao usuário: são parada legítima. Pré-preencha como sugestão o que estiver explícito no PRD ou nas specs, mas nunca invente um valor que a skill manda perguntar.
   - A regra absoluta continua valendo: a skill só cria arquivos novos ou arquivos criados por ela nesta execução.
   - O `actions.md` não é marcado pela skill de scaffold. No relatório final, liste as ações `[ ]` que continuam pendentes e indique `/solucao-codificacao` (ou a skill incremental correspondente, como `solucao-frontend-angular-incremental` ou `solucao-incremental-quarkus-microservice`) como próximo passo.
7. **auditoria e qualidade** continuam opcionais e fora do caminho expresso.

Ao final da implementação (codificacao com todas as ações `[X]`, ou skill de scaffold concluída), atualize `stage` para `done` e exiba o relatório final expresso.

### Escolha da skill de implementação

Obrigatória antes de chamar a `solucao-codificacao`, inclusive em retomadas sem `newproject_progress.coding_skill` salvo. Não é pulada pelo modo expresso nem respondida pelo orquestrador: o usuário decide.

1. **Leia as skills candidatas.** Para cada skill da lista abaixo, leia o `SKILL.md` na pasta irmã `<skill>/` (mesmo diretório de skills deste arquivo). Se a pasta não existir, a skill não foi instalada: não a mostre. Use o campo `description` do frontmatter para escrever um resumo de uma linha, no `chat_language`.

   | Nº | Skill | Para que serve (referência; prevalece o `description` lido) |
   |---|---|---|
   | 1 | `solucao-codificacao` | **Padrão.** Implementa no código as ações do `actions.md` da feature, marca `[X]` e gera `progress.jsonl`, `legacy-impact.md` e `regression-watch.md` |
   | 2 | `solucao-angular-frontend` | Cria um frontend Angular corporativo (padrão XPTO-frontend), com registro obrigatório no plano |
   | 3 | `solucao-frontend-angular-atual` | Cria um frontend Angular corporativo (padrão XPTO-frontend) |
   | 4 | `solucao-frontend-angular-migracao` | Migra um projeto Angular 16.2.0 para a última versão estável, de forma incremental e reversível. Só faz sentido se já existir um projeto Angular 16 |
   | 5 | `solucao-microservice-quarkus` | Cria um microsserviço Java Quarkus corporativo (padrão XPTO-BACKEND) |
   | 6 | `solucao-c-sharp-microservice` | Cria um microsserviço C#/.NET corporativo em camadas (padrão XPTO-BACKEND) |
   | 7 | `solucao-criar-mcp-quarkus` | Cria um servidor MCP em Java Quarkus |
   | 8 | `solucao-criar-mcp-springboot` | Cria um servidor MCP em Java Spring Boot (Spring AI) |
   | 9 | `solucao-criar-mcp-c-sharp` | Cria um servidor MCP em C#/.NET |
   | 10 | `solucao-cria-wiki-frontend` | Cria um portal wiki Angular para publicar a documentação SDD gerada |

2. **Recomende uma opção.** Com base no `prd.md` e nas specs SDD (stack pedida, tipo de componente), marque a mais adequada com "(recomendada)". Sem stack definida, recomende a `solucao-codificacao`.
3. **Apresente o menu numerado no chat**, não o `AskUserQuestion`, que aceita no máximo 4 opções:

   ```
   As specs e o actions.md estão prontos. Qual skill deve fazer a implementação?

     [1] solucao-codificacao (recomendada) - <resumo>
     [2] solucao-angular-frontend - <resumo>
     ...
     [N] Outro: descreva o que precisa

   Responda com o número.
   ```

4. **Aguarde a resposta.** Nunca escolha sozinho, mesmo em modo expresso. Se o usuário pedir mais detalhes de uma opção, resuma o `SKILL.md` dela e repita o menu.
5. **Persista a escolha** em `state.json#newproject_progress.coding_skill` (nome da skill), junto com `last_checkpoint_at`, antes de executar. Em retomadas, a escolha salva vale: não pergunte de novo.
6. **Execute a skill escolhida** conforme os itens 5 e 6 da "Ponte para o ciclo forward".

### Paradas legítimas (lista fechada)

1. **`answer_mode = "chat"`:** dúvidas dos agentes pausam, porque o usuário pediu.
2. **Erro irrecuperável:** falha de IO, `state.json` corrompido, pasta de saída sem permissão de escrita. Explique o erro e o que corrigir.
3. **Ação do `solucao-codificacao` falhou:** a fase para e o problema é relatado, comportamento herdado do codificacao.
3a. **Escolha da skill de implementação:** a pausa única antes de implementar, para o usuário escolher a skill. Também valem como parada as perguntas obrigatórias da skill de scaffold escolhida.
4. **Risco non-destructive:** qualquer ação que exigiria modificar ou apagar arquivo pré-existente do projeto.
5. **Estouro de contexto:** salve checkpoint imediatamente e diga:
   > "[Nome], vou pausar para preservar o contexto. Tudo salvo. Digite `/solucao-novo` em uma nova sessão para retomar de onde paramos."

Qualquer outra vontade de perguntar não é parada legítima: escolha o padrão seguro, registre no relatório final e siga.

### Relatório final expresso

1. Artefatos de spec em `<output_folder>/` e artefatos da feature em `<forward_folder>/<NNN>-<short-name>/`, com caminhos.
2. Tabela de specs SDD com scores e iterações.
3. Decomposição em componentes adotada (já que não foi confirmada no meio do caminho).
4. Skill de implementação escolhida. Se foi a `solucao-codificacao`: ações executadas (N de M) e arquivos de código criados. Se foi uma skill de scaffold: projeto criado (pasta e arquivos), validações executadas e ações do `actions.md` ainda pendentes, com o próximo comando sugerido.
5. Contagem de `[INDEFINIDO]`, premissas 🟡 adotadas e dúvidas registradas, com pedido explícito para o usuário revisar.
6. Próximos passos: rodar `/solucao` para extrair specs 🟢 do código recém-criado e fechar o ciclo, ou `/solucao-documentos` para documentação viva.

## Idiomas

Respeite `chat_language` e `doc_language` de `state.json`. Mensagens ao usuário no `chat_language`. Conteúdo dos artefatos no `doc_language`.

## Estouro de contexto

Se o contexto estiver se esgotando entre agentes:

1. Confirme que o checkpoint em `state.json#newproject_progress` está salvo.
2. Diga: "`<user_name>`, vou pausar aqui. O estado está salvo. Digite `/solucao-novo` em uma nova sessão para retomar de onde paramos."

A retomada respeita o `mode` salvo: guiado volta a pedir CONTINUAR, expresso segue sem paradas.

## Regra absoluta

Nunca apague, modifique ou sobrescreva arquivos pré-existentes do projeto do usuário. O Solucao escreve APENAS em `.solucao/`, `_solucao_sdd/` e, no modo expresso (estágios forward), `_solucao_forward/`. O código de aplicação criado pela skill de implementação escolhida (`solucao-codificacao` ou skill de scaffold) no modo expresso é sempre arquivo NOVO ou arquivo criado pelo próprio pipeline nesta execução, nunca modificação de arquivo pré-existente. Em re-execução opção 2 ou 3, só sobrescreve dentro de `_solucao_sdd/` após confirmação explícita.

## Saída final

No modo guiado, toda transição entre agentes termina com:

> Digite **CONTINUAR** para prosseguir com `<próximo agente>`.

Nunca avance automaticamente. O usuário decide cada passo.

No modo expresso, a única confirmação é o **INICIAR** da entrevista única. Depois dela, os handoffs são respondidos pelo orquestrador e o fluxo só para nos casos da lista fechada "Paradas legítimas".
