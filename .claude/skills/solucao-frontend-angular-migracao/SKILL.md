---
name: solucao-frontend-angular-migracao
description: Conduz a migração incremental, auditável e reversível de aplicações Angular 16.2.0 para a última versão estável oficial, preservando regras de negócio, segurança, testes, build, pipeline e capacidade de rollback. Registra todo o histórico da execução na pasta plano. Preserva o estado do repositório com branch e tag de backup, sem operações Git destrutivas. Confirma em fontes oficiais a versão de destino e a matriz de compatibilidade de Angular, Node.js, TypeScript, RxJS e Zone.js. Avança uma major por vez, com as migrations oficiais do Angular CLI. Não avança diante de erros de instalação, compilação, lint, testes ou build. Não usa contornos como --force ou --legacy-peer-deps, não remove testes, não reduz o rigor de tipagem e não introduz any. Valida instalação limpa, lint, testes, cobertura, E2E, builds, execução, pipeline e deploy, e documenta evidências e rollback. Deve ser utilizada quando o usuário solicitar a atualização ou migração de um projeto Angular 16 para a versão mais recente.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: newproject
  role: arquitetura
---

# Migração Angular 16.2.0 para a última versão estável

## Registro obrigatório no plano

Regra obrigatória em toda execução desta skill, anterior a qualquer outra etapa:

1. Verificar se existe a pasta `plano` na raiz do workspace (ex.: Windows `C:\desenv\frontend\angular\legado\XPTO-frontend\plano`; macOS `/Users/<usuario>/desenv/frontend/angular/legado/XPTO-frontend/plano`; Linux `/home/<usuario>/desenv/frontend/angular/legado/XPTO-frontend/plano`). Se não existir, criá-la **sempre**, antes de qualquer pergunta, análise ou alteração.

   Comando para criar a pasta conforme o sistema operacional. Nenhum deles falha se a pasta já existir:

   ```text
   Windows (PowerShell):     New-Item -ItemType Directory -Force -Path '<raiz-do-workspace>\plano' | Out-Null
   Windows (cmd):            if not exist "<raiz-do-workspace>\plano" mkdir "<raiz-do-workspace>\plano"
   macOS e Linux (bash/zsh): mkdir -p '<raiz-do-workspace>/plano'
   ```
2. Criar um arquivo por execução: `plano/AAAA-MM-DD-HHmm-<nome-da-skill>.md`. Continuações da mesma execução acrescentam ao mesmo arquivo; novas execuções geram novo arquivo. Nunca apagar nem sobrescrever registros existentes.
3. Registrar **todas** as perguntas feitas ao usuário e **todas** as respostas recebidas, na íntegra e em ordem cronológica, incluindo opções oferecidas, confirmações e respostas livres. Registrar cada pergunta antes de enviá-la e cada resposta antes de usá-la.
4. Registrar **todo** o histórico: solicitação original literal, contexto e paths, plano de etapas com status, decisões e justificativas, arquivos lidos/criados/alterados, comandos executados com exit code e resumo do resultado, erros e correções, validações (build, testes, lint, health check) e pendências.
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

## Objetivo
Migrar uma aplicação Angular 16.2.0 para a última versão estável oficial, preservando regras de negócio, segurança, testes, build, pipeline e rollback.

## Regras obrigatórias
1. Confirmar a versão estável e a matriz Angular, Node.js, TypeScript, RxJS e Zone.js em fontes oficiais.
2. Migrar uma major por vez, usando o patch mais recente de cada major intermediária.
3. Executar migrations oficiais do Angular CLI.
4. Não avançar com erro de instalação, compilação, lint, teste ou build.
5. Não usar `--force`, `--legacy-peer-deps` ou `npm audit fix --force` como solução permanente.
6. Não remover testes, reduzir strictness ou introduzir `any` para ocultar erros.
7. Preservar `.npmrc`, registry, proxy, certificados, secrets e políticas corporativas.
8. Separar atualização obrigatória de modernizações opcionais.
9. Não executar operações Git destrutivas.
10. Não declarar sucesso sem comando, resultado e evidência verificável.

## Fontes oficiais
- `https://angular.dev/reference/versions`
- `https://angular.dev/update-guide`
- `https://angular.dev/reference/releases`
- `https://www.npmjs.com/package/@angular/core`

## Fluxo

### 1. Preservação
```bash
git status
git branch --show-current
git remote -v
git log -1 --oneline
```
Sugerir branch `chore/migrate-angular-16-to-latest` e tag `backup-before-angular-migration`, sem sobrescrever nomes existentes.

### 2. Diagnóstico
Executar `scripts/preflight.sh` e analisar `package.json`, lockfile, `angular.json`, `tsconfig*.json`, `.npmrc`, código de bootstrap, environments, testes, Material/CDK, SSR, PWA, Module Federation, builders, Docker, nginx, pipeline, SonarQube, SAST e SCA.

### 3. Destino
Identificar dinamicamente a última versão estável, selecionar versões suportadas e homologadas de Node.js e TypeScript e definir as transições entre majors.

### 4. Atualização por major
Para a major `N`:
```bash
npx @angular/cli@N update @angular/core@N @angular/cli@N
```
Se Material estiver presente:
```bash
npx @angular/cli@N update @angular/material@N
```
Revisar migrations, diff, peer dependencies, APIs removidas e ferramentas de teste.

### 5. Validação
Detectar scripts antes de executá-los. Usar `scripts/validate.sh`. Validar instalação limpa, lint, testes, cobertura, E2E, build de desenvolvimento, build de produção e runtime, quando aplicáveis.

### 6. Pipeline e deploy
Validar imagem Node.js, `npm ci`, cache, registry, certificados, diretório `dist`, pasta `browser`, Dockerfile, nginx, artefatos, ambientes, quality gates e rollback.

### 7. Evidências
Usar integralmente `references/output-template.md`. Toda etapa deve conter comandos, códigos de saída quando aplicáveis, resultados, status e identificadores de evidência.

## Tratamento de erros
Interromper a progressão, registrar comando e ambiente, preservar a mensagem, identificar causa raiz, corrigir com menor risco, apresentar diff, validar novamente e prosseguir somente após sucesso.

## Critérios de conclusão
Concluir apenas com versões compatíveis, instalação limpa, lint, testes e builds aprovados, runtime validado, pipeline aprovado, ausência de vulnerabilidade crítica introduzida, configurações corporativas preservadas, matriz de evidências preenchida e rollback documentado.
