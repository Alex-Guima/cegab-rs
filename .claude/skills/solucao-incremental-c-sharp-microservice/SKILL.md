---
name: solucao-incremental-c-sharp-microservice
description: Adiciona funcionalidades incrementais a um microsserviço C#/.NET (ASP.NET Core) existente, sem reestruturar o projeto nem copiar convenções Java/Quarkus. Antes de alterar qualquer arquivo, identifica a solução, o TargetFramework, os pacotes, as camadas, a configuração, a segurança, a persistência, os testes e os contratos Postman/OpenAPI, tratando as convenções existentes como fonte de verdade. Exige o nome do recurso e o caminho absoluto da documentação; pergunta também pela DDL e pelo frontend relacionado, que são opcionais. Coleta operação, contrato, regras de negócio e integrações sem inventar comportamento ou schema. Implementa, apenas no escopo solicitado, DTOs com validação, mapeamentos, persistência parametrizada e sem migrations automáticas, services, controllers e documentação OpenAPI. Deve ser utilizada quando o usuário solicitar a inclusão de endpoint ou regra de negócio em um microsserviço C#/.NET existente; para criar um projeto do zero, deve-se usar solucao-c-sharp-microservice.
argument-hint: 'Descreva a nova funcionalidade e, se disponíveis, os caminhos absolutos da documentação, DDL e frontend relacionado'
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

# Desenvolvimento Incremental de Funcionalidades em Microsserviços C#/.NET

Esta skill adapta para C#/.NET o fluxo incremental e os padrões de negócio da skill `solucao-incremental-quarkus-microservice`. Aplique as convenções do projeto existente como fonte de verdade; substitua apenas as tecnologias Java/Quarkus por equivalentes C#/.NET. Não force estrutura nova, não duplique camadas existentes e não copie código, dependências ou convenções exclusivas de Java/Quarkus.

## Logging e segurança obrigatórios

- Classes de produção com métodos explícitos usam `ILogger<T>` e logging estruturado com templates; registrar entrada de métodos conforme padrão local, sem stacktrace/reflection para inferir método.
- Não registrar tokens, secrets, senhas, dados pessoais completos ou parâmetros sensíveis. Não incluir secrets em chat, arquivo versionado, logs, Postman ou linha de comando.
- Client secret jamais deve ser solicitado em chat. Configurar somente por secret manager, variáveis de ambiente ou `dotnet user-secrets` em desenvolvimento local.

## Quando utilizar

- O projeto ASP.NET Core/.NET já existe, e o usuário quer acrescentar endpoint ou regra de negócio sem reestruturar o microsserviço.
- Use para adicionar funcionalidade em camadas, testes, documentação OpenAPI/Postman e validação local.
- Não usar para criar projeto do zero; para isso, recorrer à skill `solucao-c-sharp-microservice`.

## 1. Fase 1: reconhecimento do projeto existente

Antes de alterar qualquer arquivo, inspecione o repositório e encontre o projeto .NET correto. Não assuma que a raiz do workspace contém o projeto-alvo se houver solução/monorepo.

1. **Solução e projeto**: localizar `.sln`/`.slnx`, `.csproj`, `Directory.Build.*`, `Directory.Packages.props` e `global.json`. Ler o `.csproj` e identificar `TargetFramework(s)`, `Nullable`, SDK, pacotes, geradores e convenções de build/test.
2. **Namespace e camadas**: mapear namespaces e diretórios existentes de Controllers/API, DTOs/contracts, Domain/Models, Data/Repositories/DAOs, Services, Exceptions, configuration e testes. Seguir os nomes e padrões locais; não criar segunda cópia de uma camada.
3. **Configuração e segurança**: ler `Program.cs`, `appsettings*.json` (sem reproduzir valores sensíveis), perfis de execução e configurações de autenticação/autorização, CORS, porta, health e connection strings por nomes de chave. Verificar como o projeto recebe secrets sem expor conteúdo.
4. **Persistência**: identificar provider ORM/SQL, `DbContext`, migrations, transaction boundaries, schema e convenções de consulta. Não executar migrations nem modificar schema automaticamente.
5. **Testes**: localizar projetos xUnit/NUnit/MSTest existentes, fixtures, `WebApplicationFactory`, fakes/mocks, cobertura e convenções para nomes, mocks e execução. Reutilizar o framework já adotado.
6. **Contrato externo**: localizar coleções Postman existentes e arquivos OpenAPI/Swagger. Não substituir nem regenerar coleções inteiras sem autorização; preservar requests, variáveis e scripts existentes.
7. Resumir a estrutura e convenções relevantes, apontando qualquer incerteza que altere o desenho, antes de implementar.

Não acessar serviços externos, bancos, IdP ou endpoints de produção sem autorização explícita. Não executar comandos destrutivos.

## 2. Fase 2: coleta obrigatória dos requisitos

Antes de criar ou alterar código funcional, perguntar os dados ausentes. Usar `vscode_askQuestions` se disponível, ou perguntas diretas no chat. As quatro perguntas abaixo devem ser feitas; só é obrigatório receber resposta para o nome da funcionalidade e o caminho absoluto da documentação. A DDL e a pasta do frontend podem ser puladas.

1. **Nome do domínio/recurso**: por exemplo, `Beneficiario`, `Contrato`, `Proposta` ou `Pagamento`.
2. **Caminho absoluto da documentação**: arquivo ou pasta com requisitos, DDL/dicionário, contratos, telas ou payloads. Sempre perguntar. Se o usuário responder de forma genérica ou com caminho relativo/incompleto, solicitar o caminho absoluto; não procurar nem presumir documentação em outros diretórios. Validar o caminho e ler documentos relevantes antes da implementação.
3. **Caminho absoluto da DDL**: perguntar mesmo se a documentação já mostrar tabelas. Pode ser pulado. Se informado, validar existência e conferir tabelas/views utilizadas, colunas, tipos, tamanhos, nulabilidade, PK e constraints.
4. **Pasta do frontend relacionado**: perguntar mesmo sem menção a frontend. Pode ser pulada; se informada, validar caminho e inspecionar apenas integrações pertinentes. Alterar frontend somente quando necessário ao requisito e dentro do caminho fornecido.

Depois, coletar o que a documentação não definir e for necessário:

5. **Operação e contrato**: consulta (GET), inclusão (POST), atualização (PUT/PATCH), exclusão/cancelamento (DELETE), rotas, parâmetros, headers, payloads, respostas e status codes.
6. **Validação e regra de negócio**: campos obrigatórios, comprimentos, limites, formatos, estados permitidos, autorização e efeitos colaterais.
7. **Origem de dados e integrações**: banco/consulta ou serviço externo, transações, limites de resultado, timeout e comportamento para vazio/erro. Não inventar comportamento ou schema.
8. **Requisitos adicionais**: idempotência, paginação, compatibilidade retroativa, mensagens e se novos dados OpenAPI/Postman devem ser adicionados, quando isso não estiver claro na especificação.

Se nome do domínio/recurso ou documentação absoluta estiverem ausentes, não iniciar implementação. Solicitar somente os dados ausentes. A ausência da DDL ou do frontend não bloqueia o backend: registrar no resumo que a informação não foi conferida/inspecionada.

## 3. Fase 3: implementação incremental em camadas

Use os caminhos e namespaces encontrados na Fase 1. Implementar apenas o escopo solicitado e o necessário para satisfazer o contrato.

### 3.1 DTOs e validação

- Criar tipos de request/response conforme padrão existente; usar `record` imutável quando apropriado, sem impor records a projetos que adotem outra convenção.
- Validar payloads por mecanismo compatível com o projeto, como DataAnnotations, validators existentes ou validação explícita no service. Respeitar nullability, tamanho e formatos documentados.
- Não expor diretamente entidades de persistência como contratos HTTP. Não inventar campos, defaults ou mensagens de negócio.

### 3.2 Domínio e mapeamentos

- Criar/alterar entidades e mappers somente se a funcionalidade exigir; manter mapeamento entre modelos de persistência e DTOs isolado conforme o padrão local.
- Conferir tipos e nulabilidade na DDL quando fornecida. Não presumir nomes de colunas, schema, PK ou estratégia de geração de ID.
- Para consultas projection/SQL, cobrir nulos e conversões de tipos/datas com testes.

### 3.3 Persistência / DAO / Repository

- Seguir o mecanismo já usado (EF Core, Dapper, ADO.NET ou outro aprovado); não introduzir novo ORM/provider sem necessidade e confirmação de compatibilidade com o `TargetFramework` e feed NuGet.
- Usar parâmetros para todos os valores de SQL; nunca interpolar entrada controlável em comandos/nomes dinâmicos. Para identificadores inevitavelmente dinâmicos, usar allowlist validada.
- Aplicar filtros de tenant/owner/autorização na consulta e transações conforme comportamento existente. Usar limites/paginação quando definido no contrato.
- Respeitar `CancellationToken` em operações assíncronas quando suportado pelas APIs locais. Não bloquear com `.Result`/`.Wait()`.
- Não criar migrations, executar `EnsureCreated`, aplicar migrations ou mudar schema sem pedido explícito.

### 3.4 Service

- Concentrar regras de negócio e orquestração em service, com dependências injetadas pelo mecanismo já adotado.
- Preservar envelope de resposta existente (`ApiResponse<T>` ou equivalente) e enum/result codes apenas quando fizerem parte das convenções reais do projeto.
- Diferenciar retorno vazio, não encontrado e falha conforme contrato. Exceções de negócio devem seguir o middleware/handler existente, sem retornar stack trace ou detalhes internos.
- Delimitar transações somente para operações que alterem dados, alinhando-se ao padrão de persistência.

### 3.5 Controller e OpenAPI

- Criar/alterar Controller conforme padrão ASP.NET Core encontrado: atributos de rota/verbo, validação, autorização e delegação ao service.
- Documentar endpoint, parâmetros, schemas, autenticação e status responses com o mecanismo OpenAPI já instalado, compatível com o `TargetFramework`.
- Respeitar autenticação/policies existentes. Não abrir rota como anônima para facilitar teste; health/docs usam a política de segurança estabelecida.
- Não adicionar endpoint de health artificial nem test seam de produção para aumentar cobertura. Exercitar branches via dependências substituíveis, handlers, fakes ou teste HTTP.

### 3.6 Qualidade e Sonar para C#

- Usar `ILogger<T>` e templates estruturados; não interpolar strings nos logs nem registrar conteúdo sensível.
- Aplicar logging de entrada conforme padrão local às implementações explícitas, exceto construtores e membros gerados automaticamente; não fazer reflexão/stacktrace para obter o método.
- Literais repetidos três ou mais vezes na mesma classe devem virar `const` ou constante adequada; reutilizar constantes existentes.
- Evitar ternários aninhados; extrair `if/else` ou helper testável.
- Evitar concatenação para construir SQL, logs e mensagens; no SQL parametrizar valores, no log usar placeholders.
- Preservar nullable reference types, async/await, tratamento de exceções e analyzers. Não adicionar supressões sem justificativa.
- Não alterar contratos públicos existentes fora do escopo; considerar compatibilidade de rota, DTO, status codes e comportamento.

## 4. Fase 4: testes automatizados

Adicionar testes ao projeto e framework existentes, normalmente xUnit quando essa for a convenção. Reutilizar fakes/mocks/fixtures existentes; não adicionar bibliotecas de mocking sem necessidade.

1. **Service**: retorno com dados; vazio/não encontrado; regras de validação; falhas do repository/integrador; transação/idempotência quando relevante.
2. **Controller/API**: status/body para sucesso, validação inválida, não encontrado e exceções mapeadas. Usar testes unitários de controller ou `WebApplicationFactory<TEntryPoint>` conforme infraestrutura existente.
3. **Persistência/mapper**: filtros, parâmetros, conversões, limites e nulabilidade. Testar SQL/provider-specific com provider compatível quando necessário; SQLite/InMemory não comprova semântica de DB2/Oracle/PostgreSQL.
4. **Segurança**: testar 401/403/sucesso e claims/policies da funcionalidade, sem depender de IdP real; usar autenticação de teste já adotada.
5. Meta: buscar 100% de linhas e branches no código novo/alterado quando viável. Gerar e ler o relatório de cobertura; declarar o valor medido e justificar exceções. Nunca afirmar 100% sem evidência.

## 5. Fase 5: atualização de Postman/OpenAPI

- Atualizar a coleção existente em `postman/` (ou caminho identificado na Fase 1), preservando folders, requests, variáveis e scripts. Mesclar somente a funcionalidade nova/modificada; não sobrescrever a coleção inteira.
- Se não existir coleção, informar e pedir confirmação antes de criar uma nova.
- Adicionar método, URL baseada em `{{baseUrl}}`, headers, query/path params ou body e exemplos que correspondam ao contrato. Incluir exemplos de respostas/status relevantes sem dados reais.
- Para endpoints protegidos, manter placeholder de Bearer token sem token ou segredo. Não escrever credenciais, dados pessoais ou tokens em collection/environment.
- Atualizar OpenAPI usando o pipeline existente e conferir contrato gerado quando aplicável.

## 6. Fase 6: validação, reinício e execução

Após qualquer alteração de código, executar build e testes, reiniciar a aplicação afetada e validar endpoint e healthcheck. Fazer em sequência:

1. Identificar comando, configuração de ambiente, profile/launch settings e porta do projeto certo. Confirmar que não se trata de serviço compartilhado ou produção.
2. Executar restore/build/test com as versões existentes e revisar códigos de saída, por exemplo `dotnet restore`, `dotnet build <solution>`, `dotnet test <solution>`. Gerar/inspecionar cobertura conforme configuração do repositório. Corrigir falhas introduzidas pela mudança; distinguir erros preexistentes.
3. Reiniciar usando scripts de start/stop ou perfil local já existentes. Se não houver mecanismo conhecido ou o processo parecer compartilhado, pedir autorização antes de encerrar ou iniciar processos. Nunca matar todos `dotnet.exe`; validar PID/linha de comando do projeto. Não criar lifecycle scripts novos sem pedido.
4. Validar healthcheck local real e chamar endpoint criado/modificado com payload não sensível, conferindo status e contrato. Não contornar auth; usar token local de teste fornecido pelo ambiente sem expô-lo. Se serviço não puder iniciar por indisponibilidade de DB/IdP, registrar evidência e limitação.
5. Encerrar somente o processo iniciado para validação, quando aplicável, e confirmar o estado final.

## Resumo final

Informar arquivos alterados, rotas/contrato, testes executados e cobertura medida, build, validações locais e eventuais limitações. Registrar se DDL ou frontend foram pulados, se contrato não pôde ser validado, ou se o endpoint protegido não foi exercitado por ausência de IdP/token. Nunca incluir secrets ou dados sensíveis no resumo.