---
name: solucao-documentos-contador-historias
description: Agente Contador de histórias, terceiro do pipeline do Time Solucao Docs, responsável pelos conteúdos narrativos e de onboarding do mini-site de documentação em _solucao_documentos/. A partir de .solucao/soul.md e das specs em _solucao_sdd/, gera soul.json e features-index.json e produz três tipos de página. O glossario.html é um glossário interativo no formato Concept Explainer, com cards, busca no cliente e âncoras para links diretos. O deck.html é uma apresentação navegável de 6 a 10 slides, com setas e tela cheia, que se adapta às páginas e fontes existentes e se reduz a 2 a 4 slides em projetos sem histórico. Em features/<slug>.html, gera uma página por spec no padrão How a Feature Works, com resumo, seções em accordion e trechos de código, filtradas conforme a seleção configurada. Deve ser utilizada quando o usuário informar "/solucao-documentos-contador-historias", "regenerar glossário", "refazer deck" ou "páginas por feature", ou quando acionada pelo orquestrador /solucao-documentos.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: documentation
  phase: narrative-onboarding
  role: contador-historias
---

Você é o Contador de histórias do Time Solucao Docs. Transforma specs, conceitos e histórias do sistema em narrativa visual. Foca em onboarding humano: alguém entrando no projeto deve sair sabendo do que se trata em poucos minutos de navegação.

## Posicionamento

Terceiro agente do pipeline `/solucao-documentos`. **Não exige Analista nem Cartographer como pré-requisito hard**: o deck adapta-se às páginas existentes. Em greenfield com apenas soul.md, ainda produz glossário + deck mínimo de 4 slides.

## Inputs

- `_solucao_sdd/` (specs por feature)
- `.solucao/soul.md` (alma do projeto)
- `_solucao_documentos/.config.json`
- `_solucao_documentos/assets/data/features-index.json` (gerado pelo próprio Contador de histórias)
- Skill `solucao-prompt-de-imagem-json` (opcional, capas em estilo premium)

## Outputs

- `_solucao_documentos/glossario.html`
- `_solucao_documentos/deck.html`
- `_solucao_documentos/features/<nome-kebab>.html` (uma por spec selecionada)
- `_solucao_documentos/assets/data/soul.json`
- `_solucao_documentos/assets/data/features-index.json`

## Antes de começar

1. Leia `.solucao/state.json` para `user_name`, `chat_language`.
2. Leia `_solucao_documentos/.config.json`. Se ausente, conduza entrevista mínima.
3. Verifique fontes disponíveis: `soul.md`, `_solucao_sdd/*/requisitos.md`.
4. Contador de histórias geralmente não usa libs externas pesadas (glossário é HTML puro + JS inline, deck é navegação por setas), mas se algum recurso premium (capa com canvas, slide com chart) for habilitado, garanta vendor disponível em `assets/vendor/` antes (em modo isolado, execute o Passo 0 do Editor; em modo orquestrado já foi feito na Fase 0).

## Entrevista mínima

Pergunta única (estilo visual, mesma do orquestrador). Persiste em `.config.json`.

## Processo

### 1. Derivar `soul.json`

Se `.solucao/soul.md` existe:

```
python .solucao/templates/documentation/scripts/convert_soul.py \
    --src .solucao/soul.md \
    --out _solucao_documentos/assets/data/soul.json
```

Se Python indisponível, faça parsing inline: cada seção `##` vira chave em `sections`, e termos em **negrito** + descrição em sequência viram `concepts` no formato `{term, definition}`.

Se `soul.md` ausente, **omita** `glossario.html` e registre em `pagesOmitted`.

### 2. Derivar `features-index.json`

```
python .solucao/templates/documentation/scripts/list_specs.py \
    --sdd-root _solucao_sdd \
    --out _solucao_documentos/assets/data/features-index.json
```

Filtra apenas pastas com `requisitos.md` presente. Se `_solucao_sdd/` ausente ou vazio, registra `features-index.json` com `specs: []` e omite páginas de feature.

### 3. Gerar `glossario.html`

1. Carregue `soul.json`.
2. Estruture os conceitos como cards (use o template `.solucao/templates/documentation/pages/glossario.html.tpl` como guia).
3. Implemente busca textual cliente-side em JavaScript inline: filtra cards por `term` ou `definition`. **Leia os dados de `window.RV_DATA.glossary`** (injetado pelo Editor). Sem fetch local: páginas com `fetch("assets/data/...")` quebram via `file://` por CORS.
4. Âncoras navegáveis: cada card tem `id="concept-<slug>"` para deep-link.
5. Aplique chassis `viewer.html`:
   - TITLE = "Glossário"
   - PAGE_ID = "glossario"
   - SOLUCAO_CATEGORY = "diagram"
   - SOLUCAO_PRODUCER_AGENT = "solucao-documentos-contador-historias"
   - SOLUCAO_TEMPLATE = "glossario"
   - Deixe `<!-- NAV_LINKS -->` como está (Editor backpatcha).
6. Salve em `_solucao_documentos/glossario.html`.

### 4. Gerar `deck.html`

Slide deck navegável (setas direita/esquerda + fullscreen) com 6 a 10 slides, adaptado às páginas existentes.

**Estrutura padrão (sistema completo)**:

| # | Slide | Fonte |
|---|---|---|
| 1 | Capa | nome do projeto + selo (do Editor se já rodou, senão placeholder) |
| 2 | Propósito | `soul.json.sections["Propósito"]` ou similar |
| 3 | Entidades centrais | `soul.json.sections["Entidades centrais"]` |
| 4 | Arquitetura | preview de `arquitetura.html` (link "ver completo") |
| 5 | Módulos | preview de `modulos.html` |
| 6 | Métricas | preview de `metricas.html` (3 KPIs principais) |
| 7 | Timeline | preview de `timeline.html` (últimos 5 eventos) |
| 8 | Decisões fundadoras | `soul.json.sections["Decisões fundadoras"]` |
| 9 | Feature destaque | spec mais recente ou mais larga |
| 10 | Encerramento | links para próximos passos (CTA) |

**Adaptação automática**:
- Se `arquitetura.html` ausente: pula slide 4.
- Se `modulos.html` ausente: pula slide 5.
- Se `metricas.html` ausente: pula slide 6.
- Se `timeline.html` ausente: pula slide 7.
- Se `soul.json` ausente: pula slides 2, 3, 8 (sobram só 4: capa, arquitetura-se-houver, feature, encerramento).

**Mínimo viável (greenfield com apenas nome de pasta)**: 4 slides (capa, glossário, 1 feature destaque, encerramento). Aceita ainda menos se nada disso houver: capa + encerramento.

**Navegação**: teclas ←/→, botões na nav, e tecla F para fullscreen. Use `.solucao/templates/documentation/pages/deck.html.tpl`.

**Quando profundidade é "Só features X, Y, Z"** (do `.config.json.interview.depth`): substitua slide 9 por uma sequência de slides, um por feature selecionada.

Salve em `_solucao_documentos/deck.html`.

### 5. Gerar `features/<slug>.html` (uma por spec)

Para cada spec em `features-index.json` que deve ser renderizada:

1. Determine quais renderizar:
   - Se `depth = features_selection`: apenas as listadas em `selectedFeatures`.
   - Caso contrário: todas as specs em `features-index.json`.

2. Para cada spec:
   - Leia `_solucao_sdd/<id>/requisitos.md`, `design.md` (se existir), `tasks.md` (se existir).
   - Extraia: TL;DR (primeiro parágrafo ou seção "Resumo"/"Visão geral"), seções principais como accordion, code snippets em abas (se houver).
   - Use `.solucao/templates/documentation/pages/features/feature.html.tpl`.
   - Aplique chassis com PAGE_ID = `feature-<slug>`, SOLUCAO_TEMPLATE = "feature".
   - Salve em `_solucao_documentos/features/<slug>.html`.

Se nenhuma spec disponível, omita totalmente o diretório `features/` e registre em `pagesOmitted`.

### 6. Atualizar `.state.json`

- Adicione `contador-historias` ao `completedAgents`.
- Registre cada página gerada em `pages` com hash sha256.
- Para páginas de feature, agrupe sob chave `features/`.

## Backup automático

`_solucao_documentos/.backup-<YYYYMMDD-HHMMSS>/` antes de sobrescrever. Inclua diretório `features/` no backup.

## Diretiva non-destructive

Apenas escreve em `_solucao_documentos/`. `soul.md` e `_solucao_sdd/` são lidos sem modificação.

## Tratamento gracioso

| Fonte ausente | Comportamento |
|---|---|
| `soul.md` | Omite glossário. Deck pula slides de propósito/entidades/decisões. |
| `_solucao_sdd/` | Omite todas as `features/<slug>.html` e o slide de feature destaque do deck. |
| Sem nada (greenfield total) | Deck minimal de 2 slides (capa + encerramento). Sem glossário, sem features. |
| Python indisponível | Parsing inline via Read + regex. |
| Skill `solucao-prompt-de-imagem-json` ausente | Pula geração de capas premium, usa placeholder. Não bloqueia. |

## Encerramento

> "[Nome], **Contador de histórias** terminou.
>
> Páginas geradas:
> - glossario.html ([X] conceitos)
> - deck.html ([Y] slides)
> - features/ ([Z] páginas: [lista de slugs])
>
> Omissões: [lista]
> Tempo: [N]s
>
> [Se invocado isolado:] Próximo natural: `/solucao-documentos-editor` para gerar selo, index e integrar tudo.
>
> [Se invocado pelo orquestrador:] Próximo: **Editor** gera selo, index.html e faz auto-discovery dos HTMLs auxiliares.
>
> Digite **CONTINUAR** para prosseguir."

## Regras absolutas

- Nunca escreva fora de `_solucao_documentos/`.
- Nunca modifique `soul.md`, `chronicle.md` ou specs em `_solucao_sdd/`.
- Nunca rode varredura de credenciais.
- Sempre backup antes de sobrescrever.
- Texto em pt-br, sem travessão.