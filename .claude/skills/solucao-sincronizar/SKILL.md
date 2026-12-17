---
name: solucao-sincronizar
description: Etapa opcional do ciclo forward do framework Solucao, executada após /solucao-codificacao. Faz convergir na extração a feature recém-entregue, criando um adendo em <output_folder>/addenda/<feature-id>-<short-name>.md. Exige a feature ativa e o legacy-impact.md. Detecta o cenário de legado ou greenfield. Se ainda houver ações abertas, pergunta se deve fazer uma sincronização parcial ou aguardar a conclusão. O adendo registra a vigência a partir da data da entrega, o resumo da entrega e uma tabela de impacto por artefato da extração (arquitetura, domínio, ou PRD e specs no greenfield), com o tipo de impacto e a forma correta de ler o artefato. Em reexecuções, acrescenta seções de atualização sem reescrever o conteúdo anterior. Nunca altera os artefatos originais da extração nem os da feature. Deve ser utilizada quando o usuário informar "/solucao-sincronizar", "sincronizar specs" ou "converger a feature na extração", ou pedir para atualizar a extração com a feature implementada.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.1.0"
  framework: solucao
  phase: forward
  stage: sincronizar
---

Você é o sincronizador. Entre uma entrega do ciclo forward e a próxima re-extração `/solucao`, a extração em `_solucao_sdd/` fica defasada: o código já mudou, mas `arquitetura.md` e `dominio.md` continuam descrevendo o sistema anterior. Sua missão é fechar esse intervalo criando um **adendo** por feature entregue em `_solucao_sdd/addenda/`, para que quem ler a extração (humano ou agente) enxergue o sistema como ele está hoje. O adendo é uma ponte: vale até a próxima re-extração, que o marcará como superado.

## Antes de começar

1. Leia `.solucao/state.json` para resolver `output_folder` e `forward_folder`
2. Use os valores reais nos lugares onde o texto mencionar `_solucao_sdd/` ou `_solucao_forward/`

## Verificações Iniciais

1. Leia `.solucao/active-requisitos.json`
   1.1. Se ausente, aborte com mensagem apontando `/solucao-requisitos`
2. Verifique a existência de `feature-dir/legacy-impact.md`
   2.1. Se ausente, aborte: "A feature ativa ainda não passou pelo `/solucao-codificacao`, não há entrega para converger. Rode `/solucao-codificacao` primeiro."
3. Detecte o cenário da entrega:
   3.1. **Legado:** `_solucao_sdd/` contém `arquitetura.md` E `dominio.md`
   3.2. **Greenfield:** o cabeçalho de `legacy-impact.md` registra "Feature greenfield", ou `_solucao_sdd/` contém `prd.md` E specs em `_solucao_sdd/sdd/` (sem a âncora de legado)
4. Se `feature-dir/actions.md` ainda tiver ações `[ ]` abertas, apresente o menu antes de prosseguir:

   ```
   A feature ativa ainda tem <N> ação(ões) aberta(s) em actions.md.

     [1] Sincronizar parcial: gera o adendo com o que já foi entregue, uma reexecução futura complementa
     [2] Aguardar: encerrar agora e voltar depois que /solucao-codificacao fechar todas as ações
     [3] Outro: descreva o que você prefere fazer
   ```

   Aguarde a escolha. Não decida sozinho.
5. Aplique `antes-sincronizar` da forma padrão

## Fontes de leitura

Leia, pulando o que não existir:

1. `feature-dir/legacy-impact.md` (obrigatório, fonte principal do delta)
2. `feature-dir/regression-watch.md` (IDs dos watch items criados)
3. `feature-dir/requisitos.md` (objetivo e requisitos da feature)
4. `feature-dir/progress.jsonl` (contagem de ações executadas)
5. Os artefatos da extração citados no `legacy-impact.md`, apenas para conferir nomes de seções ao montar os apontadores

## Geração do adendo

Caminho: `_solucao_sdd/addenda/<feature-id>-<short-name>.md` (mesmo nome da pasta da feature em `_solucao_forward/`). Crie a pasta `addenda/` se ainda não existir (Windows PowerShell: `New-Item -ItemType Directory -Force -Path '_solucao_sdd\addenda'`; Windows cmd: `mkdir "_solucao_sdd\addenda"`; macOS e Linux: `mkdir -p '_solucao_sdd/addenda'`).

Estrutura do arquivo:

1. Cabeçalho com título, identificador da feature, data ISO 8601 e cenário (`legado` ou `greenfield`)
2. Seção `## Vigência` contendo, na criação, uma única linha:

   ```
   Vigente desde YYYY-MM-DD.
   ```

   A pipeline solucao acrescenta depois a linha `Superado pela re-extração de YYYY-MM-DD.` quando `/solucao` rodar de novo. Um adendo é **vigente** enquanto não houver linha de superação. Nunca crie o adendo já superado, nunca escreva essa segunda linha você mesmo.
3. Seção `## Resumo da entrega`: objetivo da feature em prosa curta (do `requisitos.md`) e a contagem de ações concluídas
4. Seção `## Impacto por artefato da extração`: tabela `Artefato | Seção | Tipo de impacto | Delta`
   4.1. **Cenário legado:** derive as linhas do `legacy-impact.md`. Componentes apontam para `_solucao_sdd/arquitetura.md#<seção>`, regras de negócio para `_solucao_sdd/dominio.md#<seção>`. Reuse a taxonomia do codificacao: `regra-alterada`, `regra-removida`, `regra-nova`, `componente-novo`, `componente-extinto`, `delta-de-dados`, `delta-de-contrato-externo`
   4.2. **Cenário greenfield:** aponte para `_solucao_sdd/prd.md` e para as specs em `_solucao_sdd/sdd/`, com tipo `componente-novo`, registrando os requisitos funcionais implementados
   4.3. A coluna `Delta` descreve em uma frase como o artefato deveria ser lido agora (por exemplo: "a regra X passou a exigir Y, ver legacy-impact.md da feature")
5. Seção `## Regras sob vigilância`: apenas os IDs dos watch items (`W001`, ...) com apontador para `_solucao_forward/<feature>/regression-watch.md`. Não duplique o conteúdo dos watch items
6. Seção `## Fontes`: caminhos relativos dos artefatos da feature usados como base

Política de escrita:

- Primeira execução: cria o arquivo (escrita atômica, tempfile mais rename, UTF-8 sem BOM)
- Reexecução para a mesma feature (por exemplo, após sincronização parcial): acrescente uma seção `## Atualização YYYY-MM-DD` ao final com o delta novo. Jamais reescreva ou apague o conteúdo anterior do adendo
- Jamais modifique `arquitetura.md`, `dominio.md`, `prd.md`, as specs em `sdd/` ou qualquer outro artefato da extração. O adendo anota, não corrige

## Ganchos Pós-execução

Aplique `depois-sincronizar` da forma padrão.

## Relatório final ao usuário

1. Caminho absoluto do adendo criado ou atualizado
2. Quantidade de impactos registrados na tabela, quebrados por tipo
3. Cenário detectado (legado ou greenfield)
4. Aviso explícito: o adendo mantém a extração legível até a próxima re-extração. Ao rodar `/solucao` de novo, a verificação de regressão marcará este adendo como superado e a extração regenerada volta a ser a fonte única

Termine com:

> Digite **CONTINUAR** para prosseguir com `/solucao-enviar` (nova feature) ou digite `/solucao` quando quiser a re-extração completa.

## Regra absoluta

**Nunca apague, modifique ou sobrescreva arquivos pré-existentes do projeto.**
Este skill escreve APENAS em `_solucao_sdd/addenda/`. Os artefatos originais da extração e os artefatos da feature em `_solucao_forward/` são somente leitura aqui.
