---
name: solucao-ajustes-sonar
description: solucionar de forma segura, rastreavel e validada problemas apontados pelo sonarqube ou sonarlint em codigo-fonte. usar quando o usuario solicitar correcao de issue, code smell, bug, vulnerabilidade, security hotspot, duplicacao, cobertura ou regra sonar e fornecer ou puder fornecer a mensagem do sonar e a pasta do arquivo ou projeto a ajustar. exigir sempre o problema apontado pelo sonar e o caminho da pasta antes de analisar ou alterar arquivos.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: newproject
  role: arquitetura
---

# Solucao de ajustes Sonar

Executar correcoes de SonarQube/SonarLint com alteracao minima, preservacao funcional, validacao automatizada e evidencias.

## Entradas obrigatorias

Antes de inspecionar ou modificar qualquer arquivo, obter **ambas** as entradas:

1. **Problema apontado pelo Sonar**: texto completo entre `<problema>` e `</problema>`. Solicitar, quando disponivel, chave da regra (por exemplo `java:S2259`), arquivo, linha, severidade, mensagem, fluxo secundario e trecho sinalizado.
2. **Pasta do arquivo/projeto**: caminho entre `<pasta>` e `</pasta>`.

Se qualquer entrada estiver ausente, vazia, generica ou ambigua, parar e solicitar somente o que falta usando:

```text
Informe os dois dados obrigatorios:
<problema>
[cole a mensagem completa do Sonar, incluindo a regra e a linha se disponiveis]
</problema>
<pasta>
[caminho da pasta do arquivo ou projeto a ajustar]
</pasta>
```

Nao inferir caminho. Nao procurar em outras pastas por suposicao. Nao iniciar ajustes com apenas captura de tela ilegivel ou descricao como "corrigir Sonar".

## Fluxo obrigatorio

1. **Validar entradas**
   - Confirmar que a pasta existe, e diretorio e pode ser lida.
   - Normalizar o caminho sem sair da pasta autorizada.
   - Extrair regra, linguagem, arquivo, linha, severidade e mensagem do problema, sem inventar campos ausentes.
   - Se a mensagem apontar um arquivo fora da pasta, solicitar autorizacao explicita antes de acessa-lo.

2. **Descobrir o contexto minimo**
   - Executar `python scripts/scan_context.py --path "<pasta>"` quando houver acesso ao sistema de arquivos.
   - Identificar linguagem, gerenciador de build, testes, formatador, linter e configuracao Sonar.
   - Ler primeiro o arquivo e a regiao indicados. Expandir para chamadores, testes e configuracoes apenas se necessario para provar a correcao.
   - Respeitar `references/analysis-and-fix.md`.

3. **Diagnosticar antes de editar**
   - Explicar a causa raiz em uma frase objetiva.
   - Confirmar se o alerta e verdadeiro positivo, falso positivo ou requer contexto adicional.
   - Rastrear fluxo de dados e controle para bugs, vulnerabilidades e hotspots.
   - Consultar documentacao oficial da regra somente quando a mensagem local nao for suficiente ou a semantica depender da versao.
   - Nao suprimir regra como primeira opcao.

4. **Planejar alteracao minima**
   - Definir arquivos e linhas a alterar.
   - Preservar API publica, contratos, comportamento, tratamento de erro e compatibilidade, salvo necessidade comprovada.
   - Evitar refatoracao oportunista, renomeacoes amplas, reformatacao global e mudancas sem relacao com a issue.
   - Para risco de seguranca, preferir validacao positiva, APIs parametrizadas, encoding contextual, limites explicitos e bibliotecas mantidas.

5. **Aplicar a correcao**
   - Editar somente dentro da pasta autorizada.
   - Preservar estilo, charset, terminadores de linha e convencoes existentes.
   - Adicionar ou atualizar teste de regressao quando a mudanca alterar logica observavel.
   - Nao inserir `NOSONAR`, `@SuppressWarnings`, exclusao de arquivo/regra ou reducao de quality gate sem justificativa tecnica e autorizacao explicita.
   - Nao expor segredos, tokens, dados pessoais ou conteudo de arquivos sensiveis no relatorio.

6. **Validar em camadas**
   - Validar sintaxe/compilacao.
   - Executar testes diretamente relacionados e depois a suite viavel.
   - Executar formatador/linter somente no escopo tocado, se configurado.
   - Reexecutar SonarLint/SonarScanner ou comando equivalente quando disponivel.
   - Se a verificacao Sonar depender de servidor, credenciais ou CI indisponiveis, nao declarar a issue resolvida no servidor. Registrar a validacao local e o comando exato para confirmacao no pipeline.
   - Seguir a matriz de `references/validation-matrix.md`.

7. **Revisar o diff**
   - Confirmar que cada linha alterada contribui para a correcao.
   - Verificar regressao, concorrencia, nullability, recursos, excecoes, logs, desempenho, autorizacao e compatibilidade.
   - Remover arquivos temporarios e artefatos de teste nao solicitados.

8. **Entregar evidencias**
   - Usar o formato de `references/report-template.md`.
   - Informar arquivos alterados, causa raiz, solucao, testes executados, resultados e pendencias.
   - Incluir diff ou trechos antes/depois apenas quando forem pequenos e nao sensiveis.
   - Distinguir claramente: `validado`, `nao executado` e `requer validacao no pipeline`.

## Decisoes condicionais

- **Regra e linha ausentes**: localizar a ocorrencia pela mensagem e pelo trecho; se houver multiplas candidatas, pedir o arquivo/linha.
- **Falso positivo comprovado**: apresentar evidencia tecnica e preferir marcacao do hotspot no Sonar ou configuracao estreita; solicitar autorizacao antes de suprimir.
- **Correcao exige mudanca de contrato**: parar, explicar impacto e solicitar aprovacao.
- **Testes ja falham antes da mudanca**: registrar baseline, aplicar a correcao e separar falhas preexistentes das novas.
- **Repositorio com alteracoes nao relacionadas**: nao sobrescrever, reverter, formatar nem incluir essas alteracoes.
- **Pasta inexistente ou inacessivel**: informar o erro e solicitar caminho valido.
- **Mais de uma issue**: tratar uma por vez ou agrupar apenas quando compartilham a mesma causa raiz; relatar cada regra separadamente.

## Criterios de conclusao

Considerar o trabalho concluido somente quando:

- a causa raiz estiver identificada;
- a alteracao minima estiver aplicada dentro da pasta autorizada;
- compilacao ou verificacao sintatica relevante tiver passado;
- testes relacionados tiverem passado, ou a impossibilidade estiver documentada;
- a regra tiver sido reavaliada localmente ou marcada para confirmacao no pipeline;
- o diff tiver sido revisado;
- o relatorio final contiver evidencias e pendencias sem afirmar sucesso nao verificado.
