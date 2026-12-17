# Checklist de aceite: ação de botão com redirecionamento

Marque cada item com `[X]` somente com evidência (teste, comando ou verificação manual registrada).

## Entradas
- [ ] [ARQUIVO_ORIGEM], [BOTAO], [DESTINO], [DADOS_TRANSPORTADOS], [PRE_CONDICOES] e [RETORNO] informados e validados no código real
- [ ] Nenhum valor de exemplo foi presumido

## Comportamento
- [ ] Botão desabilitado enquanto as pré-condições não forem atendidas
- [ ] Clique válido redireciona para [DESTINO] com os parâmetros corretos
- [ ] Confirmação cancelada não redireciona
- [ ] Falha da ação prévia não redireciona e exibe a mensagem funcional
- [ ] Duplo clique gera uma única navegação
- [ ] Navegação bloqueada por guard gera feedback ao usuário
- [ ] Botão voltar (aplicação e navegador) se comporta conforme [RETORNO]

## Destino
- [ ] Rota existente reutilizada sem alteração de caminho, ou rota nova registrada no padrão do projeto
- [ ] Guard de autenticação/permissão aplicado no destino quando exigido
- [ ] Parâmetros validados; acesso direto pela URL e F5 tratados sem tela quebrada
- [ ] Fallback implementado quando os dados vierem de state ou service

## Segurança
- [ ] Nenhum dado sensível (CPF e dados pessoais, tokens) na URL
- [ ] Nenhum dado sensível em logs de produção
- [ ] Nenhuma persistência em localStorage/sessionStorage sem requisito
- [ ] Nenhuma navegação interna por `window.location`/`href`

## Acessibilidade
- [ ] Botão operável por teclado, com foco visível
- [ ] Foco movido para a tela de destino após a navegação
- [ ] Estado desabilitado não comunicado apenas por cor

## Qualidade
- [ ] Testes unitários dos 12 cenários obrigatórios criados ou atualizados
- [ ] `test`, `lint` e `build` executados (quando existirem), com evidência
- [ ] Nenhuma biblioteca nova introduzida sem necessidade
