---
name: solucao-implementar-acao-botao-com-redirecionamento
description: >-
  Implementa, em um frontend Angular existente, a ação de um botão que valida pré-condições e redireciona o usuário para uma tela de destino, existente ou criada como esqueleto mínimo, transportando os dados de forma tipada e segura. Altera apenas a navegação entre telas: funcionalidades de negócio no destino cabem a /solucao-frontend-angular-incremental. Antes de editar, solicita e valida a tela de origem, o botão, o destino, os dados a transportar (indicando os sensíveis), as pré-condições e a restauração de estado no retorno. Implementa habilitação condicional, bloqueio de duplo clique, confirmação, ação prévia, tratamento de navegação bloqueada e guard no destino, para que o acesso direto respeite a permissão. A tela de destino trata a ausência dos dados após recarga ou acesso direto. Deve ser utilizada quando o usuário mencionar ação de botão, clique que navega, redirecionamento, abrir detalhe, botões Avançar, Continuar ou Detalhar, ou navegação entre telas.
argument-hint: 'Caminho da tela de origem e texto do botão (ex.: src/app/features/consulta/consulta.component.html, botão "Detalhar")'
user-invocable: true
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: newproject
  stage: botao
---

# Angular: implementar ação de botão com redirecionamento

## Objetivo

Fazer com que um botão de uma tela Angular existente execute uma ação e, quando as pré-condições forem atendidas, redirecione o usuário para uma tela de destino. Os dados necessários devem chegar ao destino de forma tipada, segura e resistente a recarga de página (F5) e a acesso direto pela URL.

Esta skill altera **apenas** a navegação entre telas. Ela não cria funcionalidade de negócio nova na tela de destino. Para isso, use `/solucao-frontend-angular-incremental`. Se a tela de destino ainda não existir, crie apenas o esqueleto mínimo (componente, rota e leitura dos parâmetros) e registre o restante como pendência.

## Entradas obrigatórias

Não assuma valores padrão nem inicie alterações enquanto todas as entradas abaixo não forem informadas e validadas. Pergunte apenas as que estiverem faltando, em uma única mensagem.

| # | Entrada | Pergunta obrigatória |
|---|---|---|
| 1 | **[ARQUIVO_ORIGEM]** | "Informe o caminho do arquivo (HTML ou TS) da tela onde está o botão." |
| 2 | **[BOTAO]** | "Qual é o texto, o `id`, o `data-testid` ou outro identificador do botão? Ele já existe ou precisa ser criado?" |
| 3 | **[DESTINO]** | "Qual é a tela de destino? Informe a rota existente (ex.: `/beneficios/detalhe`) ou o caminho do componente. Se for uma tela nova, informe o nome desejado." |
| 4 | **[DADOS_TRANSPORTADOS]** | "Quais dados a tela de destino precisa receber (ex.: id do registro selecionado, filtros da consulta)? Algum deles é sensível (CPF, dados pessoais)?" |
| 5 | **[PRE_CONDICOES]** | "Em que condições o botão fica habilitado e o redirecionamento acontece (ex.: formulário válido, item selecionado, perfil de acesso, confirmação do usuário, chamada prévia à API)?" |
| 6 | **[RETORNO]** | "Ao voltar da tela de destino, a tela de origem deve restaurar o estado (filtros, resultados, item selecionado)? (S/N)" |

Os exemplos citados nas perguntas são apenas ilustrativos e nunca devem ser presumidos.

Depois das respostas:

1. valide que **[ARQUIVO_ORIGEM]** existe e localize o componente TypeScript, o template, os estilos e os testes relacionados;
2. localize **[BOTAO]** no template; se ele não existir, confirme com o usuário onde inseri-lo;
3. localize **[DESTINO]** na configuração de rotas; se ele não existir, confirme que deve ser criado;
4. se alguma entrada não puder ser validada, informe a limitação e solicite o caminho, o conteúdo ou o contexto correto, sem inventar a estrutura.

## Fluxo obrigatório

### 1. Inspecionar o projeto

Revise, no mínimo:

- `package.json` (versão do Angular, bibliotecas de UI e de testes);
- o modelo de bootstrap: `standalone` (`app.config.ts` / `app.routes.ts`) ou `NgModule` (`*-routing.module.ts`);
- a configuração de rotas onde **[DESTINO]** está ou deverá ficar, incluindo lazy loading (`loadComponent` / `loadChildren`);
- guards e resolvers existentes (`canActivate`, `canMatch`, `resolve`) e o mecanismo de autenticação/permissão (ex.: Keycloak);
- services, facades ou stores de estado já usados para compartilhar dados entre telas;
- o padrão de confirmação já adotado (diálogo, modal corporativo), quando **[PRE_CONDICOES]** exigir confirmação;
- os testes existentes da tela de origem e da tela de destino.

Reutilize os padrões encontrados. Não introduza bibliotecas novas de estado, de modal ou de roteamento.

### 2. Escolher o mecanismo de transporte dos dados

Escolha conforme **[DADOS_TRANSPORTADOS]** e registre a decisão no resumo de entrega:

| Mecanismo | Quando usar | Cuidados |
|---|---|---|
| Parâmetro de rota (`/detalhe/:id`) | Identificador do recurso que define a tela | Não usar para dados sensíveis |
| Query params | Filtros, paginação e estado compartilhável | Não usar para dados sensíveis; validar na leitura |
| `history.state` / `NavigationExtras.state` | Dados transitórios que não devem aparecer na URL | Perde-se no F5; o destino precisa de fallback |
| Service/store de estado existente | Dados sensíveis ou objetos maiores | Limpar o estado após o consumo |

Regras:

- **Nunca** coloque CPF, nome, e-mail, token ou outro dado pessoal/sensível na URL (rota ou query params). URLs ficam em histórico, logs de proxy e ferramentas de monitoramento.
- Prefira transportar **apenas o identificador** e fazer o destino buscar os dados pela API. Quando isso não for possível, use state ou service, com fallback.
- Não persista dados em `localStorage` ou `sessionStorage` sem requisito explícito.

### 3. Implementar a ação do botão

No template da origem:

- use `type="button"` (para não submeter o formulário sem querer), exceto quando o botão for o submit intencional do formulário;
- vincule o estado de habilitação a **[PRE_CONDICOES]** (`[disabled]`) e explique o motivo da desabilitação de forma acessível quando aplicável;
- impeça duplo clique durante a ação (flag de processamento ou `exhaustMap`);
- mantenha o texto do botão explícito; para navegação pura sem ação, avalie se `routerLink` é mais adequado do que `(click)`.

No componente da origem, siga este padrão conceitual, adaptado ao código real:

```typescript
protected processando = false;

protected aoClicarBotao(): void {
  if (this.processando || !this.preCondicoesAtendidas()) {
    return;
  }
  this.processando = true;

  this.confirmarSeNecessario().pipe(
    filter(Boolean),
    switchMap(() => this.acaoPreviaSeNecessaria()),
    finalize(() => (this.processando = false)),
  ).subscribe({
    next: (dados) => this.redirecionar(dados),
    error: (erro) => this.tratarErro(erro),
  });
}

private redirecionar(dados: DadosDestino): void {
  this.router.navigate(['/rota-destino', dados.id], {
    // queryParams ou state conforme a decisão do passo 2
  });
}
```

- Use `Router.navigate` com array de comandos; não monte URLs por concatenação de strings.
- Trate o `Promise<boolean>` de `navigate`: quando a navegação for bloqueada por um guard, informe o usuário em vez de falhar em silêncio.
- Não use `window.location` nem `href` para navegação interna (isso recarrega a aplicação inteira).
- Não crie `subscribe` aninhado; cancele assinaturas pelo padrão do projeto (`takeUntilDestroyed`, `async` pipe, etc.).

### 4. Configurar a rota de destino

- Se **[DESTINO]** já existe, reutilize-o sem alterar o caminho, para não quebrar links existentes.
- Se for novo, registre a rota seguindo o padrão do projeto (lazy loading quando o projeto usar), com `title`, quando o projeto usar títulos por rota.
- Aplique ao destino os mesmos guards de autenticação/permissão da origem, ou os exigidos por **[PRE_CONDICOES]**. Um guard no destino é obrigatório quando a permissão for requisito: esconder ou desabilitar o botão **não** é controle de acesso.

### 5. Ler os dados na tela de destino

- Leia parâmetros por `ActivatedRoute` (`paramMap`/`queryParamMap`) ou por `withComponentInputBinding`, quando o projeto usar esse recurso.
- Valide os parâmetros recebidos (formato, obrigatoriedade). Se forem inválidos ou ausentes, por exemplo no acesso direto pela URL ou após F5 com dados em state, redirecione para a origem ou exiba uma mensagem funcional, nunca uma tela quebrada.
- Quando o dado vier de state ou service, implemente o fallback: busque pela API usando o identificador ou volte para a origem.

### 6. Preservar o estado ao voltar (quando [RETORNO] = S)

- Preserve filtros e resultados por query params (sem dados sensíveis) ou pelo service/store existente.
- Garanta que o botão "Voltar" da aplicação e o botão "voltar" do navegador produzam o mesmo resultado.
- Restaure o item selecionado e a posição de rolagem quando isso for viável no projeto.

### 7. Acessibilidade

- Botão acessível por teclado (`Enter`/`Espaço`) e com foco visível.
- Após a navegação, mova o foco para o título (`h1`) da tela de destino ou para o primeiro elemento relevante.
- Estado desabilitado comunicado por meios além da cor.
- Mensagens de erro e de bloqueio anunciadas (`aria-live`) quando o projeto já seguir esse padrão.

### 8. Testes obrigatórios

Crie ou atualize testes, adaptados ao código real, para:

1. botão desabilitado quando as pré-condições não forem atendidas;
2. botão habilitado quando as pré-condições forem atendidas;
3. clique navegando para **[DESTINO]** com os comandos e os parâmetros corretos (`Router` espionado ou `RouterTestingHarness`);
4. ausência de navegação quando a confirmação for cancelada;
5. ausência de navegação e tratamento correto quando a ação prévia falhar;
6. duplo clique gerando uma única navegação;
7. navegação bloqueada por guard, com feedback ao usuário;
8. destino lendo corretamente os parâmetros e o state;
9. destino com parâmetros ausentes ou inválidos (acesso direto e F5);
10. guard do destino bloqueando usuário sem permissão;
11. restauração do estado ao voltar, quando **[RETORNO]** = S;
12. ausência de dados sensíveis na URL gerada.

### 9. Validação antes da entrega

Execute apenas os scripts que existem no `package.json`, de preferência:

```bash
npm test -- --watch=false
npm run lint
npm run build
```

Registre comandos, códigos de saída e resultados. Não afirme o sucesso de testes que não foram executados. Se houver E2E (Cypress/Playwright), proponha um cenário para o fluxo de navegação.

## Critérios de aceite

Use [references/acceptance-checklist.md](references/acceptance-checklist.md) como checklist final.

## Arquivos de saída

Entregue usando [templates/output-template.md](templates/output-template.md):

1. arquivos Angular completos alterados (origem, destino e rotas);
2. novos arquivos completos (componente de destino, guard ou service, quando criados);
3. testes completos;
4. decisão de transporte de dados, com justificativa;
5. evidências de comandos e resultados;
6. premissas, limitações e pendências.

## Regras de qualidade

- Retorne arquivos completos, não apenas fragmentos ou diffs, salvo pedido contrário.
- Siga a nomenclatura, a estrutura de pastas e o padrão (`standalone` ou `NgModule`) do repositório.
- Não invente imports, tipos, seletores, rotas ou APIs; confirme no código real.
- Confirme a versão do Angular antes de usar recursos específicos (por exemplo, `withComponentInputBinding` exige Angular 16 ou superior; guards funcionais exigem Angular 14.2 ou superior).
- Não altere contratos de services nem caminhos de rotas existentes sem necessidade.
- Corrija os erros de compilação encontrados durante a implementação.
