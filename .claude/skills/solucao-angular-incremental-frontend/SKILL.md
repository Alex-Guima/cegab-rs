---
name: solucao-angular-incremental-frontend
description: Implementa uma funcionalidade incremental (tela, consulta, formulário, fluxo de usuário ou integração com API) em uma aplicação Angular existente, como o XPTO-frontend, sem criar um novo workspace. Antes de editar, lê as especificações e a arquitetura real do projeto. Quando houver integração, solicita o caminho do backend ou da classe Resource/Controller e confirma o contrato da API. Pode usar um HTML de referência e pergunta sobre perfis de acesso e item de menu. Entrega componente, serviço, modelos, rotas, navegação, traduções e testes com cobertura de linhas e branches. Reutiliza os componentes e os padrões visuais existentes, preserva as políticas de acesso já definidas e aplica as regras corporativas de ESLint e Sonar. Registra todo o histórico da execução na pasta plano e valida o resultado por build, lint, testes, cobertura, execução local e health check. Deve ser utilizada quando o usuário solicitar a adição ou evolução de uma funcionalidade em um frontend Angular existente.
argument-hint: 'Descreva a funcionalidade e critérios de aceite; para integrações com API, informe o path do projeto backend ou da classe resource/controller'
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

# Implementação Incremental de Funcionalidade Angular

Esta skill implementa uma funcionalidade completa em um frontend Angular já existente. No XPTO-frontend, usa `consultar-contrato` como referência visual e de reutilização dos blocos compartilhados, `historicos-boleto` como referência para o par módulo/roteamento da página e `extrato-mensal` como referência de formulário/consulta tipada. A fonte de verdade é sempre o código e as especificações atuais do projeto-alvo. Não cria um novo workspace e não replica regras de negócio de outra funcionalidade quando não forem aplicáveis.

## Registro obrigatório no plano

Regra obrigatória em toda execução desta skill, anterior a qualquer outra etapa (inclusive a descoberta):

1. Verificar se existe a pasta `plano` na raiz do workspace (ex.: Windows `C:\desenv\frontend\angular\legado\XPTO-frontend\plano`; macOS `/Users/<usuario>/desenv/frontend/angular/legado/XPTO-frontend/plano`; Linux `/home/<usuario>/desenv/frontend/angular/legado/XPTO-frontend/plano`). Se não existir, criá-la **sempre**, antes de qualquer pergunta, análise ou alteração.

   Comando para criar a pasta conforme o sistema operacional. Nenhum deles falha se a pasta já existir:

   ```text
   Windows (PowerShell):     New-Item -ItemType Directory -Force -Path '<raiz-do-workspace>\plano' | Out-Null
   Windows (cmd):            if not exist "<raiz-do-workspace>\plano" mkdir "<raiz-do-workspace>\plano"
   macOS e Linux (bash/zsh): mkdir -p '<raiz-do-workspace>/plano'
   ```
2. Criar um arquivo por execução: `plano/AAAA-MM-DD-HHmm-<nome-da-skill>.md`. Continuações da mesma execução acrescentam ao mesmo arquivo; novas execuções geram novo arquivo. Nunca apagar nem sobrescrever registros existentes.
3. Registrar **todas** as perguntas feitas ao usuário e **todas** as respostas recebidas, na íntegra e em ordem cronológica, incluindo opções oferecidas, confirmações e respostas livres (por exemplo, path do backend e contrato da API). Registrar cada pergunta antes de enviá-la e cada resposta antes de usá-la.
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

## Quando utilizar

Use ao adicionar uma tela, consulta, fluxo de usuário, formulário, integração frontend/API ou outra funcionalidade a um projeto Angular existente. Antes de editar, leia as especificações do usuário e os documentos de requisitos disponíveis no repositório.

## 1. Descoberta e especificação — antes de editar

1. Confirme o workspace Angular correto. Inspecione `package.json`, `angular.json`, rotas, módulo raiz, estrutura de `src/app`, feature semelhante mais próxima, serviços/modelos usados, ambiente, configuração de testes e navegação.
2. Determine se a funcionalidade consome ou altera APIs. Se sim, obtenha obrigatoriamente do usuário o path absoluto do projeto backend ou da classe `Resource`/`Controller` relevante antes de implementar a integração. Se o path não foi informado, pergunte por ele antes de codificar; use como exemplo de formato `C:\desenv\backend\java\XPTO-micro\src\main\java\br\com\imac\XPTO\api\resource\AnaliseCurricularResource.java`. Esse caminho é apenas exemplo: nunca o trate como path do projeto atual sem confirmação. Para funcionalidades sem integração com API, não solicite path do backend.
3. Inspecione o código backend indicado como fonte de verdade do contrato: resource/controller e, quando necessário, serviços/use cases, DTOs/models, testes e especificação OpenAPI. Identifique rota, método HTTP, parâmetros/body, formatos de sucesso/erro, autenticação e regras relevantes. Se o path não existir ou não estiver acessível, peça ao usuário um path válido ou o contrato OpenAPI equivalente; não invente contrato. Se o recurso não possuir OpenAPI nem tipos de resposta identificáveis, pergunte ao usuário pelo formato de sucesso e de erro antes de implementar o serviço.
4. Procure especificações fornecidas no pedido e artefatos existentes relevantes (por exemplo, `README.md`, documentação de funcionalidade, histórias, critérios de aceite, OpenAPI ou contratos de API). Leia os arquivos relevantes integralmente antes de propor comportamento.
5. Extraia requisitos existentes e identifique o que está definido e o que falta:
   - objetivo da funcionalidade, usuário/permissão e caminho de navegação;
   - campos, formatos, validação e regras de negócio;
   - ações disponíveis e resultado esperado;
   - endpoint, método HTTP, parâmetros/body, envelope e tipos de sucesso/erro;
   - estados loading, vazio, sucesso, validação e falha;
   - acessibilidade, responsividade, idioma e critérios de aceite.
6. Se faltarem dados que mudem comportamento, integração, acesso ou critério de aceite, pergunte ao usuário antes de codificar. Agrupe perguntas objetivas em uma única interação, se possível. Não invente endpoint, payload, regra de negócio, perfil de acesso nem comportamento para lacunas importantes. Se a ferramenta de perguntas estiver disponível, use-a; caso contrário, pergunte diretamente no chat. Para perfis não informados após a pergunta, aplique a exceção descrita abaixo: prossiga com a linha de `roles` comentada e registre a autorização por perfis como pendente.
   - Quando for necessário solicitar a definição da funcionalidade, faça duas perguntas, nesta ordem:
     1. Formule a primeira pergunta exatamente assim: “Qual é o nome da funcionalidade incremental a ser implementada, bem como seu objetivo, os usuários e perfis envolvidos?”
     2. Em seguida, formule a segunda pergunta exatamente assim: “Você tem o HTML da funcionalidade?”
        - Se a resposta for sim, pergunte exatamente assim: “Então informe o caminho absoluto do HTML.” Leia o HTML integralmente e use-o como fonte do fluxo de navegação, dos campos, das ações e da estrutura visual da tela; se o caminho não existir ou não estiver acessível, informe a falha e peça um caminho válido. Pergunte sobre critérios de aceite ou regras que o HTML não permita deduzir somente se forem lacunas importantes.
        - Se a resposta for não, pergunte exatamente assim: “Então informe o fluxo de navegação, os campos necessários, as ações disponíveis e os respectivos critérios de aceite.”
   - Quando for necessário identificar a necessidade de integração, formule a pergunta exatamente assim: “Informe se a funcionalidade consome ou realiza alterações em uma API. Em caso afirmativo, forneça o caminho absoluto do backend ou da classe Resource/Controller responsável pela implementação. Caso contrário, responda “não”.”
   - Quando o pedido não indicar se a funcionalidade terá acesso pelo menu, pergunte, de forma opcional (sem bloquear a implementação), exatamente assim: “A funcionalidade deve ser acessível por um item de menu? Em caso afirmativo, informe a posição desejada no menu (por exemplo, após qual item existente).” Use o nome da funcionalidade como rótulo do item, sem perguntar ao usuário. Gere os textos em pt/en/es por conta própria, a partir do nome da funcionalidade, sem perguntar ao usuário. Se o usuário responder que sim sem indicar a posição, adicione o item ao final do menu; se não responder ou responder “não”, não crie item de menu.
   - **Perfis autorizados por funcionalidade/rota:** se não estiverem explicitamente definidos no pedido, nas especificações confirmadas ou na política já existente da própria rota, pergunte exatamente assim para cada funcionalidade: “Quais perfis devem compor `data.roles` nas rotas desta funcionalidade? (deixe em branco se ainda não estiverem definidos)”. Não considere a existência de perfis em `PerfilEnum` como autorização para incluí-los todos em uma rota. Se o usuário não informar os perfis, não bloqueie a implementação por essa ausência: nas rotas novas da funcionalidade sem política definida, gere em `data` a linha `//roles: [PerfilEnum.PXPT0001, PerfilEnum.PXPT0002, PerfilEnum.PXPT0003, PerfilEnum.PXPT0004, PerfilEnum.PXPT0005]`, comentada e apenas como referência, conforme a seção 4. Nunca copie automaticamente perfis de outra funcionalidade/projeto nem substitua uma política de acesso existente pelo comentário.
   - Ao precisar esclarecer **quais regras de negócio devem ser aplicadas**, formule a pergunta exatamente assim: “Forneça o caminho absoluto do diretório no qual estão armazenadas as especificações da funcionalidade, de modo a permitir a análise dos artefatos disponíveis e a identificação das regras de negócio associadas.” Leia os artefatos disponíveis nesse diretório antes de formular dúvidas adicionais; se o diretório não existir, não estiver acessível ou não contiver a informação necessária, explique objetivamente a lacuna e solicite o esclarecimento correspondente.
7. Se a especificação estiver suficiente, resuma brevemente o comportamento e o escopo a implementar e prossiga. Mantenha explícitas as suposições não críticas; não interrompa por preferências visuais menores quando o design system existente definir o padrão.

## 2. Padrões observados no XPTO-frontend

A referência possui Angular 16 e TypeScript 5.1; as features existentes exemplificam estes elementos:

- `src/app/features/extrato-mensal/`: página Angular com TypeScript, template HTML, SCSS e teste `*.spec.ts`.
- Componente standalone com `ChangeDetectionStrategy.OnPush`, `inject()`, Reactive Forms e signals para estado/derivações. Use esse padrão se compatível com a versão instalada e com a convenção ativa; não converta o projeto inteiro nem misture padrões sem necessidade.
- Nas features `consultar-contrato`, `extrato-mensal` e `historicos-boleto`, mantenha a estrutura uniforme com `*-page.component.ts`, `.html`, `.scss`, `.spec.ts`, `*-page-routing.module.ts` e `*-page.module.ts`. Os nomes atuais são `ConsultarContratoPageRoutingModule`/`ConsultarContratoPageModule`, `ExtratoMensalRoutingModule`/`ExtratoMensalPageModule` e `HistoricosBoletoPageRoutingModule`/`HistoricosBoletoPageModule`; confirme os símbolos reais antes de editar.
- Os componentes de página dessas features são standalone. Quando criar/ajustar o `*-page.module.ts`, importe o componente standalone em `imports` (não em `declarations`), junto de `SharedModule` e do routing module da feature, seguindo os módulos existentes. Preserve a estratégia de roteamento realmente ativa: se `AppRoutingModule` já registra a rota diretamente, não importe também uma rota `forChild` equivalente sem consolidar a estratégia, para evitar rotas duplicadas ou comportamentos divergentes.
- `src/app/shared/components/global-portal-sections/` fornece o standalone `GlobalPortalSectionsComponent`, com os blocos comuns de acesso rápido, números e dúvidas. Reutilize-o quando esses blocos forem necessários; não replique a marcação nem o estado/handlers dos blocos nas páginas consumidoras. Importe o componente no `imports` do componente standalone da página.
- Nas três consultas do XPTO, os blocos globais aparecem enquanto não há resultado preenchido e são ocultados quando a consulta retorna registros: use o estado real da feature (por exemplo, `*ngIf="!resultado()"` ou `*ngIf="quantidade() === 0"`). Respostas vazias/sem dados e falhas, sem resultado renderizado, mantêm os blocos visíveis. Não use apenas o estado de carregamento ou a existência de mensagem para decidir essa visibilidade.
- `consultar-contrato` é a referência visual das páginas de consulta: container centralizado (`max-width: 1400px`), skip link, breadcrumb, título/descrição compactos, navegação interna, painel de consulta, avisos de sucesso/erro, estados acessíveis e layout responsivo. Use o SCSS local dessa feature como referência para manter hierarquia, cores, espaçamentos e responsividade, adaptando nomes e conteúdo sem copiar regras de negócio específicas.
- `src/app/shared/services/extrato-mensal.service.ts`: chamada tipada via `HttpClient`, `HttpParams`, `Observable` e endpoint derivado de `environment.endpoint`.
- `src/app/models/extrato-mensal.model.ts` e `api-response.model.ts`: modelos tipados para filtros, resposta e erro.
- Rota protegida e componente conectado ao `ContentLayoutComponent` em `src/app/app-routing.module.ts`; existe também um routing module da feature. Verifique qual registro é efetivamente usado antes de escolher uma única estratégia e evite registrar rotas duplicadas.
- `src/app/core/components/header/header.component.*` e `TranslationService`: links de menu e dicionário tipado com textos pt/en/es. Altere navegação e traduções apenas se o requisito incluir acesso pelo menu/interface multilíngue; quando adicionar strings ao dicionário existente, atualize o tipo e todos os idiomas.
- Testes Karma/Jasmine em arquivos `*.spec.ts`, com dependências providas via `TestBed` e serviços simulados com spies/Observable. Amplie o padrão local para cobrir critérios e estados da funcionalidade nova.
- `src/styles.scss` contém variáveis globais de tema e espaçamento. Prefira estilos locais na feature e tokens existentes; evite redefinir globalmente estilos de outras páginas.

Esses são achados da referência, não regras universais. Confirme arquivos, padrões, versões e roteamento reais no momento da execução; siga o projeto aberto e as especificações atuais. Não assuma que funcionalidades/configurações mencionadas em documentos estão implementadas até conferi-las no código.

## 3. Desenho da mudança

Antes de editar, trace a feature de ponta a ponta e determine os arquivos necessários. Para um fluxo típico de consulta, considere, somente quando exigidos:

- pasta `src/app/features/<feature>/`: componente/página, HTML, SCSS e specs;
- quando o padrão do projeto exigir paridade estrutural por feature, `*-page-routing.module.ts` e `*-page.module.ts`, alinhados ao padrão existente; a página standalone é importada pelo módulo, nunca declarada;
- `src/app/models/`: interfaces/tipos de request, response e erro;
- `src/app/shared/services/` ou o diretório de serviços definido pelo projeto: serviço HTTP dedicado;
- rota da aplicação/feature com layout e guard apropriados;
- navegação/menu e traduções, se a funcionalidade precisar ser descoberta por esses pontos;
- módulos, providers, imports, ambientes ou configuração de proxy somente se a implementação realmente os exigir;
- documentação existente, quando especificações/uso forem parte da convenção do repositório.

Mantenha a mudança localizada e integrada. Não altere serviços, estilos, rotas ou padrões sem relação com o requisito. Não faça refatorações oportunistas nem adicione dependências sem necessidade demonstrada. Se o workspace já tiver alterações não relacionadas, preserve-as e limite a edição aos arquivos necessários.

## 4. Implementação da feature

### Interface e estado

- Construa uma página coesa na pasta da feature, separando lógica TypeScript, template e SCSS conforme o padrão existente.
- Antes de criar conteúdo recorrente em páginas, procure componentes shared já existentes. Para os blocos globais do portal XPTO, reutilize `GlobalPortalSectionsComponent`, retire duplicações da página consumidora e preserve apenas uma instância renderizada por tela.
- Em páginas de consulta com esses blocos, mostre-os sem resultado e esconda-os somente quando os dados de sucesso estiverem de fato disponíveis; mantenha-os em respostas vazias e em falhas. Use o sinal/estado de resultado da própria feature e cubra os estados na spec.
- Para páginas de consulta XPTO, aplique a hierarquia visual de `consultar-contrato` (container, breadcrumb, skip link, navegação por seções, painel de consulta, avisos, botões e breakpoints). Preserve o comportamento do formulário, contrato, paginação, tabelas e ações próprias da feature durante o alinhamento visual.
- Use Reactive Forms para formulários com validações/regras e mostre erros junto aos campos, associados semanticamente; marque os campos como tocados no submit inválido.
- Represente carregamento, resultado, ausência de dados e falha de forma distinta e acessível (`role="status"`/`role="alert"` quando pertinente). Desabilite ações incompatíveis durante carregamento e ofereça limpar/cancelar apenas se previsto.
- Mantenha cálculo/regra de negócio fora do template quando ficar complexo. Trate dados da API com tipos explícitos, sem `any` injustificado.
- Preserve responsividade, semântica HTML, navegação por teclado e componentes/tokens visuais existentes. Não copie identidade ou texto específico do demonstrativo sem requisito.
- **Regra Sonar obrigatória — "Add a description to this table":** toda `<table>` nos templates HTML deve ter, como primeiro filho, um `<caption>` descritivo (ex.: `<table><caption>Lançamentos de créditos do benefício e seus respectivos valores</caption><thead>...`), antes de `<thead>`/`<tbody>`. Quando a descrição não deva aparecer visualmente, mantenha a caption e oculte-a com CSS acessível no SCSS da feature, sem usar `display: none` (que a remove dos leitores de tela): `caption { clip: rect(0 0 0 0); clip-path: inset(50%); height: 1px; overflow: hidden; position: absolute; white-space: nowrap; width: 1px; }`. O texto deve descrever o conteúdo da tabela e não repetir apenas o título da seção. `aria-label` no contêiner ou `role="region"` não substituem a caption. Antes de concluir, confira que nenhuma `<table>` da funcionalidade ficou sem `<caption>`.
- **Regra Sonar obrigatória — "Extract this nested ternary operation into an independent statement":** nunca aninhe operadores ternários em TypeScript, seja como operando de outro ternário ou dentro de um argumento cujo valor já esteja em um ternário externo (ex.: `x == null ? null : Number(y == null || z.length >= 10 ? z : z.padStart(9, '0') + y)`). Use no máximo um ternário por expressão; para lógica com mais de duas saídas, extraia para um método privado com `if`/`return` antecipado (ex.: `private numeroBeneficioParaConsulta(numero, digito): number | null { if (numero == null) { return null; } ... }`) ou para variáveis intermediárias declaradas em instruções independentes. Isso vale também para templates HTML (`*ngIf`, interpolações e bindings): mova a decisão para um método/`computed` do componente. Antes de concluir, revise o código criado/alterado procurando ternários dentro de ternários.
- **Regra Sonar obrigatória — "This assertion is unnecessary since it does not change the type of the expression":** não use asserções de tipo (`as T`, `<T>valor`) nem asserções non-null (`!`) quando a expressão já possuir exatamente esse tipo ou já não puder ser `null`/`undefined`. Exemplos a evitar: `TestBed.inject(ExtratoMensalService) as ExtratoMensalService` (use `TestBed.inject(ExtratoMensalService)`), `this.form.getRawValue() as FiltroConsulta` quando o formulário já é tipado com `FiltroConsulta`, `valor as string` quando `valor` já é `string`, `this.resultado()!` quando o signal não é anulável e `numero!` logo após um `if (numero == null) { return; }`, em que o narrowing já removeu `null`. Mantenha a asserção somente quando ela de fato altera o tipo (por exemplo, `fixture.nativeElement as HTMLElement`, pois `nativeElement` é `any`); prefira tipar a origem (genéricos como `querySelector<HTMLButtonElement>(...)`, `FormGroup` tipado, retornos explícitos) ou usar narrowing por `if`/type guard em vez de forçar o tipo. Vale para componentes, serviços, modelos e `*.spec.ts`. Antes de concluir, revise o TypeScript criado/alterado procurando ` as ` e `!` pós-fixado e remova as asserções que não alterem o tipo inferido (o hover/diagnóstico do editor mostra o tipo da expressão sem a asserção).
- **Regra Sonar obrigatória — "Unexpected duplicate selector" (ex.: `.page-heading`, `.page-heading h1`, `.page-heading p`):** a regra vale para o seletor completo, inclusive descendentes (`.page-heading h1`) e pseudo-classes: cada um deve aparecer uma única vez por arquivo. Em cada arquivo `.scss`/`.css` criado ou alterado, declare cada seletor uma única vez. O caso típico de falha é o SCSS de página com um bloco-base no topo (`.page-heading { margin-bottom: ... }`, `.page-heading h1 { ... }`) e outro bloco de layout específico mais abaixo, ou posterior à cópia de outra feature, repetindo `.page-heading`, `.page-heading h1`, `.button`, `.field-error`, `.pagination`, `table`, `th` e `th, td`: nunca crie o segundo bloco, e sim complemente o primeiro. Antes de adicionar uma regra, procure no mesmo arquivo se o seletor já existe (inclusive ao copiar blocos de outra feature, que costuma gerar duplicatas) e acrescente/ajuste as propriedades no bloco existente. Se houver duas definições do mesmo seletor, una-as em um único bloco preservando o resultado efetivo da cascata (valores do bloco posterior prevalecem sobre os do anterior; mantenha propriedades não conflitantes de ambos e considere a especificidade, por exemplo `.x p` versus `.x p:last-child`). Seletores iguais dentro de `@media` diferentes são permitidos. Antes de concluir, revise cada SCSS da funcionalidade procurando seletores repetidos, inclusive descendentes do mesmo bloco (`.page-heading`, `.page-heading h1`, `.page-heading p`), que o Sonar aponta cada um separadamente com "first used at line N". Verificação sugerida em PowerShell, que deve retornar vazio: `[regex]::Matches((Get-Content <arquivo.scss> -Raw), '(?m)^([^\s@}][^{]*)\{') | ForEach-Object { ($_.Groups[1].Value -replace '\s+',' ').Trim() } | Group-Object | Where-Object Count -gt 1`. Isso inclui classes-base de uso geral (`.button`, `.button:disabled`, `.button--secondary`, `.label`, `.value`, `.dados-grid`, `.resumo-grid`, `.table-wrapper`, `table`, `th`, `td`, `.number`): quando uma segunda definição sobrescrever a primeira por inteiro, mantenha só a definitiva; quando as duas tiverem propriedades diferentes, una-as em um único bloco (ex.: `.button` com `background`, `color` e `transition` do bloco antigo mais `cursor`, `font` e `padding` do bloco novo), posicionado antes das variações (`--primary`, `--secondary`) para não alterar a cascata. Remova também blocos legados sem uso nos templates em vez de mantê-los ao lado dos novos.

### Serviço e contrato

- Centralize comunicação HTTP num serviço Angular; injete dependências conforme convenção atual. Construa URLs com a configuração de ambiente já usada pelo projeto, nunca espalhe base URL pela UI.
- Implemente exatamente o contrato confirmado: método, rota, query params/body, tipos, envelope, transformação e tratamento de erros. Não presuma envelope `ApiResponse<T>` para APIs que não o utilizam.
- Normalize apenas valores definidos pela especificação. Não envie parâmetros artificiais vazios nem converta formatos sem validar o contrato.
- Respeite interceptors, autenticação e tratamento global existentes; não duplique lógica de token ou logs.

### Rota, permissão e descoberta

- Registre a rota uma única vez, seguindo a convenção efetivamente utilizada. Reaproveite layout/guard de autenticação e verificação de perfil/roles existente quando exigidos.
- **Metadado `data.roles` nos arquivos de rotas da funcionalidade (`*routing.module.ts` ou configuração equivalente):**
   - **Perfis informados e autorização por roles confirmada:** gere `roles: [...]` ativo somente com os membros de `PerfilEnum` explicitamente autorizados para a rota. Não inclua todos os membros do enum automaticamente nem replique listas de outra funcionalidade/projeto. Reutilize o enum e o mapeamento de perfis do projeto; adicione membros somente quando exigidos pelos perfis confirmados, sem substituir os existentes.
   - **Perfis não informados:** nas rotas novas da funcionalidade sem política definida, dentro de `data`, gere exatamente a linha comentada abaixo, mesmo que o usuário tenha confirmado o uso de autorização por roles em geral. Não troque `PXPT` pela sigla da referência ou do projeto, não remova o comentário e não gere `roles: []` como substituto. Os nomes dessa linha são placeholders, não perfis autorizados nem membros a adicionar ao enum existente.

      ```typescript
      //roles: [PerfilEnum.PXPT0001, PerfilEnum.PXPT0002, PerfilEnum.PXPT0003, PerfilEnum.PXPT0004, PerfilEnum.PXPT0005]
      ```

   - Se `PerfilEnum` aparecer apenas no comentário, não adicione um import ativo sem uso. Adicione o import quando o enum for efetivamente utilizado em código executável.
   - A linha comentada não implementa autorização por perfis. Registre a definição dos perfis como pendência e informe que a restrição por roles não está ativa nessa rota; não desative guardas de autenticação existentes ou confirmadas nem apresente a rota como protegida por roles. Não altere a política do guard para contornar a ausência de perfis; se ela impedir o acesso, registre essa limitação até a definição dos perfis.
   - Preserve políticas de acesso já definidas na própria rota ou herdadas de uma rota pai; não remova, comente nem amplie essas restrições sem solicitação explícita. A linha de exemplo não substitui nem modifica uma política herdada: identifique e informe a proteção efetivamente aplicada.
- Não deixe a página protegida apenas por esconder o link do menu. Restrições de autorização devem seguir os guards/roles da aplicação.
- Adicione item de menu, breadcrumb, página inicial ou traduções apenas conforme os critérios de aceite ou a resposta à pergunta opcional sobre menu (seção 1). Ao adicionar item de menu, use o nome da funcionalidade como rótulo, respeite a posição informada e inclua as traduções pt/en/es no dicionário existente. Garanta que destinos e URLs não colidam com rotas existentes.

## 5. Testes obrigatórios

Crie ou amplie specs para validar comportamento observável, incluindo, conforme a feature:

- inicialização e valores/validadores dos formulários;
- submissão inválida sem chamada HTTP e submissão válida com parâmetros/body corretos;
- sucesso com dados e resposta sem dados;
- erro de API, mensagem exibida e encerramento do estado de carregamento;
- ação de limpar/reiniciar, regras de habilitar/desabilitar e cálculos relevantes;
- apresentação e roteamento/permissão quando forem parte do comportamento;
- navegação, strings e acesso semântico essenciais no template, incluindo a presença de `<caption>` em cada `<table>` (regra Sonar "Add a description to this table");
- presença dos blocos globais nas páginas consumidoras antes/depois de resultado, resposta vazia e falha, verificando também que as páginas não renderizem marcação duplicada;
- estrutura de página alinhada ao padrão visual existente e navegação interna/skip link quando fizerem parte do layout.

Simule o serviço HTTP para testes do componente. Para o serviço, use `HttpTestingController` se isso estiver alinhado ao setup presente. Evite depender de API real, SSO ou rede nos testes unitários. Teste critérios de aceite, não implementação interna frágil.

**Regra Sonar obrigatória — "Move this method into \"DaoComPanacheFake\"":** em testes, métodos auxiliares usados exclusivamente para construir, configurar ou operar um fake/mock devem ser declarados dentro da respectiva classe fake/mock. Por exemplo, se `proxy(Class<T>, InvocationHandler)` é usado somente por `DaoComPanacheFake`, declare-o como método `private static` em `DaoComPanacheFake`, em vez de mantê-lo na classe externa do teste. Mova também os helpers cuja única responsabilidade seja atender esse fake, mantendo na classe de teste apenas fixtures e utilitários compartilhados por múltiplos cenários ou doubles. Antes de concluir, revise cada classe fake/mock adicionada ou alterada e garanta que os seus helpers exclusivos não permaneçam no escopo externo, evitando o apontamento do Sonar.

**Regra Sonar obrigatória — "Define a constant instead of duplicating this literal \"...\" 3 times":** não repita um mesmo literal textual três ou mais vezes em uma classe, incluindo classes de teste. Extraia-o para uma constante `private static final` com nome que expresse seu propósito e use a constante em todas as ocorrências. Por exemplo, substitua as repetições de `"executeUpdate"` por `private static final String EXECUTE_UPDATE = "executeUpdate";`, as repetições de `"usuario"` por `private static final String USUARIO = "usuario";` e as repetições de `"PREVIDENCIARIO"` por `private static final String PREVIDENCIARIO = "PREVIDENCIARIO";`. Em testes de DAO, use `USUARIO` em chamadas como `inserir(...)`, `encerrar(...)` e em asserções/lambdas, em vez de repetir `"usuario"` em cada cenário. Em testes de mapeadores, use `PREVIDENCIARIO` nas asserções de classificação, em vez de repetir o literal em cada caso. Não extraia literais que apareçam apenas uma ou duas vezes; antes de concluir, revise o código criado ou alterado procurando strings repetidas três ou mais vezes, inclusive em lambdas, mocks, fixtures e asserções.

**Cobertura obrigatória da funcionalidade:** junto com cada funcionalidade, crie/atualize os `*.spec.ts` para cobrir o código novo e alterado, não apenas o caminho feliz. Inclua cenários para resultados, erros, dados ausentes, limites/validações e os dois lados das decisões condicionais relevantes. Depois execute o script de cobertura do projeto (na referência: `npm run test:coverage`) e examine o relatório LCOV/resumo por arquivo. Busque 100% de cobertura de linhas e branches no código novo/alterado; acrescente testes significativos para toda linha/condição descoberta pelo relatório/Sonar. Não exclua código da análise nem reduza o limiar para ocultar falta de cobertura. Se algum caminho não puder ser exercitado de forma significativa, registre qual e por quê.

**Formatação ESLint obrigatória:** siga a regra `padding-line-between-statements` configurada no projeto em todo código TypeScript, incluindo componentes, serviços e `*.spec.ts`. Mantenha declarações `const`/`let`/`var` consecutivas sem linhas vazias entre elas; coloque uma linha em branco entre o bloco de declarações e a primeira instrução executável; e sempre deixe uma linha em branco antes de `return`. Nos testes, separe explicitamente o bloco de preparação (mocks e dados) da primeira ação executada, para que o lint não aponte `Expected blank line before this statement`.

## 6. Validação e ciclo local

Após editar código, valide conforme o `package.json` e a configuração do projeto:

1. Execute o build de produção e lint disponível (na referência: `npm run build` e `npm run lint`). Confira também que nenhum SCSS/CSS alterado tem seletores duplicados no mesmo arquivo e que nenhum TypeScript alterado contém asserções de tipo (`as T`/`!`) desnecessárias. O lint precisa terminar sem erros, especialmente sem violações de `padding-line-between-statements`; não deixe esses avisos para o Sonar ou para o pipeline. Para cada rota nova da funcionalidade, confira que `data.roles` ativo contém somente os perfis explicitamente autorizados; sem perfis informados nem política existente definida, confira a presença exata de `//roles: [PerfilEnum.PXPT0001, PerfilEnum.PXPT0002, PerfilEnum.PXPT0003, PerfilEnum.PXPT0004, PerfilEnum.PXPT0005]` dentro de `data`, sem import ativo usado apenas pelo comentário, e registre a autorização por perfis como pendente. Confirme que políticas de acesso existentes, inclusive as herdadas, foram preservadas.
2. Execute testes não interativos, usando script apropriado (na referência: `npm run test:ci`, configurado para Firefox headless). Inspecione resultados e corrija falhas introduzidas pela alteração sem mascarar falhas preexistentes.
3. Execute também o script de cobertura disponível (na referência: `npm run test:coverage`) e inspecione a cobertura do componente/serviço da feature, incluindo branches. Feche as lacunas de cobertura do código novo/alterado com testes antes de concluir; confirme que o relatório LCOV foi gerado no caminho consumido pelo Sonar, quando configurado.
4. Inicie ou reinicie a aplicação no modo local usando o comando existente (na referência: `npm run start-local`, que usa `environment.local.ts`). Evite iniciar outra instância se uma já estiver ativa; não encerre processos alheios sem autorização.
5. Valide o endpoint/rota afetado no navegador e o health check da aplicação quando disponível (a referência oferece rota `/health`). Se a funcionalidade depender de backend ou SSO externo, identifique separadamente o que foi validado e o que está bloqueado por indisponibilidade/configuração externa.
6. Se houver falha de build/teste/cobertura/startup, investigue e corrija as falhas relacionadas à mudança. Não declare validação concluída sem evidência dos comandos/checagens executados. Se um comando não puder rodar por falta de browser, serviço, credencial ou ambiente, informe a limitação objetivamente.

## 7. Entrega

Ao terminar, informe de forma concisa:

- funcionalidade e fluxos implementados;
- arquivos/áreas principais alterados;
- rotas, endpoint/contrato e permissões adicionados, se aplicável;
- testes, build, lint, startup e health check efetivamente validados;
- pendências, suposições ou integrações externas não verificadas.

Considere a funcionalidade concluída apenas quando os requisitos confirmados estão implementados verticalmente (UI, validação, integração, navegação/acesso e testes pertinentes) e a validação local foi realizada ou suas limitações foram registradas.
