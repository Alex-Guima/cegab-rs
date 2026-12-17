# solucao-implementar-acao-botao-com-redirecionamento

Skill para implementar, em uma aplicação Angular existente, a ação de um botão que valida pré-condições e redireciona o usuário para outra tela.

Antes de alterar o código, a skill pede a tela de origem, o botão, o destino, os dados a transportar, as pré-condições e a regra de retorno. Ela escolhe o mecanismo de transporte (rota, query params, state ou service) sem expor dados sensíveis na URL, aplica guards no destino, trata F5 e acesso direto, e entrega testes, checklist de aceite e evidências.

- `SKILL.md`: instruções da skill
- `references/acceptance-checklist.md`: checklist final de aceite
- `templates/output-template.md`: formato do relatório de entrega
