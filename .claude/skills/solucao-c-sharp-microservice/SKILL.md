---
name: solucao-c-sharp-microservice
description: Cria a estrutura inicial (scaffold) de um novo microsserviço C#/.NET segundo a arquitetura corporativa em camadas derivada do XPTO-BACKEND. Valida antes uma pasta de destino vazia. Coleta nome, target framework e SDK .NET, namespace, porta HTTP, issuer e audience OIDC, eventual fluxo OAuth client, banco de dados, recurso inicial, documentação, DDL e OpenAPI, sem solicitar ou registrar segredos. Gera uma API ASP.NET Core com controllers, services, DAOs ou repositories, entidades, DTOs, envelope ApiResponse, tratamento de exceções, health check, OpenAPI e autenticação JWT Bearer. Usa EF Core somente quando há acesso a banco e implementa apenas o que o contrato e a DDL sustentam. Inclui logging estruturado com ILogger, regras Sonar, testes xUnit com cobertura Coverlet, scripts start.ps1 e stop.ps1, coleção Postman, README e Dockerfile opcional. Deve ser utilizada quando o usuário solicitar a criação de um microsserviço C#/.NET no padrão corporativo XPTO-BACKEND.
argument-hint: 'Nome do projeto, target framework .NET, namespace, porta HTTP, issuer/audience OIDC, banco/DDL, caminho do SDK .NET e documentação da funcionalidade'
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

# Scaffold Dinâmico de Microsserviço C#/.NET (Baseado em XPTO-BACKEND)

Esta skill adapta a arquitetura, a coleta interativa e os requisitos de qualidade da skill `solucao-microservice-quarkus` para C#/.NET. Preserve os padrões de negócio e organização em camadas; substitua apenas o que depende de linguagem, framework, build, hospedagem, segurança e persistência. Não copie código, dependências, configurações ou comandos Quarkus/Java.

Confira documentação oficial vigente do .NET, ASP.NET Core, Entity Framework Core e componentes de autenticação usados antes de fixar target framework e pacotes. Não presuma versões, providers de banco ou opções de hosting sem verificar compatibilidade e suporte. Esta skill é autossuficiente e não depende de scripts/templates externos.

## Regra de nomenclatura

- Nunca citar como exemplo, nem usar como modelo, as siglas `SICLI-micro`, `SIASG-micro` ou `SIABE`/`siabe`.
- Usar exclusivamente `XPTO`/`xpto` em todos os exemplos, placeholders e referências de nome de projeto, sigla, namespace, schema, arquivo ou documentação (ex.: `XPTO-BACKEND`, `xpto-micro`, `XPTO-DATAPREV.postman_collection.json`).

## Logging obrigatório

Toda classe de produção com métodos explicitamente declarados deve usar `ILogger<T>` (ou a abstração de logging Microsoft equivalente disponível no target), expor categoria da própria classe e registrar a entrada de cada método explicitamente declarado, exceto construtores e membros gerados automaticamente. Usar logging estruturado com templates constantes e parâmetros nomeados; obter o nome do método de forma direta (por exemplo `nameof` no ponto de chamada ou `CallerMemberName`), sem stacktrace/reflection em cada chamada. Criar uma constante central `InfoClasseMetodo` quando o padrão corporativo exigir. Nunca registrar tokens, secrets, senhas, API keys, dados pessoais completos ou valores de parâmetros sensíveis.

## Quando utilizar

Use quando o usuário solicitar criar a estrutura de um novo microsserviço C#/.NET baseado no padrão corporativo XPTO-BACKEND, com API REST ASP.NET Core, camadas Controller/Service/DAO, banco relacional, JWT/OIDC, OpenAPI, testes e scripts locais Windows.

## 0. Pré-verificação obrigatória do destino

O nome/sigla do projeto informado na Pergunta 1 será o nome da pasta do projeto. Antes de coletar os demais parâmetros:

1. Obter caminho absoluto da pasta pai; se não informado, perguntar.
2. Determinar destino `<pasta pai>\<nome do projeto>` e verificar arquivos ocultos (`Test-Path -LiteralPath`, `Get-ChildItem -Force -LiteralPath`).
3. Se destino não existir, criar e prosseguir. Se existir vazio, prosseguir. Se existir com qualquer arquivo/pasta (inclusive `.git`), não sobrescrever nem mesclar; responder exatamente: **"Não é possível criar a estrutura, porque ela está criada, então informe outra pasta sem arquivos e sem subpastas."** Aguardar novo nome/caminho e repetir a verificação.

## 1. Coleta interativa obrigatória

Antes de gerar arquivos, perguntar todos os dados ainda ausentes. O destino deve ser validado primeiro conforme a Seção 0. Perguntas podem ser organizadas numa coleta, mas cada informação deve ter resposta explícita ou ser pulada quando marcada como opcional.

1. **Nome/sigla do projeto**: será o nome da pasta. Pergunta: **"Qual é o nome ou sigla do novo microsserviço? Ele será o nome da pasta do projeto. (ex.: XPTO-BACKEND, XPTO-micro, xpto-micro)"**
2. **Target framework e versão do SDK .NET**: perguntar versão pretendida; conferir ciclo de suporte e compatibilidade entre SDK e target framework antes de recomendar. Preferir versão LTS suportada quando apropriado, sem presumir número fixo. Confirmar se deve criar `global.json` e só fixar versão nele quando essa versão estiver instalada/disponível.
3. **Namespace raiz**: perguntar explicitamente (ex.: `Caixa.Sistemas.Xpto.Api`). Não converter prefixo Java para namespace C# sem confirmação.
4. **Porta HTTP**: perguntar explicitamente, sem default silencioso; validar 1024–65535 e configurar host/Kestrel conforme versão escolhida.
5. **Issuer/OIDC e autenticação**: perguntar se API será Resource Server validando JWT Bearer recebido. Coletar autoridade/issuer esperado, audience e claims/roles somente conforme contrato de segurança. Validar URL HTTPS absoluta, salvo ambiente local explicitamente confirmado.
6. **Fluxo OAuth/OIDC client**: só se aplicação precisar obter token para chamada de saída. Nesse caso coletar client ID/tenant e configuração aplicável, sem solicitar client secret em texto claro; orientar configuração via secret manager, variáveis de ambiente ou Secret Manager local de desenvolvimento. A validação de JWT recebido não exige por padrão client secret.
7. **Banco de dados**: perguntar tipo, JDBC URL/connection string sem usuário/senha, schema, provider/driver e usuário se necessário; resposta opcional se scaffold sem banco. A senha nunca deve ser solicitada em chat e é fornecida por secret manager/env/User Secrets em desenvolvimento.
8. **Domínio/recurso inicial**: perguntar para definir funcionalidade inicial.
9. **Documentação absoluta**: perguntar o caminho da pasta/arquivo com requisitos, DDL, contratos, exemplos e regras; resposta pode ser “não possuo”. Se informado, validar existência e ler materiais relevantes antes de gerar classes de domínio. Não procurar ou inferir docs em outros diretórios.
10. **DDL**: perguntar o caminho absoluto, mesmo se a documentação já menciona tabelas; pode ser pulado. Se fornecida, validar e conferir tabelas, colunas, tipos, tamanho, nulidade, PK e constraints dos objetos usados.
11. **Swagger/OpenAPI existente**: perguntar caminho; se não houver, derive documento apenas quando fontes fornecerem contrato suficiente e exija confirmação do usuário antes de gerar código.
12. **Convenções opcionais**: apresentar propostas de namespace, Project/Assembly name, repositório, e-mail, owner/catalog info, chave Sonar, tipo de hosting e scripts/Docker; obter confirmação e não assumir defaults corporativos.

Não inferir valores de configuração. Toda propriedade ativa sem valor e necessária deve ser explicitamente respondida ou documentada como opcional. Nunca registrar ou ecoar segredo mesmo se usuário o enviar; substituir por `[REDACTED]` no resumo/histórico.

### Regra do datasource e Entity Framework Core

- Persistência só é adicionada quando o microsserviço realmente acessa banco. Não criar DbContext, provider, connection string ou migrations só porque DDL foi fornecida.
- Quando necessário, conferir providers EF Core atualmente suportados para o banco escolhido e compatibilidade de versão. Bancos do padrão Java incluem DB2, PostgreSQL e Oracle, mas não presumir provider oficial/compatível: verificar documentação, licença, disponibilidade no feed NuGet corporativo e comportamento de migrations. Se provider não for confirmado, pedir decisão ou usar acesso SQL via abstração aprovada, sem inventar package.
- A DDL existente é fonte de leitura; não habilitar `EnsureCreated`, migrations automáticas ou alteração de schema no startup. A estratégia de migrations só muda mediante pedido/decisão explícita.
- Configurar connection string via `ConnectionStrings__<Nome>` ou mecanismo equivalente do ambiente, sem credenciais em `appsettings.json`. Em desenvolvimento, `dotnet user-secrets` pode ser usado somente após informar ao usuário como armazenar localmente; segredos nunca entram no Git.
- Criar abstrações DAO/repository apenas onde ajudam a isolar regra ou acesso de dados. Não adicionar layers/patterns por obrigação nominal.

### Regra OAuth/OIDC e autorização

- Para API que valida Bearer JWT, usar middleware de autenticação JWT Bearer suportado pela versão ASP.NET Core escolhida; validar assinatura, issuer, expiração e audience quando exigida pela política. Configurar policies para endpoints e roles/claims com nomes reais observados no token/contrato.
- Não confundir validação de token recebido com OAuth Client. Só configurar aquisição de token/client secret quando houver fluxo de saída autenticado.
- Client secret jamais deve ser solicitado em chat nem gravado em arquivo versionado, log, Postman ou linha de comando. Orientar env vars/secret manager e `dotnet user-secrets` apenas para desenvolvimento local.
- Se houver dois issuers/realms, implementar seleção/policies de schemes explícitas com allowlist fixa e testes; não confiar em issuer arbitrário informado pelo request.
- Configurar explicitamente acesso a OpenAPI/Swagger e health; não expor endpoint privado por matcher amplo. Health público apenas se confirmado.

## 2. Derivações

| Conceito | Variável | Regra |
|---|---|---|
| Nome do projeto | `${PROJECT_NAME}` | Resposta; nome da pasta |
| ID de projeto | `${PROJECT_ID}` | Forma lowercase validada |
| Nome de assembly/artefato | `${ASSEMBLY_NAME}` | Derivar e confirmar |
| Namespace raiz | `${ROOT_NAMESPACE}` | Informado pelo usuário |
| Target framework | `${TARGET_FRAMEWORK}` | Escolhido, suportado e confirmado |
| SDK .NET | `${DOTNET_SDK_VERSION}` | Verificado e confirmado; `global.json` opcional |
| Porta | `${HTTP_PORT}` | Valor informado |
| Schema | `${DB_SCHEMA}` | Informado/documentado, nunca presumido |
| PID/log | `${PID_FILE}`, `${OUT_LOG_FILE}`, `${ERR_LOG_FILE}` | Prefixados pelo ID do projeto |
| Postman | `${POSTMAN_FILE}` | `postman/${PROJECT_UPPER}.postman_collection.json` |

## 3. Estrutura canônica

Adaptar nomes conforme convenções do usuário, sem criar camadas desnecessárias:

```text
<projeto>/
├── src/<Project>.Api/
│   ├── Controllers/            # Controllers REST [ApiController]
│   ├── Domain/                 # Entidades e regras de domínio
│   ├── DTOs/                   # Request/Response
│   ├── Data/                   # DbContext, mappings e repositories, se houver banco
│   ├── Services/               # Regras e orquestração
│   ├── Exceptions/             # Tipos e ProblemDetails/handlers
│   ├── Configuration/          # Options, DI, auth e setup
│   ├── Utilities/              # Constantes/utilitários necessários
│   ├── Program.cs
│   └── appsettings.json        # Somente defaults não secretos
├── tests/<Project>.Api.Tests/
├── postman/${PROJECT_UPPER}.postman_collection.json
├── .gitignore
├── .dockerignore
├── Dockerfile                  # se solicitado/confirmado
├── global.json                 # somente se solicitado/necessário
├── <Project>.sln
├── start.ps1
├── stop.ps1
└── README.md
```

Não criar test projects, solution ou Dockerfile duplicados se o usuário escolher outro padrão. Arquivos `appsettings.Development.json` só podem receber valores não secretos e ficam ignorados pelo Git quando necessário.

## 4. Implementação ASP.NET Core

### 4.1 Projeto e dependências

- Gerar solução/projeto ASP.NET Core Web API com SDK selecionado; fixar `<TargetFramework>` coerente, nullable reference types habilitados e warnings relevantes. Criar `global.json` apenas se necessário e suportado no ambiente.
- Usar pacotes Microsoft.Extensions/ASP.NET Core e providers oficiais/compatíveis. Verificar versões de EF Core alinhadas ao target; não fixar versões NuGet sem confirmar compatibilidade e feed.
- Pacotes conforme necessidade: JWT Bearer auth, EF Core provider e tools (somente se DB), OpenAPI (conforme versão ASP.NET Core), logging, xUnit, `Microsoft.AspNetCore.Mvc.Testing`, e cobertura Coverlet. Evitar pacotes redundantes ou bibliotecas sem manutenção.
- Configurar DI no `Program.cs` com serviços/controllers, JSON, validação, autenticação/autorização, Health Checks, clientes HTTP e opções tipadas apenas quando requeridos.

### 4.2 Configuração

Usar `appsettings.json` com defaults não secretos e environment variables para sobrescrita:

```json
{
  "Logging": { "LogLevel": { "Default": "Information" } },
  "AllowedHosts": "*",
  "Urls": "http://localhost:${HTTP_PORT}"
}
```

Tratar este JSON somente como ilustração: substituir placeholder pela configuração efetiva, usar Kestrel/`ASPNETCORE_URLS` conforme o target e não gravar um `Urls` inválido com `${...}` em JSON puro. Configurar issuer/audience apenas conforme fluxo confirmado; `ConnectionStrings` não recebe credenciais literais. Manter ambiente de produção fechado e não habilitar detailed errors fora de Development.

- Usar configuração por environment variables com hierarquia `__` (ex.: `ConnectionStrings__AppDb`) e secrets em cofre/secret manager.
- Se precisar `appsettings.Development.json`, gitignore e garantir que não contenha segredos. Não gravar secrets por conveniência.
- Configurar CORS só quando necessário, com origens/métodos/headers aprovados; não permitir wildcard com credenciais.

### 4.3 Camadas e contrato REST

- `ApiResponse<T>`: manter envelope corporativo com resultado, mensagem genérica segura, quantidade, timestamp UTC e dados. Não retornar exception message nem stack trace.
- `ResultadoConsulta`: enum/códigos apenas conforme regra corporativa ou confirmação; não inventar mensagens/códigos de negócio.
- Controllers: `[ApiController]`, rotas explícitas, validação de contrato e delegação ao service; não concentrar regra de negócio.
- Services: regras e orquestração; async I/O com `async`/`await` e `CancellationToken` quando aplicável; não bloquear com `.Result`/`.Wait()`.
- DAO/repositories: abstrair consulta quando necessário; parametrizar SQL sempre, evitar string concatenation para query e mapear tipos da DDL. Com EF Core usar `DbContext` via DI e `AsNoTracking()` para consultas read-only quando apropriado. Raw SQL deve ser parametrizado e testado.
- DTOs: usar `record`/types imutáveis quando adequado, validação com DataAnnotations ou mecanismo escolhido, sem expor entidades EF diretamente.
- Exceções: usar middleware/`IExceptionHandler` ou filtro compatível com target; produzir `ProblemDetails`/envelope consistente e status HTTP correto (400/401/403/404/500). Registrar detalhes em log seguro, não na resposta.
- Health: mapear endpoint de health explicitamente com `AddHealthChecks`/`MapHealthChecks` ou abstração padrão escolhida; não presumir `/q/health` ou `/actuator/health`.
- OpenAPI: usar mecanismo/pacote compatível com o target; documentar paths, schemas, auth e exemplos do contrato. Confirmar rotas efetivas e proteger docs conforme política.

### 4.4 Scripts Windows

Criar `start.ps1` e `stop.ps1` como par, parametrizados pelo projeto:

- `start.ps1`: verificar `dotnet --list-sdks`, `dotnet --version` e target/framework esperado; restaurar e executar `dotnet test` + `dotnet publish`/`dotnet build` de acordo com o plano; validar `$LASTEXITCODE`; iniciar DLL publicada ou `dotnet run` em processo separado, salvar PID/logs e aguardar healthcheck real com timeout. Usar `curl.exe --noproxy "*"` para localhost quando apropriado.
- `stop.ps1`: validar PID e linha de comando do processo deste projeto antes de encerrá-lo; nunca parar todos `dotnet.exe`; limpar PID obsoleto e aguardar término, retornando falha se persistir.
- Não escrever environment secrets nos logs, em argumentos visíveis, nem em arquivos PID.

### 4.5 .gitignore, Dockerfile e README

- `.gitignore`: `bin/`, `obj/`, `.vs/`, `TestResults/`, relatórios de cobertura, logs/PID, secrets/user secrets exportados, `.env*`, `appsettings.*.local.json`, artefatos temporários e IDE files. Preservar arquivos de configuração úteis versionados.
- Dockerfile se confirmado: build multi-stage, imagem runtime compatível com target, porta efetiva, usuário não-root, healthcheck se necessário e ausência de secrets no build args/layers.
- README: target framework/SDK, build/test/run, configuração segura, porta, banco/OIDC se aplicável, rotas reais REST/OpenAPI/health, coleção Postman e cobertura.

### 4.6 Padrões Sonar

Preservar as regras de qualidade aplicáveis da skill-base e traduzi-las a C#:

1. Usar `ILogger<T>` e templates de log estruturados com placeholders, sem interpolação/concatenação de dados sensíveis.
2. Todo método explicitamente declarado segue a convenção de registro de entrada da seção Logging; não usar stacktrace/reflection para inferir método em runtime.
3. Literais repetidos 3+ vezes numa classe devem virar `const string`/constante adequada, incluindo massas de teste, nomes de query, chaves e mensagens.
4. Não aninhar ternários; usar `if/else` ou helper nomeado e testar branches.
5. Reutilizar constantes existentes; evitar repetição de valores já constantes.
6. Não concatenar mensagens de log; usar templates estruturados `logger.LogInformation("... {Campo}", valor)`.
7. Tratar warnings nullable/analyzers e SonarQube; não suprimir sem justificativa.

## 5. Funcionalidades derivadas da documentação

- Perguntar e ler a documentação absoluta e DDL informadas antes de gerar classes funcionais. Registrar caminhos lidos (não conteúdo sensível) no plano.
- Swagger/OpenAPI define paths, verbos, parâmetros, schemas e responses; specs definem regra de negócio; DDL define dados e restrições. Divergências/ambiguidade devem ser perguntadas ao usuário.
- Se Swagger ausente, criar documentação OpenAPI somente quando documentos sustentarem cada campo/rota. Apresentar resumo ao usuário e aguardar confirmação antes de implementar. Sem contrato suficiente, não inventar endpoints, campos, validações ou códigos.
- Implementar somente domínio/recurso informado. Se documentação for pulada, registrar que código funcional não foi conferido contra contrato/DDL e limitar-se ao que o usuário explicitamente forneceu; nunca usar nomes arbitrários de colunas.
- Endpoints de escrita só quando documento pedir e usuário confirmar. Garantir validação, autorização e efeitos idempotentes conforme contrato.
- Atualizar coleção Postman com requests baseados no contrato, `{{baseUrl}}`, placeholder Bearer vazio quando auth protegida e sem segredos/dados reais.

## 6. Testes e validação pós-criação

- Criar testes xUnit com nomes descritivos. Usar `WebApplicationFactory<TEntryPoint>` para teste HTTP/integrado, `TestServer` se adequado, e handler fake para chamadas HTTP. Não depender de IdP, banco ou APIM reais em testes unitários.
- Testar `ApiResponse`, mapping, controller status/body, validação, services, exception handler, autenticação 401/403/sucesso, audience/roles e acesso a dados conforme escopo.
- Se EF Core, testar mapeamentos e consultas; provider SQLite/InMemory não comprova SQL/provider-specific, documentar limite. DB2/Oracle/PostgreSQL integration só se ambiente autorizado e disponível.
- Medir cobertura por Coverlet/relatório do projeto; buscar 100% de linhas e branches nas classes geradas como meta. Informar cobertura real e exceções, nunca afirmar 100% sem leitura do relatório.
- Depois de gerar: conferir `appsettings*.json`/environment, rotas e ausência de secret; confirmar modelagem `/api` sem prefixos duplicados.
- Validar SDK e executar `dotnet restore`, `dotnet build` e `dotnet test` na solução; revisar `$LASTEXITCODE`. Gerar cobertura e inspecionar relatório.
- Iniciar com `start.ps1`, validar healthcheck e endpoints protegidos; se não houver IdP/DB, registrar pendências sem desabilitar segurança em código versionado.
- Parar com `stop.ps1`, confirmar processo e PID encerrados/removidos.

## Resultado esperado

Microsserviço C#/.NET criado no destino validado, com arquitetura em camadas ASP.NET Core, autenticação/configuração seguras, persistência alinhada à DDL quando requerida, OpenAPI/Postman rastreáveis, testes e cobertura verificados, scripts locais funcionais e nenhuma alteração não autorizada no destino.