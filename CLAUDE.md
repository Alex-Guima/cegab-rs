# Solucao

> Framework de Engenharia Solucao instalado neste projeto.

## Como usar

Use o fluxo adequado no chat:

- `/solucao` — descobrir e documentar um sistema existente
- `/solucao-novo` — criar PRD e specs para um projeto novo
- `/solucao-enviar` — implementar ou evoluir código a partir das specs
- `/solucao-migrar` — planejar a migração de um sistema legado
- `/solucao-documentos` — gerar o mini-site visual da documentação
- `/solucao-agents-help` — consultar o catálogo completo de agentes

## Comportamento ao ativar

Quando o usuário digitar `/solucao` ou a palavra `solucao` sozinha em uma mensagem:

1. Ative o skill `solucao` disponível em `.claude/skills/solucao/SKILL.md`
2. Se não encontrar em `.claude/skills/`, tente `.agents/skills/solucao/SKILL.md`
3. Leia o SKILL.md na íntegra e siga exatamente as instruções do Solucao

## Regra não-negociável

Nunca apague, modifique ou sobrescreva arquivos pré-existentes do projeto legado.
O Solucao escreve apenas em `.solucao/`, `_solucao_sdd/`, `_solucao_documentos/` e `_solucao_forward/`.
