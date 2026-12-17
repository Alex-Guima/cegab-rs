---
name: solucao-cria-wiki-frontend
description: Cria, a partir do template da própria skill, um portal wiki frontend Angular com nome dinâmico (por exemplo, XPTO-wiki-frontend) para publicar e navegar pela documentação SDD de uma ou mais aplicações, organizada por aplicação e camada, em Markdown, Mermaid, DDL e fontes legadas, inclusive CA GEN/mainframe em EBCDIC. Coleta o sistema, a organização, o caminho da pasta plano, o grupo e o subgrupo do menu, o diretório de destino, o título do portal e o nome da wiki, além de aplicações, camadas, pacote npm e porta opcionais. Gera o projeto parametrizado por wiki.config.json com o script adequado ao sistema operacional (PowerShell no Windows; shell e Node no macOS e no Linux), sem incluir pastas de documentação (_<sigla>_sdd). Registra todo o histórico na pasta plano e orienta a validação por testes Vitest com cobertura mínima de 80%, indexação do conteúdo, build e health check. Deve ser utilizada quando o usuário solicitar a criação de uma wiki, um portal ou um visualizador de documentação SDD.
argument-hint: 'Nome da wiki, pasta do projeto e aplicações documentadas (ex.: XPTO-wiki-frontend; C:\dev\XPTO-wiki-frontend ou ~/dev/XPTO-wiki-frontend; XPTO,XPTO Mobile)'
user-invocable: true
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: newproject
  role: arquitetura
---

# Scaffold de Wiki Frontend

Todos os valores (sistema, organização, menu, pastas, pacote, título, wiki) são sempre informados pelo usuário. `XPTO-wiki-frontend` é apenas um exemplo; nunca invente nomes, siglas ou rótulos que o usuário não informou.

Gera um portal Angular independente para navegar pela documentação SDD de uma ou mais aplicações. O conteúdo do portal vem do diretório [template/](template/), que é copiado e parametrizado por um destes scripts equivalentes (mesmos parâmetros, validações e saída):

| Sistema | Script |
| --- | --- |
| Windows | [scripts/new-wiki-frontend.ps1](scripts/new-wiki-frontend.ps1) (PowerShell) |
| macOS e Linux | [scripts/new-wiki-frontend.sh](scripts/new-wiki-frontend.sh), que chama [scripts/new-wiki-frontend.mjs](scripts/new-wiki-frontend.mjs) |
| Qualquer sistema com Node | `node scripts/new-wiki-frontend.mjs` |

Detecte o sistema operacional do usuário antes de executar. No macOS e no Linux, nunca dependa do PowerShell (`pwsh` não vem instalado).

Stack do template: Angular 19.2, TypeScript 5.8, Vitest 4 (`@analogjs/vitest-angular`, jsdom, cobertura v8 ≥ 80%), marked, mermaid e DOMPurify. Os pacotes `npm` são pinados em `package-lock.json`, com `packageManager` npm@11.8.0.

## Registro obrigatório no plano

Regra obrigatória em toda execução desta skill, anterior a qualquer outra etapa (inclusive a coleta obrigatória):

1. Perguntar ao usuário o caminho completo onde a pasta `plano` deve existir (obrigatório, sem valor padrão) e verificar se ela existe nesse caminho. Se não existir, criá-la **sempre**, antes de qualquer outra pergunta, análise ou alteração. Registrar essa primeira pergunta e resposta no plano assim que a pasta existir. A pasta `plano` não faz parte do template nem da wiki gerada e não deve ser copiada para ela.
2. Criar um arquivo por execução: `plano/AAAA-MM-DD-HHmm-<nome-da-skill>.md`. Continuações da mesma execução acrescentam ao mesmo arquivo; novas execuções geram novo arquivo. Nunca apagar nem sobrescrever registros existentes.
3. Registrar **todas** as perguntas feitas ao usuário e **todas** as respostas recebidas, na íntegra e em ordem cronológica, incluindo opções oferecidas, confirmações e respostas livres. Registrar cada pergunta antes de enviá-la e cada resposta antes de usá-la.
4. Registrar **todo** o histórico: solicitação original literal, contexto e paths, plano de etapas com status, decisões e justificativas, arquivos lidos/criados/alterados, comandos executados com exit code e resumo do resultado, erros e correções, validações (testes, indexação, build, health check) e pendências.
5. Atualizar o arquivo de forma incremental durante a execução, não apenas no final.
6. Nunca registrar segredos (senhas, tokens, chaves, credenciais, dados pessoais sensíveis); substituir por `[REDACTED]`.
7. A execução só é concluída com o plano atualizado e com resumo final; informar ao usuário o caminho do arquivo do plano.

Modelo mínimo do arquivo:

```markdown
# Plano - <nome-da-skill> - <AAAA-MM-DD HH:mm>

## Solicitação original
## Contexto
## Etapas
- [ ] <etapa>
## Perguntas e respostas
### P1 - <AAAA-MM-DD HH:mm>
**Pergunta:** <texto integral>
**Resposta:** <texto integral>
## Histórico
| Data/hora | Ação | Resultado |
|---|---|---|
## Resultado final
```

## Quando utilizar

Use esta skill quando o usuário pedir para criar uma wiki, um portal ou um visualizador de documentação SDD (Markdown, Mermaid, DDL e textos legados) organizada por aplicação e camada.

## Regra obrigatória: documentação fora do scaffold

As pastas de documentação (`_xpto_sdd` ou qualquer `_<id>_sdd`) **não fazem parte da skill**. Nunca copie essas pastas, nem `public/content`, `public/**/catalog.json`, `public/**/link-report.json`, `AGENTS.md`, `GEMINI.md`, `.agents/`, `.solucao/`, `.cursorrules`, `.github/modernize/`, `reports/`, `coverage/`, `dist/`, `node_modules/` ou `plano/`. O usuário inclui as pastas de documentação **depois** que a estrutura estiver criada.

## 1. Coleta obrigatória

Pergunte ao usuário, usando a ferramenta de perguntas, **todos** os itens obrigatórios abaixo que ele não tiver informado. Nenhum tem valor padrão nem pode ser inferido, sugerido como resposta automática ou preenchido pelo agente; os exemplos (como XPTO) servem só de ilustração. Não comece o scaffold sem todas as respostas. Todo exemplo de pasta/caminho apresentado ao usuário deve vir nos três formatos: Windows, Linux e macOS.

**Obrigatórios (sempre perguntar):**

1. **Nome do sistema** (`-SystemName`) — nome do sistema documentado, usado no lugar de `XPTO`. Também é a aplicação padrão quando `-Applications` não for informado.
2. **Nome da organização** (`-Organization`).
3. **Caminho completo da pasta `plano`** — usado no registro obrigatório do plano (seção anterior). Ao perguntar, apresentar exemplos nos três formatos: Windows `C:\projetos\plano`, Linux `/home/<usuario>/projetos/plano`, macOS `/Users/<usuario>/projetos/plano`.
4. **Nome do grupo do menu** (`-MenuGroup`).
5. **Nome do subgrupo do menu** (`-MenuSubgroup`).
6. **Pasta completa do projeto** (`-Destination`) — caminho completo da pasta a ser criada. Ao perguntar, apresentar exemplos nos três formatos: Windows `C:\dev\<nome-da-wiki>`, Linux `/home/<usuario>/dev/<nome-da-wiki>`, macOS `/Users/<usuario>/dev/<nome-da-wiki>`. É usada exatamente como informada; o script não anexa o nome da wiki. O script aborta, sem gravar nada, se o destino já contiver arquivos do template. Não apague nem sobrescreva arquivos sem confirmação.
7. **Título do portal** (`-PortalTitle`).
8. **Nome da wiki** (`-WikiName`) — letras sem acento, números e hífen. Também é o padrão do pacote npm, em minúsculas.

**Opcionais:**

9. **Pacote npm / projeto Angular** (`-PackageName`) — minúsculas, números, ponto e hífen. Padrão: o nome da wiki em minúsculas (ex.: `XPTO-wiki-frontend` → `xpto-wiki-frontend`). Pergunte só se o usuário quiser outro nome.
10. **Aplicações documentadas** (`-Applications`), na ordem do menu. A primeira é a padrão. Cada item pode ser `ROTULO` ou `ROTULO=pasta`. Sem pasta, o padrão é `_<id>_sdd`. Se não informadas, usa-se o nome do sistema.
11. Demais parâmetros, com padrão:

   | Parâmetro | Padrão |
   | --- | --- |
   | `-Subtitle` | `Base de Conhecimento` |
   | `-BrandMark` | 1ª letra do título |
   | `-Layers` | `legado=Sistema legado`, `frontend=Frontend`, `backend=Backend` |
   | `-Port` | `4201` |

## 2. Derivações automáticas

| Item | Regra | Exemplo |
| --- | --- | --- |
| Marca | 1ª letra do título do portal | `X` |

Para cada aplicação (exemplo `Crédito Bancário` como 3ª app):

| Item | Regra | Exemplo |
| --- | --- | --- |
| `id` | rótulo em minúsculas, sem acentos; não alfanuméricos → `-` | `credito-bancario` |
| `source` | `_<id com _>_sdd`, salvo `ROTULO=pasta` | `_credito_bancario_sdd` |
| `base` | `""` na 1ª app; `<id>/` nas demais | `credito-bancario/` |
| Saída do índice | `public/<base><camada>/` | `public/credito-bancario/legado/` |

Os tokens `__PROJECT_NAME__`, `__PORTAL_TITLE__` e `__DEV_PORT__` são substituídos em `package.json`, `package-lock.json`, `angular.json`, `.vscode/launch.json`, `src/index.html` e `README.md`.

## 3. Execução

**Windows (PowerShell):**

```powershell
& '<skill>\scripts\new-wiki-frontend.ps1' -WikiName '<nome-da-wiki>' -SystemName '<sistema>' `
  -Destination '<pasta-completa-do-projeto>' -PortalTitle '<titulo>' `
  -Organization '<organizacao>' -MenuGroup '<grupo>' -MenuSubgroup '<subgrupo>' `
  -Applications '<app1>','<app2>' -Port 4201
```

**macOS e Linux (sh + Node):**

```bash
'<skill>/scripts/new-wiki-frontend.sh' --wiki-name '<nome-da-wiki>' --system-name '<sistema>' \
  --destination '<pasta-completa-do-projeto>' --portal-title '<titulo>' \
  --organization '<organizacao>' --menu-group '<grupo>' --menu-subgroup '<subgrupo>' \
  --application '<app1>' --application '<app2>' --port 4201
```

Correspondência dos parâmetros: `-PackageName` → `--package-name`, `-Subtitle` → `--subtitle`, `-BrandMark` → `--brand-mark`; `-Applications` e `-Layers` (listas) viram `--application` e `--layer` repetidos. O `.sh` só verifica o Node e repassa os argumentos ao `.mjs`; em qualquer sistema também vale `node '<skill>/scripts/new-wiki-frontend.mjs' ...`.

No projeto gerado:

1. Execute `npm install`. Se o npm for anterior à versão 11, use `npm exec --yes npm@11.8.0 -- install`.
2. Execute `npm test`: são 69 testes, com cobertura mínima de 80%. Gera `coverage/lcov.info` e `reports/sonar-report.xml`, usados pelo `sonar-project.properties`.
3. Peça ao usuário para copiar as pastas de documentação para a raiz, no formato `<source>/<camada>/...`.
4. Execute `npm run index:content`. Ele gera `public/<base><camada>/{catalog.json,link-report.json,content/}`.
5. Execute `npm run build` para gerar o build de produção em `dist/`.
6. Execute `npm start` e valide que `http://localhost:<porta>/` retorna HTTP 200. Valide também `/favicon.ico` e `/<camada>/catalog.json` (HTTP 200):
   - Windows: `curl.exe --noproxy "*" -m 15 -o NUL -w "%{http_code}" http://localhost:<porta>/`
   - macOS e Linux: `curl --noproxy '*' -m 15 -o /dev/null -w '%{http_code}' http://localhost:<porta>/`
7. Se houver fontes CA GEN/mainframe, confirme no catálogo que aparecem legíveis (ex.: `IDENTIFICATION DIVISION`), e não como `@@@@`.

## 4. Estrutura gerada

```
wiki.config.json          # fonte única: marca, menu, aplicações e camadas
angular.json, package.json, package-lock.json, tsconfig*.json, vitest.config.mjs
sonar-project.properties, .editorconfig, .prettierrc, .gitignore, .gitattributes, README.md
                          # .gitignore vem de template/gitignore (o npm descarta .gitignore ao publicar)
.s2i/bin/{assemble,run}   # LF obrigatório (garantido por .gitattributes)
.vscode/{extensions,launch,tasks}.json
public/favicon.ico        # binário: copiado sem substituição de tokens
scripts/index-content.ts  # indexador (Node ≥ 22.6, --experimental-strip-types); UTF-8 → EBCDIC IBM-1047 → Windows-1252
src/app/{app.*, document-viewer.*, browser-global-error-listeners.*, wiki.config.ts, wiki.models.ts}
```

Para incluir uma aplicação depois, adicione um item em `applications[]` no arquivo `wiki.config.json`, usando `base` igual a `"<id>/"`. Em seguida, copie a pasta de documentação para a raiz e rode `npm run index:content`. O indexador valida ids duplicados, a regra de `base` e nomes inseguros (`..` ou caracteres fora de `[\w.-]`).

## 5. Segurança

- O HTML gerado a partir do Markdown é sanitizado com DOMPurify. Não remova essa etapa.
- Antes de publicar, confirme com o usuário que a documentação não contém dados pessoais, credenciais ou informações internas restritas.

## 6. Troubleshooting

| Sintoma | Ação |
| --- | --- |
| `Cannot read properties of null (reading 'edgesOut')` | Usar npm 11.8.0 (`npm exec --yes npm@11.8.0 -- install`) |
| 404 no `.tgz` vindo do Nexus | Validar as URLs `resolved` do lock e fixar uma versão existente em `overrides` (ex.: glob 13.0.6) |
| `spawn UNKNOWN` (esbuild) | O executável foi bloqueado pelo AppLocker (evento 8004). Solicitar liberação; não contornar o bloqueio |
| `--experimental-strip-types` desconhecido | Atualizar o Node para 22.6 ou superior |
| Acentos com `?` no PowerShell 5.1 | Ler os arquivos com `Get-Content -Encoding UTF8`. A saída do console com mojibake é só de exibição |
| Fonte CA GEN exibida como `@@@@…ÉÄÅÕ` | Arquivo EBCDIC fora do padrão (não múltiplo de 80 bytes ou com CR/LF). Reexportar em registros fixos de 80 colunas ou converter para UTF-8 |
| `^M` / `bad interpreter` no S2I | `.s2i/bin/*` com CRLF. Manter `.gitattributes` e normalizar com `git add --renormalize .` |
| `localhost` trava no `Invoke-WebRequest` | Usar `curl.exe --noproxy "*"` |
| `pwsh: command not found` no macOS/Linux | Usar `scripts/new-wiki-frontend.sh` (ou `node scripts/new-wiki-frontend.mjs`); não é preciso instalar o PowerShell |
| `Permission denied` ao rodar o `.sh` | `chmod +x '<skill>/scripts/new-wiki-frontend.sh'` ou rodar `sh '<skill>/scripts/new-wiki-frontend.sh' ...` |