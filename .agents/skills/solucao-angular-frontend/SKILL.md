---
name: solucao-angular-frontend
description: Cria a estrutura inicial (scaffold) de uma nova aplicação frontend Angular com base na organização, nas configurações e nas práticas do projeto de referência XPTO-frontend, sem replicar nomes, endpoints, credenciais ou regras de negócio da referência. Coleta obrigatoriamente o nome do projeto, o diretório de destino e a versão do Angular, além das configurações públicas de API e SSO, da primeira funcionalidade, dos perfis de acesso e da DDL, quando houver. Parametriza identificadores, seletor, ambientes e documentação. Implementa a primeira funcionalidade com modelos, serviço, componente, rota, traduções e testes, e aplica as regras corporativas de ESLint, TypeScript e Sonar. Registra todo o histórico da execução na pasta plano e valida o resultado por lint, build, testes com cobertura e health check. Deve ser utilizada quando o usuário solicitar a criação de um novo frontend Angular segundo o padrão corporativo de referência.
argument-hint: 'Nome ou sigla do novo projeto Angular (ex.: XPTO-frontend)'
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

# Scaffold Dinâmico de Frontend Angular (Referência XPTO-frontend)

Esta skill orienta a criação de um novo projeto Angular usando o repositório `XPTO-frontend` como referência de organização, configuração e práticas de desenvolvimento. O resultado deve ser um projeto independente e parametrizado: nunca replique de forma acidental o nome, os endpoints, credenciais, textos de negócio ou configurações exclusivas do XPTO.

## Registro obrigatório no plano

Regra obrigatória em toda execução desta skill, anterior a qualquer outra etapa (inclusive a coleta obrigatória):

1. Verificar se existe a pasta `plano` na raiz do workspace (ex.: Windows `C:\desenv\frontend\angular\legado\XPTO-frontend\plano`; macOS `/Users/<usuario>/desenv/frontend/angular/legado/XPTO-frontend/plano`; Linux `/home/<usuario>/desenv/frontend/angular/legado/XPTO-frontend/plano`). Se não existir, criá-la **sempre**, antes de qualquer pergunta, análise ou alteração. A pasta `plano` não faz parte do projeto gerado e não deve ser copiada para ele.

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

## Quando utilizar

Use esta skill quando o usuário solicitar criar a estrutura/esqueleto de um novo frontend Angular baseado no XPTO-frontend, ou iniciar uma aplicação Angular seguindo a estrutura corporativa de referência.

## 1. Coleta obrigatória antes de criar arquivos

Antes de criar diretórios ou arquivos, verifique os dados fornecidos pelo usuário:

1. **Nome/sigla do projeto** — obrigatório. Se ausente, pergunte: “Qual é o nome ou sigla do novo frontend? (ex.: XPTO-frontend)”. Não comece o scaffold até receber a resposta.
2. **Diretório de destino** — use o caminho que o usuário indicou; se ausente, pergunte onde criar o novo projeto. Não sobrescreva um diretório existente sem confirmação.
3. **Versão do Angular** — se não indicada, proponha a mesma major Angular observada na referência (Angular 16) e confirme se o usuário quer mantê-la ou usar outra versão. Não atualize major nem dependências silenciosamente.
4. **Endpoint da API (`endpoint` dos arquivos `src/environments/environment*.ts`)** — sempre pergunte exatamente assim: “Qual é a URL base da API a ser usada na variável `endpoint` dos arquivos de environment? (deixe em branco se ainda não houver)”. Se o usuário não informar um valor, grave `endpoint: ''` em todos os arquivos de environment criados; nunca reutilize o endpoint da referência nem invente uma URL.
5. **URL do SSO (`sso.url` dos arquivos `src/environments/environment*.ts`)** — sempre pergunte exatamente assim: “Qual é a URL do servidor de SSO a ser usada na variável `sso.url` dos arquivos de environment? (deixe em branco se ainda não houver)”. Se o usuário não informar um valor, grave `url: ''` no objeto `sso` de todos os arquivos de environment criados; nunca reutilize a URL de SSO da referência nem invente uma URL.
6. **Realm do SSO (`sso.realm` dos arquivos `src/environments/environment*.ts`)** — sempre pergunte exatamente assim: “Qual é o realm do SSO a ser usado na variável `sso.realm` dos arquivos de environment? (deixe em branco se ainda não houver)”. Se o usuário não informar um valor, grave `realm: ''` no objeto `sso` de todos os arquivos de environment criados; nunca reutilize o realm da referência nem invente um valor.
7. **Client ID do SSO (`sso.clientId` dos arquivos `src/environments/environment*.ts`)** — sempre pergunte exatamente assim: “Qual é o client ID do SSO a ser usado na variável `sso.clientId` dos arquivos de environment? (deixe em branco se ainda não houver)”. Se o usuário não informar um valor, grave `clientId: ''` no objeto `sso` de todos os arquivos de environment criados; nunca reutilize o client ID da referência nem invente um valor.
8. **Integrações e configurações específicas** — pergunte, se necessárias ao projeto: provedor de SSO, nome exibido, versão inicial e rota de health check. Para SSO, confirme também o modo de inicialização (`check-sso`, login obrigatório ou outro), URL de redirecionamento pós-login/logout, rotas públicas e protegidas, rota de acesso negado, estratégia de autorização por roles e o mapeamento de campos públicos do perfil do usuário. Não solicite nem grave segredos reais; use variáveis/configuração externa e placeholders.
9. **Primeira funcionalidade do projeto** — o novo frontend deve ser criado com pelo menos uma funcionalidade definida. Para coletá-la, formule a pergunta exatamente assim: “Qual é o nome da funcionalidade incremental a ser implementada, bem como seu objetivo, os usuários e perfis envolvidos, o fluxo de navegação, os campos necessários, as ações disponíveis e os respectivos critérios de aceite?” Para identificar a integração necessária, formule a pergunta exatamente assim: “Informe se a funcionalidade consome ou realiza alterações em uma API. Em caso afirmativo, forneça o caminho absoluto do backend ou da classe Resource/Controller responsável pela implementação. Caso contrário, responda “não”.” Se a funcionalidade consumir ou alterar APIs, obtenha também o caminho absoluto do projeto backend ou da classe `Resource`/`Controller` relevante antes de implementar a integração; se não estiver acessível, solicite o contrato OpenAPI equivalente. Ao precisar esclarecer quais regras de negócio devem ser aplicadas, formule a pergunta exatamente assim: “Forneça o caminho absoluto do diretório no qual estão armazenadas as especificações da funcionalidade, de modo a permitir a análise dos artefatos disponíveis e a identificação das regras de negócio associadas.” Leia os artefatos disponíveis nesse diretório antes de formular dúvidas adicionais. Não invente endpoints, payloads, regras de negócio, perfis de acesso ou comportamentos para lacunas importantes.
10. **Item de menu da funcionalidade** — quando o pedido não indicar se a funcionalidade terá acesso pelo menu, pergunte, de forma opcional (sem bloquear o scaffold), exatamente assim: “A funcionalidade deve ser acessível por um item de menu? Em caso afirmativo, informe a posição desejada no menu (por exemplo, após qual item existente).” Use o nome da funcionalidade como rótulo do item, sem perguntar ao usuário. Gere os textos em pt/en/es por conta própria, a partir do nome da funcionalidade, sem perguntar ao usuário. Se o usuário responder que sim sem indicar a posição, adicione o item ao final do menu; se não responder ou responder “não”, não crie item de menu.
11. **Perfis autorizados por funcionalidade/rota** — se não estiverem explicitamente definidos no pedido ou nas especificações confirmadas, pergunte exatamente assim para cada funcionalidade: “Quais perfis devem compor `data.roles` nas rotas desta funcionalidade? (deixe em branco se ainda não estiverem definidos)”. Não considere a existência de perfis em `PerfilEnum` como autorização para incluí-los todos em uma rota. Se o usuário não informar os perfis, não bloqueie o scaffold por essa ausência: gere em `data` a linha `//roles: [PerfilEnum.PXPT0001, PerfilEnum.PXPT0002, PerfilEnum.PXPT0003, PerfilEnum.PXPT0004, PerfilEnum.PXPT0005]`, comentada e apenas como referência, conforme a seção 5. Nunca copie automaticamente os perfis da aplicação de referência.
12. **DDL do banco de dados** — a pergunta é obrigatória, mas a resposta é opcional. Sempre pergunte exatamente assim: “Informe o caminho absoluto completo do arquivo DDL do banco de dados relacionado à funcionalidade (deixe em branco se não houver)”. Se informado, leia a DDL para alinhar modelos, campos, tipos, tamanhos, obrigatoriedade e validações do frontend ao esquema, sem inventar colunas ausentes. Se o usuário não informar, não bloqueie o scaffold: siga com o contrato da API e as especificações confirmadas.

Se o nome já foi fornecido, derive os identificadores e confirme apenas dados necessários que ainda faltem. Não pergunte de novo o que já estiver claro no pedido.

## 2. Inspecione a referência antes de gerar

A referência é o projeto aberto em `XPTO-frontend`. Confirme seu estado atual antes de usá-lo; não considere documentação antiga como fonte mais confiável que a configuração ativa. Na referência analisada, o `package.json` indica Angular `^16.2`, TypeScript `~5.1`, RxJS `~7.8`, Angular Material, Keycloak, ESLint e testes Karma/Jasmine. O `README.md` menciona Angular CLI 11 e Protractor, portanto esse trecho está desatualizado e não deve ser reproduzido como fato técnico.

Use como guia, ajustando conforme a versão e necessidades confirmadas:

- `angular.json`: configurações build, serve, local/production, substituição de environments e lint.
- `package.json`/`package-lock.json`: scripts e dependências compatíveis entre si; preservar lockfile consistente.
- `src/app/app.module.ts` e `app-routing.module.ts`: composição e rotas do aplicativo. A referência usa módulos Angular e também componentes standalone; respeite a arquitetura escolhida e a versão Angular em vez de misturar padrões sem necessidade. Quando SSO fizer parte do escopo, inspecione também a integração do provedor: importação do módulo, inicialização via `APP_INITIALIZER`, interceptor HTTP bearer, guardas de rota e rota de acesso negado; parametrize essas definições para o destino.
- `src/app/core`: infraestrutura compartilhada, autenticação/SSO, guardas, layout, header, componentes e serviços globais. Quando SSO fizer parte do escopo, inspecione especificamente `core/auth/sso/auth.service.ts`, `auth.guard.ts`, `keycloak-init.factory.ts`, `user-profile.ts` e seus testes para reproduzir as responsabilidades, não os nomes de negócio ou valores da referência.
- `src/environments/environment*.ts`: inspecione o objeto público de SSO (`url`, `realm` e `clientId` na referência) e mantenha apenas placeholders/configurações confirmadas no novo projeto.
- `src/app/features`: funcionalidades de negócio, organizadas em diretórios por funcionalidade e com componentes, estilos, rotas/módulos e testes correspondentes.
- `src/app/modules`: módulos funcionais, como home/logs, quando fizerem sentido para o scaffold.
- `src/app/shared`: componentes, enumerações, modelos e serviços reutilizáveis, além do módulo shared quando aplicável.
- `src/app/models`: contratos e modelos de API/funcionalidade.
- `src/environments`: arquivos por ambiente; valores locais e de produção não devem manter endpoints/realm/client ID XPTO.
- `src/styles.scss`: estilos globais; mantenha variáveis/design tokens coerentes, sem copiar identidade visual ou conteúdo XPTO sem autorização.
- Testes `*.spec.ts`, Karma/Jasmine e configuração em `karma.conf.js`/`tsconfig.spec.json`.
- Todo componente, serviço, guard ou fluxo criado no scaffold deve vir acompanhado de testes de cobertura no respectivo `*.spec.ts`; cubra caminhos de sucesso, erro, dados ausentes, validações/limites e os lados relevantes das condições. Execute o script de cobertura disponível (na referência: `npm run test:coverage`), inspecione o resumo/LCOV por arquivo e busque 100% de cobertura de linhas e branches no código novo. Adicione testes significativos para as linhas/condições descobertas pelo relatório/Sonar; não exclua código nem reduza limiares para esconder lacunas. Se algum ramo não puder ser testado significativamente, documente o motivo.
- `tools/watch-build-restart.ps1`, Dockerfile, configuração do proxy, Nginx, Sonar e pipeline: só incluir quando fizerem sentido no destino e parametrizar portas, rotas e nomes.

A estrutura real pode evoluir. Liste/inspecione arquivos relevantes da referência no momento do uso e não invente componentes ou funcionalidades que não foram verificados.

## 3. Derivação dinâmica de nomes

Derive valores consistentes a partir do nome escolhido e use-os em todos os artefatos que realmente correspondam a identificadores do projeto:

| Conceito | Regra |
|---|---|
| Nome informado / nome exibido | `${PROJECT_NAME}` preservando a forma legível escolhida pelo usuário |
| Nome npm e id Angular | `${PROJECT_SLUG}` em minúsculas, sem espaços, com separadores válidos para npm/Angular |
| Prefixo de seletor Angular | `${SELECTOR_PREFIX}` em minúsculas e válido como prefixo de seletor |
| Título da aplicação | `${APP_TITLE}` conforme solicitado ou derivado de `${PROJECT_NAME}` |
| Diretório do projeto | Diretório de destino acordado com o usuário; não inferir o caminho a partir do slug se já foi informado |
| Versão Angular | `${ANGULAR_VERSION}` conforme escolha confirmada, compatível com TypeScript/Node e dependências |
| Endpoint da API | `${API_BASE_URL}` informado pelo usuário na pergunta do item 4 da seção 1, gravado em `endpoint` de todos os `environment*.ts`; se não informado, usar `''` |
| URL do SSO | `${SSO_URL}` informado pelo usuário na pergunta do item 5 da seção 1, gravado em `sso.url` de todos os `environment*.ts`; se não informado, usar `''` |
| Realm do SSO | `${SSO_REALM}` informado pelo usuário na pergunta do item 6 da seção 1, gravado em `sso.realm` de todos os `environment*.ts`; se não informado, usar `''` |
| Client ID do SSO | `${SSO_CLIENT_ID}` informado pelo usuário na pergunta do item 7 da seção 1, gravado em `sso.clientId` de todos os `environment*.ts`; se não informado, usar `''` |

Valide caracteres e nomes reservados para npm antes de criar o projeto. Não substitua cegamente todas as ocorrências de “XPTO”: referências em requisitos, conteúdo, URLs ou integrações têm significado próprio. Remova apenas marcações e valores da aplicação de referência, preenchendo-os com os dados definidos para o novo projeto.

## 4. Estrutura inicial de referência

Gere a estrutura enxuta abaixo, adaptando módulos, standalone components, lazy loading e arquivos de configuração ao Angular escolhido. Não crie diretórios vazios só para imitar a árvore:

```text
${PROJECT_SLUG}/
├── .github/
│   └── skills/ (opcional, apenas se solicitado para o novo projeto)
├── public/ (se suportado/usado pela versão escolhida)
├── src/
│   ├── app/
│   │   ├── core/
│   │   │   ├── auth/ (somente se SSO/autenticação fizer parte dos requisitos)
│   │   │   │   └── sso/
│   │   │   │       ├── auth.service.ts / auth.service.spec.ts
│   │   │   │       ├── auth.guard.ts / auth.guard.spec.ts
│   │   │   │       ├── keycloak-init.factory.ts / keycloak-init.factory.spec.ts
│   │   │   │       └── user-profile.ts
│   │   │   ├── components/
│   │   │   │   ├── content-layout/ (layout base com header e área de conteúdo)
│   │   │   │   ├── header/ (cabeçalho e menu de navegação)
│   │   │   │   ├── home/ (página inicial)
│   │   │   │   ├── acesso-negado/ (somente se houver autorização por roles)
│   │   │   │   └── health-check/ (somente se a rota /health for requerida)
│   │   │   └── services/ (serviços globais: tradução pt/en/es, mensagens, header)
│   │   ├── features/
│   │   │   └── <feature>/ (componentes, HTML/SCSS, rotas e testes da feature)
│   │   ├── modules/ (módulos funcionais quando a arquitetura exigir)
│   │   ├── models/ (contratos e modelos da aplicação; local único, sem duplicar em shared/model)
│   │   ├── shared/ (componentes, enums, modelos e serviços reutilizáveis)
│   │   │   └── enum/
│   │   │       └── perfil.enum.ts (sempre criado; ver seção 5)
│   │   ├── app-routing.module.ts (ou configuração de rotas equivalente)
│   │   ├── app.module.ts (se arquitetura baseada em NgModule)
│   │   └── app.component.*
│   ├── assets/
│   │   └── silent-check-sso.html (somente se o SSO usar silentCheckSsoRedirectUri)
│   ├── environments/
│   │   ├── environment.ts
│   │   ├── environment.local.ts (se existir configuração local)
│   │   └── environment.prod.ts
│   ├── index.html
│   ├── main.ts
│   ├── polyfills.ts (quando exigido pela versão/configuração)
│   ├── styles.scss
│   └── test.ts (entrada dos testes Karma, quando exigido pela versão)
├── .browserslistrc
├── .editorconfig
├── .eslintrc.json
├── .gitignore
├── .npmrc (registro npm corporativo)
├── angular.json
├── package.json
├── package-lock.json
├── tsconfig*.json
├── karma.conf.js (quando Karma estiver selecionado)
├── proxy.conf.json (se necessário para desenvolvimento local)
├── sonar-project.properties (quando houver análise Sonar)
├── Dockerfile / .dockerignore / configuração Nginx (se solicitados)
└── README.md
```

Regras para os arquivos de configuração da raiz e da estrutura:

- **`.eslintrc.json`**: reproduza as regras da referência (incluindo `padding-line-between-statements`), ajustando o prefixo de seletor para `${SELECTOR_PREFIX}`. Sem esse arquivo, o lint exigido na seção 6 não aplica as regras corporativas.
- **`.npmrc`**: copie apenas a configuração do registro npm corporativo; nunca copie tokens, senhas ou `_auth`.
- **`sonar-project.properties`**: parametrize `sonar.projectKey`, `sonar.projectName` e caminhos de fontes/testes para o novo projeto e aponte `sonar.javascript.lcov.reportPaths` para o LCOV gerado pelo script de cobertura.
- **`.gitignore`**: inclua ao menos `node_modules/`, `dist/`, `coverage/`, `.angular/`, `junit/` e `reports/`.
- **`tsconfig*.json`**: o `tsconfig.json` raiz deve declarar `"rootDir": "./src"` em `compilerOptions` quando `tsconfig.app.json`/`tsconfig.spec.json` estenderem a raiz e incluírem arquivos de `src/`. Sem essa opção, versões recentes do TypeScript (TS6) falham o `ng serve`/`ng build` com a mensagem "The common source directory of 'tsconfig.json' is './src'. The 'rootDir' setting must be explicitly set". Caminhos relativos em `extends` são resolvidos a partir do arquivo que os define; mantenha `rootDir` no arquivo raiz para valer para as configurações derivadas.
  - Não use `"baseUrl"`: ele é depreciado no TypeScript 6 e gera o erro "Option 'baseUrl' is deprecated and will stop functioning in TypeScript 7.0". Para imports absolutos a partir de `src/` (ex.: `'src/app/shared/enum/perfil.enum'`), declare `"paths": { "src/*": ["./src/*"] }` no `tsconfig.json` raiz, sem `baseUrl`.
  - Não declare `"downlevelIteration"` com `target` ES2015 ou superior: a opção é redundante e está depreciada no TypeScript 6 ("Option 'downlevelIteration' is deprecated..."). Remova-a.
  - Não use `"moduleResolution": "node"` (alias de `node10`): ele é depreciado no TypeScript 6 ("Option 'moduleResolution=node10' is deprecated..."). Use `"moduleResolution": "bundler"` com `module` `ES2022` (ou `ES2015`+), que é compatível com o Angular CLI e o TypeScript 5.x e 6.x.
  - Não use `"ignoreDeprecations"` como contorno: o valor aceito depende da versão do TypeScript instalada (ex.: `"5.0"` no TS 5.x, `"6.0"` no TS 6), e a opção deixa de funcionar no TS 7.
- **`tslint.json`**: não copie; é legado na referência e o lint é feito pelo ESLint.
- **Modelos**: use somente `src/app/models` para contratos; a referência duplica modelos em `shared/model/dto` e essa duplicação não deve ser reproduzida.
- **Menu e traduções**: o menu fica no `header` e os textos pt/en/es no serviço de tradução em `core/components/services` (ou mecanismo equivalente confirmado); o item de menu e as traduções da funcionalidade devem ser registrados nesses pontos.

A CLI Angular pode produzir arquivos e nomenclaturas diferentes por versão. Prefira `ng new`/Angular CLI compatível e depois aplique a organização necessária, em vez de gerar manualmente configuração de builder incompatível.

## 5. Regras de scaffold e parametrização

- Inicialize `package.json`, projeto em `angular.json`, nome npm e prefixo de seletor com os valores derivados.
- Mantenha nomes e caminhos alinhados em imports, referências de build, rotas, testes e scripts. Não altere caminhos de ambiente sem atualizar `fileReplacements` do `angular.json`.
- Separe responsabilidades: `core` para infraestrutura singleton/global, `features` para domínio, `shared` para elementos reutilizados e `models` para contratos. Não coloque regra de negócio em componentes genéricos.
- **Implementação da primeira funcionalidade (item 9 da seção 1)** — após criar a base do projeto, implemente a funcionalidade coletada seguindo esta ordem:
  1. Leia os artefatos do diretório de especificações informado e, se houver integração, a classe `Resource`/`Controller` ou o contrato OpenAPI. Extraia método HTTP, path, parâmetros, payloads de requisição/resposta, códigos de erro e regras de negócio. Se houver lacuna que impeça a implementação, pergunte antes de prosseguir.
  2. Crie em `src/app/models` as interfaces/tipos do contrato da funcionalidade, com nomes de campos idênticos aos do backend.
  3. Crie o serviço da funcionalidade (em `src/app/features/<feature>/` ou `src/app/shared/services`, conforme a arquitetura adotada) usando `HttpClient` e `environment.endpoint` como URL base; não monte URLs com valores fixos. Trate erros HTTP de forma previsível e sem registrar dados pessoais ou tokens.
  4. Crie o componente da funcionalidade em `src/app/features/<feature>/` (TS, HTML, SCSS e spec) com os campos, validações, ações e fluxo de navegação definidos nos critérios de aceite. Exiba estados de carregamento, vazio e erro; mensagens de negócio devem seguir as especificações.
  5. Registre a rota da funcionalidade (lazy loading quando a arquitetura usar), aplicando a guarda de autenticação somente se o SSO tiver sido confirmado e a autorização por roles somente com os perfis confirmados para essa rota. Siga a pergunta do item 11 da seção 1 e a regra de `data.roles` abaixo; sem perfis informados, inclua a linha de exemplo comentada, nunca uma lista ativa de perfis presumidos.
  6. Inclua os textos da funcionalidade no mecanismo de tradução do projeto, quando existir.
  7. Crie os testes do serviço (com `HttpTestingController`, cobrindo sucesso, erro e parâmetros enviados) e do componente (validações, ações, estados de carregamento/vazio/erro e navegação), buscando 100% de linhas e branches no código da funcionalidade.
  8. Não invente endpoints, campos, regras ou perfis: o que não estiver nas especificações ou no backend deve ser perguntado ao usuário ou registrado como pendência.
- Adicione item de menu para a funcionalidade apenas conforme os critérios de aceite ou a resposta à pergunta opcional sobre menu (seção 1). Ao adicioná-lo, use o nome da funcionalidade como rótulo, respeite a posição informada e inclua as traduções pt/en/es no mecanismo de tradução do projeto, quando existir. Esconder o item de menu não substitui guardas/roles de rota.
- Defina rotas principais e uma rota de health (`/health`) apenas se requerida; qualquer endpoint de health deve ser simples, previsível e coberto por teste. Não confunda health do frontend estático com health da API.
- Se o usuário solicitar autenticação, configure Keycloak ou o provedor confirmado por abstração/configuração de ambiente. Não copie o client ID `cli-web-xpt`, realm/URLs do XPTO, nem segredos. Use callback/SSO apropriado e guarde segredos fora do bundle frontend.
- Para SSO baseado em Keycloak, crie todos os artefatos necessários ao comportamento confirmado: serviço de autenticação, guarda de autenticação/autorização, factory de inicialização, modelo de perfil, testes de serviço/guarda/factory e o registro no módulo ou bootstrap da aplicação. A factory deve ler as configurações públicas de ambiente e inicializar o provedor com o modo de carregamento confirmado. Registre `APP_INITIALIZER` e, quando necessário, o interceptor bearer HTTP sem enviar token para origens não aprovadas.
- O serviço de autenticação deve centralizar `isLoggedIn`, `login`, `logout`, leitura do perfil, obtenção de roles e limpeza de sessão em evento de logout. O modelo de perfil deve conter somente os atributos públicos confirmados para o novo projeto. Não copiar o formato de matrícula, a regex de roles, o nome de relatórios, rotas de fallback ou regras de negócio presentes na referência; defina-os conforme os requisitos do destino.
- **Enum de perfis (`src/app/shared/enum/perfil.enum.ts`)** — crie sempre este arquivo.
  - **Usuário informou as roles:** declare em `PerfilEnum` e em `ProcurarPerfilEnum` exatamente as roles informadas (chave → valor da role), sem usar a sigla `XPT`.
  - **Usuário não informou as roles:** crie o conteúdo padrão abaixo, literalmente com a sigla `XPT` (independentemente do nome do projeto). Este é o único conjunto de perfis que pode ser criado sem confirmação.
  - Em ambos os casos, aplicar o enum como metadado `roles` ativo nas rotas continua dependendo da confirmação da autorização por roles e dos perfis permitidos para cada rota. A linha comentada exigida abaixo é apenas uma referência e não concede acesso.

  ```typescript
  export enum PerfilEnum {
    PXPT0001 = 'XPT_PERFIL01',
    PXPT0002 = 'XPT_PERFIL02',
    PXPT0003 = 'XPT_PERFIL03',
    PXPT0004 = 'XPT_PERFIL04',
    PXPT0005 = 'XPT_PERFIL05'
  }

  export const ProcurarPerfilEnum = new Map<string, string>([
    ['PXPT0001', 'XPT_PERFIL01'],
    ['PXPT0002', 'XPT_PERFIL02'],
    ['PXPT0003', 'XPT_PERFIL03'],
    ['PXPT0004', 'XPT_PERFIL04'],
    ['PXPT0005', 'XPT_PERFIL05'],
  ]);
  ```
- **Metadado `data.roles` nos arquivos de rotas da funcionalidade (`*routing.module.ts` ou configuração equivalente):**
  - **Perfis informados e autorização por roles confirmada:** gere `roles: [...]` ativo somente com os membros de `PerfilEnum` explicitamente autorizados para a rota. Não inclua todos os membros do enum automaticamente nem replique listas de outra funcionalidade/projeto.
  - **Perfis não informados:** dentro de `data`, gere exatamente a linha comentada abaixo, mesmo que o usuário tenha confirmado o uso de autorização por roles em geral. Não troque `PXPT` pela sigla da referência ou do novo projeto, não remova o comentário e não gere `roles: []` como substituto. Os nomes dessa linha são placeholders, não perfis autorizados nem membros a adicionar a um enum personalizado.

    ```typescript
    //roles: [PerfilEnum.PXPT0001, PerfilEnum.PXPT0002, PerfilEnum.PXPT0003, PerfilEnum.PXPT0004, PerfilEnum.PXPT0005]
    ```

  - Se `PerfilEnum` aparecer apenas no comentário, não adicione um import ativo sem uso. Adicione o import quando o enum for efetivamente utilizado em código executável.
  - A linha comentada não implementa autorização por perfis. Registre a definição dos perfis como pendência e informe que a restrição por roles não está ativa nessa rota; não desative guardas de autenticação confirmadas nem apresente a rota como protegida por roles. Não altere a política do guard para contornar a ausência de perfis; se ela impedir o acesso, registre essa limitação até a definição dos perfis.
- As rotas devem aplicar a guarda apenas às páginas protegidas e declarar os metadados de roles ativos somente se o usuário tiver confirmado a autorização por roles e os perfis daquela rota. Sem perfis informados, mantenha apenas o exemplo comentado nas rotas de funcionalidade, conforme a regra acima. Crie e registre uma rota de acesso negado quando ela fizer parte do comportamento confirmado. Preserve rotas de health e callback/checagem de SSO como públicas quando necessário para o provedor funcionar.
- Nunca registre token de acesso, ID token, claims completos, valores de filtros ou dados pessoais em `console.log`, mensagens de erro ou arquivos de configuração. Os testes devem usar mocks de `KeycloakService`/provedor e cobrir inicialização, usuário não autenticado, usuário autenticado, autorização concedida/negada, redirecionamento, falha de login/logout, leitura de perfil e limpeza no logout.
- Ambientes devem declarar apenas configurações públicas necessárias à aplicação, com valores de exemplo não secretos. Não embuta credenciais privadas em aplicações browser-side.
- Configure `proxy.conf.json` somente para desenvolvimento e com o host de destino confirmado. Não propague logs verbosos ou `secure: false` para produção.
- Inclua testes de componentes, serviços, guards e rotas conforme criados. Siga o runner e framework que o Angular/CLI do projeto suporta; não mantenha referências antigas a Protractor se não estiver configurado.
- **Regra Sonar obrigatória — "Add a description to this table":** toda `<table>` nos templates HTML deve ter, como primeiro filho, um `<caption>` descritivo (ex.: `<table><caption>Lançamentos de créditos da conta e seus respectivos valores</caption><thead>...`), antes de `<thead>`/`<tbody>`. Quando a descrição não deva aparecer visualmente, mantenha a caption e oculte-a com CSS acessível, sem usar `display: none` (que a remove dos leitores de tela): `caption { clip: rect(0 0 0 0); clip-path: inset(50%); height: 1px; overflow: hidden; position: absolute; white-space: nowrap; width: 1px; }`. O texto deve descrever o conteúdo da tabela e não repetir apenas o título da seção. `aria-label` no contêiner ou `role="region"` não substituem a caption. Confira que nenhuma `<table>` do scaffold ficou sem `<caption>` antes de concluir.
- **Regra Sonar obrigatória — "Extract this nested ternary operation into an independent statement":** nunca aninhe operadores ternários em TypeScript, seja como operando de outro ternário ou dentro de um argumento cujo valor já esteja em um ternário externo (ex.: `x == null ? null : Number(y == null || z.length >= 10 ? z : z.padStart(9, '0') + y)`). Use no máximo um ternário por expressão; para lógica com mais de duas saídas, extraia para um método privado com `if`/`return` antecipado (ex.: `private numeroBeneficioParaConsulta(numero, digito): number | null { if (numero == null) { return null; } ... }`) ou para variáveis intermediárias declaradas em instruções independentes. Isso vale também para templates HTML (`*ngIf`, interpolações e bindings): mova a decisão para um método/`computed` do componente. Antes de concluir, revise o código criado procurando `? ... ? ` e ternários dentro de ternários.
- **Regra Sonar obrigatória — "Unexpected duplicate selector" (ex.: `.page-heading`, `.page-heading h1`, `.page-heading p`):** a regra vale para o seletor completo, inclusive descendentes (`.page-heading h1`) e pseudo-classes: cada um deve aparecer uma única vez por arquivo. Em cada arquivo `.scss`/`.css` (componentes e estilos globais), declare cada seletor uma única vez. O caso típico de falha é o SCSS de página com um bloco-base no topo (`.page-heading { margin-bottom: ... }`, `.page-heading h1 { ... }`) e outro bloco de layout específico mais abaixo, ou posterior à cópia de outra feature, repetindo `.page-heading`, `.page-heading h1`, `.button`, `.field-error`, `.pagination`, `table`, `th` e `th, td`: nunca crie o segundo bloco, e sim complemente o primeiro. Antes de criar uma regra, procure no mesmo arquivo se o seletor já existe (inclusive ao copiar blocos de outra feature, que costuma gerar duplicatas) e acrescente/ajuste as propriedades no bloco existente. Se houver duas definições do mesmo seletor, una-as em um único bloco preservando o resultado efetivo da cascata (valores do bloco posterior prevalecem sobre os do anterior; mantenha propriedades não conflitantes de ambos e considere a especificidade, por exemplo `.x p` versus `.x p:last-child`). Seletores iguais dentro de `@media` diferentes são permitidos. Ao concluir, revise cada SCSS criado/alterado procurando seletores repetidos, inclusive descendentes do mesmo bloco (`.page-heading`, `.page-heading h1`, `.page-heading p`), que o Sonar aponta cada um separadamente com "first used at line N". Verificação sugerida em PowerShell, que deve retornar vazio: `[regex]::Matches((Get-Content <arquivo.scss> -Raw), '(?m)^([^\s@}][^{]*)\{') | ForEach-Object { ($_.Groups[1].Value -replace '\s+',' ').Trim() } | Group-Object | Where-Object Count -gt 1`. Isso inclui classes-base de uso geral (`.button`, `.button:disabled`, `.button--secondary`, `.label`, `.value`, `.dados-grid`, `.resumo-grid`, `.table-wrapper`, `table`, `th`, `td`, `.number`): quando uma segunda definição sobrescrever a primeira por inteiro, mantenha só a definitiva; quando as duas tiverem propriedades diferentes, una-as em um único bloco (ex.: `.button` com `background`, `color` e `transition` do bloco antigo mais `cursor`, `font` e `padding` do bloco novo), posicionado antes das variações (`--primary`, `--secondary`) para não alterar a cascata. Remova também blocos legados sem uso nos templates em vez de mantê-los ao lado dos novos.
- Em arquivos TypeScript e `*.spec.ts`, siga rigorosamente a regra ESLint `padding-line-between-statements` da configuração do projeto: mantenha declarações `const`/`let`/`var` consecutivas sem linhas vazias entre elas e insira uma linha em branco entre o bloco de declarações e a primeira instrução executável. Insira também uma linha em branco antes de cada `return`. Ao escrever testes, aplique a separação também entre preparação baseada em declarações e a próxima instrução (por exemplo, configuração de mocks/variáveis e chamada do componente); não deixe esses casos para o lint/Sonar encontrar depois.
- Inclua ESLint, Material, Keycloak, Docker, Nginx, Sonar ou scripts PowerShell somente quando necessários e confirme compatibilidade/versionamento. Evite instalar dependências não pedidas.
- O README deve documentar versão efetivamente criada, instalação, comandos, ambientes, proxy, testes e execução; não copiar instruções desatualizadas da referência.
- Se criar script local de build/restart, mantenha-o no contexto do projeto e evite watchers infinitos durante validação automatizada.

## 6. Validação obrigatória

Após criar o scaffold:

1. Verifique os arquivos gerados, nomes derivados, caminhos, configurações de ambiente, rotas, existência de `src/app/shared/enum/perfil.enum.ts` (com as roles informadas ou, na falta delas, o padrão `XPT`), presença de `<caption>` em todas as `<table>` dos templates, ausência de seletores CSS/SCSS duplicados no mesmo arquivo e ausência de valores específicos do XPTO que não tenham sido aprovados. Para cada rota de funcionalidade, confira que `data.roles` ativo contém somente os perfis explicitamente autorizados; sem perfis informados, confira a presença exata de `//roles: [PerfilEnum.PXPT0001, PerfilEnum.PXPT0002, PerfilEnum.PXPT0003, PerfilEnum.PXPT0004, PerfilEnum.PXPT0005]` dentro de `data`, sem import ativo usado apenas pelo comentário, e registre a autorização por perfis como pendente.
2. Instale dependências de forma compatível com o lockfile e execute build de produção, lint e testes disponíveis no `package.json`. Antes do build, valide as configurações TypeScript com `npx tsc -p tsconfig.app.json --noEmit` e `npx tsc -p tsconfig.spec.json --noEmit`; falhas de `rootDir` ou de `files`/`include` devem ser corrigidas nos tsconfig. O lint deve terminar sem erros — em particular, sem ocorrências de `padding-line-between-statements` — antes de considerar a validação concluída.
3. Execute também o script de cobertura disponível (na referência: `npm run test:coverage`), inspecione a cobertura dos arquivos criados e confirme que o relatório LCOV foi gerado no caminho consumido pelo Sonar, quando configurado. Resolva lacunas em linhas/branches do código novo com testes antes de concluir.
4. Corrija falhas introduzidas pelo scaffold; não oculte erros existentes nem trate `get_errors`/diagnósticos do editor como substituto da execução do lint ou da cobertura. Se uma ferramenta não puder executar por dependência ausente, resolva a instalação compatível com o lockfile ou informe explicitamente o bloqueio; registre testes que não puderam executar e o motivo.
5. Inicie/reinicie a aplicação usando o script adequado. Valide a página/rota de health definida para o frontend e, quando aplicável, o endpoint de API afetado; informe se a checagem da API depende de serviço externo.
6. Valide a primeira funcionalidade: confirme que a rota abre o componente, que o item de menu (se criado) aparece na posição definida e navega para a rota, e que cada critério de aceite informado no item 9 da seção 1 está atendido por implementação e por teste. Quando o backend estiver acessível, exercite o fluxo principal contra a API (com `curl.exe --noproxy "*"` ou pela tela) e confira o payload enviado e a resposta exibida; se a API ou o SSO não estiverem disponíveis, informe que a validação ficou restrita aos testes com mocks. Liste explicitamente os critérios de aceite não atendidos ou pendentes.
7. Finalize informando diretório, nome/prefixo, versão Angular, arquitetura criada, funcionalidade implementada (rota, componente, serviço, modelos e item de menu), situação de cada critério de aceite, comandos executados e qualquer configuração ainda pendente.

## 7. Critério de conclusão

A estrutura só está concluída quando o projeto é dinâmico em nome/id/prefixo e configurações fornecidas, compila com a versão escolhida, passa no lint e nos testes com a cobertura exigida, tem instruções atualizadas, não contém configurações específicas XPTO copiadas por engano e entrega a primeira funcionalidade (item 9 da seção 1) com modelos, serviço, componente, rota, traduções, item de menu (se solicitado) e testes, com cada critério de aceite atendido ou explicitamente listado como pendente. Se faltar nome ou destino, interrompa e pergunte antes de criar arquivos.
