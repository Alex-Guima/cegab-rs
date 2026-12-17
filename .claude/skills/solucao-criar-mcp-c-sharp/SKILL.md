---
name: solucao-criar-mcp-c-sharp
description: Cria um servidor MCP (Model Context Protocol) independente em C#/.NET, com o SDK MCP oficial para .NET e o host ASP.NET Core oficialmente compatível, para expor APIs corporativas (por exemplo, via APIM) como tools para agentes de IA. Antes de gerar, consulta a documentação oficial vigente para confirmar pacotes, versões, APIs e transporte. Pergunta primeiro o diretório do plano e valida um destino vazio, sem mesclar nem sobrescrever projetos existentes. Coleta a sigla, o sistema consumidor, o namespace, o target framework, a porta, o fluxo OAuth/OIDC (Resource Server, OAuth Client ou ambos) e as pastas de specs, Swagger/OpenAPI e DDL, sem solicitar ou gravar segredos. Gera o projeto, as tools (somente leitura por padrão), os clientes HTTP, a autenticação, o health check e os testes xUnit com cobertura. Cria tools e endpoints apenas quando sustentados pelos documentos ou confirmados pelo usuário. Deve ser utilizada quando o usuário solicitar a criação de um servidor MCP em C#/.NET.
argument-hint: 'Diretório do plano, destino do projeto, sigla, sistema consumidor, namespace raiz, versão .NET, porta, fluxo OAuth/OIDC e pastas de specs, Swagger e DDL'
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

# Scaffold de servidor MCP em C#/.NET

Crie um servidor MCP independente em C#/.NET. Use o SDK MCP oficial para .NET e o host/transporte ASP.NET Core oficialmente suportado e compatível com a versão escolhida. Esta skill adapta o fluxo de `solucao-criar-mcp-quarkus` e `solucao-criar-mcp-springboot`; não copia templates, scripts, dependências, anotações ou configurações dessas tecnologias.

Esta pasta contém somente esta skill, sem template ou script. Gere o projeto durante a execução, usando o .NET CLI/geradores oficiais quando disponíveis, ou criando arquivos diretamente. Não referencie assets ou scripts inexistentes. Antes de fixar pacotes NuGet, versões, atributos/APIs MCP ou transporte, consulte a documentação oficial vigente e confirme compatibilidade entre o SDK MCP para .NET, ASP.NET Core e target framework. Registre fontes, versões e decisões no plano. Não invente nomes de pacote, classes, atributos, rotas ou comportamentos; os exemplos desta skill são conceituais e devem ser conferidos na API vigente.

## Registro obrigatório no plano

Regra obrigatória em toda execução:

1. **Perguntar primeiro, antes de qualquer outra pergunta ou análise**, qual é o caminho completo do diretório em que o usuário quer manter o plano. Pergunta literal: **"Em qual diretório completo você quer que eu crie e mantenha o plano desta execução?"** Pedir resposta explícita, mesmo que o usuário já tenha indicado caminho ou exista uma pasta `plano`. Não inferir caminho. Todo exemplo de caminho deve aparecer nos três formatos: Windows (ex.: `C:\docs\mcp-plans`), Linux (ex.: `/home/<usuario>/docs/mcp-plans`) e macOS (ex.: `/Users/<usuario>/docs/mcp-plans`).
2. Após a resposta, verificar o diretório informado. Criá-lo no caminho exato se não existir; se já existir, preservar todos os arquivos.
3. Criar arquivo por execução com nome `AAAA-MM-DD-HHmm-solucao-criar-mcp-c-sharp.md`. Continuações da mesma execução atualizam esse arquivo; novas execuções criam outro. Nunca apagar ou sobrescrever plano existente; usar sufixo numérico se houver colisão.
4. Registrar histórico cronológico: cada mensagem do usuário integralmente e resumo fiel de cada resposta do agente; registrar todas as perguntas e respostas, inclusive opções e confirmações. Não inserir segredo na transcrição: substituir por `[REDACTED]`.
5. Registrar passo a passo numerado e reproduzível: arquivos lidos/criados/alterados, fontes oficiais consultadas, comandos e exit codes, decisões, problemas e correções, build/testes/cobertura, execução, health check e pendências. Atualizar o plano incrementalmente.
6. Nunca registrar senhas, tokens, API keys, certificados privados, credenciais, segredos ou dados pessoais sensíveis; substituir por `[REDACTED]`.
7. Concluir somente depois de atualizar o plano e informar o caminho completo do arquivo no resumo final.

Modelo mínimo:

```markdown
# Plano - solucao-criar-mcp-c-sharp - <AAAA-MM-DD HH:mm>

Diretório escolhido pelo usuário: <caminho completo>

## Solicitação original
## Contexto e decisões
## Etapas
- [ ] <etapa>
## Histórico da conversa
### M1 - Usuário - <AAAA-MM-DD HH:mm>
> <mensagem integral, sem segredos>
### M2 - Agente - <AAAA-MM-DD HH:mm>
<resumo fiel>
## Perguntas e respostas
### P1 - <AAAA-MM-DD HH:mm>
**Pergunta:** <texto integral>
**Resposta:** <texto integral, sem segredos>
## Passo a passo da construção
1. <ação> — arquivos/fontes/comando — resultado e exit code
## Arquivos criados/alterados
## Validações e pendências
## Resultado final
```

## Quando utilizar

Use quando o usuário solicitar criação de servidor MCP em C#/.NET, expondo APIs corporativas (por exemplo, via APIM) como tools para agentes de IA, com ou sem tools geradas a partir de specs, Swagger/OpenAPI e DDL.

## Segurança, destino e escopo

- Após confirmar o diretório do plano, solicitar o destino do projeto e verificá-lo imediatamente, antes de pedir os demais dados. Se existir estrutura de aplicação (`*.sln`, `*.csproj`, `Directory.Build.*`, `global.json`, `src/` ou arquivos), informar e encerrar sem alteração. Um diretório existente vazio pode ser utilizado. Revalidar imediatamente antes de gerar. Nunca mesclar nem sobrescrever projeto existente.
- Não copiar `bin/`, `obj/`, `.vs/`, documentação de projeto de referência, dados de produção, tokens, credenciais ou diretório do plano para o scaffold. Não copiar exemplos de domínio como funcionalidades do novo sistema.
- Não solicitar segredo OIDC, senha, token ou API key em texto claro; não gravar segredo em arquivos, logs, testes, exemplos, relatório ou histórico. Usar opções de secret manager/variáveis de ambiente e placeholders de configuração como `OIDC_CLIENT_SECRET` somente se o fluxo exigir. Se uma variável de ambiente representar segredo, nunca imprimir seu valor.
- Certificados somente quando necessários e autorizados; confirmar que são públicos e não incluir chave privada (`.key`, `.pfx`, `.p12`, `.pem` com chave privada).
- Não desabilitar autenticação/validação em configuração versionada para facilitar execução local.

## 1. Coleta obrigatória

Pergunte todos os itens abaixo que ainda não tiverem resposta explícita. Não iniciar scaffold sem dados requeridos. O namespace raiz e a versão do .NET devem ser confirmados, nunca inferidos silenciosamente. Exemplos de caminhos devem ser apresentados nos formatos Windows, Linux e macOS.

1. **Diretório do plano**: conforme a seção Registro obrigatório; separado do destino do projeto.
2. **Destino completo** (`-Destination`): usar exatamente como informado e verificar a regra de segurança acima. Exemplos: Windows `C:\dev\<projeto>`, Linux `/home/<usuario>/dev/<projeto>`, macOS `/Users/<usuario>/dev/<projeto>`.
3. **Sigla do sistema cujas APIs serão tools** (`-Sigla`), ex.: `SIXPTO`.
4. **Sistema consumidor/dono do MCP** (`-Sistema`), ex.: `SIACX`.
5. **Nome do projeto, namespace raiz e PackageId**: perguntar namespace C# completo (ex.: `Caixa.Sistemas.Sixpto.Mcp`) e nome/PackageId desejados. Não reaproveitar pacote Java ou `groupId` Maven como namespace sem confirmação.
6. **Target framework .NET** (`-TargetFramework`): consultar suporte vigente do SDK MCP escolhido e do host ASP.NET Core; sugerir opções compatíveis, preferir uma versão LTS suportada quando adequada e pedir confirmação explícita. Não fixar versão sem verificar a matriz de compatibilidade e o ciclo de suporte.
7. **Porta HTTP**: perguntar um número de 1 a 65535; não inventar default. Determinar como será configurada para o host escolhido, por exemplo `ASPNETCORE_URLS`/`Kestrel`, e registrar no plano.
8. **OAuth/OIDC**: perguntar se o serviço valida Bearer JWT recebido como Resource Server, se obtém token para chamar outro serviço como OAuth Client, ou ambos. Pergunta literal: **"Este servidor apenas valida tokens Bearer recebidos, precisa obter token OIDC para chamar outro serviço, ou precisa dos dois fluxos? A política exige validar audience do token?"** Coletar URL issuer e audience apenas se o fluxo/regra de autorização precisar. Client ID/tenant/client secret são coletados/configurados apenas para o fluxo que realmente os utiliza; segredo nunca é solicitado em claro.
9. **Pasta de specs**, **pasta Swagger/OpenAPI** e **pasta DDL**. Todo exemplo deve incluir os três sistemas: Windows `C:\docs\<sistema>\specs`, Linux `/home/<usuario>/docs/<sistema>/specs`, macOS `/Users/<usuario>/docs/<sistema>/specs` (ajustar o segmento para swagger/ddl). Perguntar sempre; a resposta pode ser “não possuo”. Validar pastas declaradas como existentes e contendo arquivos. Swagger é opcional se não existir; seguir fluxo de derivação documental.
10. **Opcionais de metadados**: apresentar sugestão e obter confirmação para prefixo, Artifact/Package ID, nome do repositório, organização GitHub, owner/catalog info, e-mail de feedback, chave Sonar e quaisquer convenções organizacionais. Não presumir valores corporativos como defaults.

Não manter propriedades ativas sem valor. Inspecionar configuração final; cada campo obrigatório não secreto precisa vir de resposta explícita ou de regra oficial claramente documentada. Não inventar issuer, audience, tenant, URLs, valores de API key ou portas. Placeholders de segredo permanecem externos.

## 2. Escolha do host, SDK MCP e dependências

1. Consultar documentação oficial do **Model Context Protocol C# SDK** e exemplos oficiais de servidor ASP.NET Core na versão suportada. Conferir pacotes NuGet, transporte e hosting atuais; registrar as referências consultadas e versões exatas no plano. Diferenciar servidor e cliente MCP; instalar somente pacotes de servidor necessários.
2. Escolher target framework, hosting e transporte em conjunto. Não assumir que todo transporte está disponível em qualquer host ou versão. Confirmar se o MCP é montado em ASP.NET Core/Kestrel ou em outro host e documentar endpoint/path e modo de execução que a biblioteca expõe. Não criar rota MCP paralela nem endpoint REST manual se o SDK já registra o endpoint.
3. Criar solução simples: projeto executável ASP.NET Core para host MCP e, somente se houver necessidade concreta, projetos separados de contratos/testes. Não gerar camada de banco, ORM, migrations, `DbContext` ou connection string apenas porque DDL foi fornecida; DDL é insumo de contrato e validação, salvo requisito explícito de acesso ao banco.
4. Usar `Microsoft.Extensions.Http`/`IHttpClientFactory` para integração APIM, opções tipadas (`IOptions<T>`) e validação na inicialização quando apropriado. Construir URLs e query com APIs seguras. Não fixar URL/API key no código; header da API key só conforme o contrato e nunca em log.
5. Fixar versões compatíveis em `.csproj` e, se apropriado, centralizar versões em `Directory.Packages.props`. Criar `global.json` apenas se solicitado ou se necessário para reprodutibilidade e com SDK instalado/disponível confirmado. Não misturar pacotes preview/estáveis sem decisão explícita.
6. Definir classe `Program.cs` adequada ao modelo de hosting oficial do SDK. Registrar MCP server/tools, DI, HttpClient, opções, autenticação/autorização, health checks e endpoints REST somente conforme necessidade real. Não inventar atributos/classes de MCP; confirmar APIs atuais (por exemplo, atributos para marcar classe e método como tool) na documentação correspondente.
7. Tratar erros com respostas estáveis e sem detalhe interno. Stack trace, tokens e parâmetros sigilosos não podem aparecer nas respostas ao cliente ou logs. Validar `ILogger` e middleware de exceção para não serializar mensagens sensíveis.
8. Criar `Dockerfile`, `.dockerignore`, `README.md`, coleção Postman e metadados de catálogo apenas se forem solicitados ou estiverem confirmados no padrão do usuário. Se criar Dockerfile, usar build multi-stage apropriado ao .NET e executar como usuário não-root quando compatível; não copiar receitas Java/Quarkus.

## 3. OAuth/OIDC e autorização

- **Resource Server**: para validar tokens recebidos, configurar autenticação JWT Bearer ASP.NET Core com authority/issuer correspondente ao claim `iss`, validação de assinatura/expiração/issuer e audience quando exigida pela política. Client secret não é necessário por padrão para validar JWT com discovery/JWKS; não pedir nem configurar client credentials sem motivo.
- **OAuth Client**: se o servidor precisar chamar APIM/serviço protegido obtendo token, configurar o fluxo adequado e manter client secret em secret manager/ambiente. Escolher biblioteca oficial adequada após verificar documentação e requisitos de client credentials; não assumir login interativo.
- Criar políticas de autorização e aplicar server-side no endpoint MCP, nas tools se houver granularidade suportada e nos endpoints REST. Assegurar que não se protegem apenas as rotas do controller deixando o endpoint MCP sem autenticação.
- Definir explicitamente se health check é público ou autenticado. Expor apenas os checks necessários, sem detalhes de ambiente/segredos.
- Se o provider/issuer real não estiver disponível, testar localmente com claims/JWKS controlados ou handler de teste e registrar que isso não substitui verificação integrada contra o IdP real.

## 4. Contratos e geração de funcionalidades

- Ler **todos** os arquivos das pastas indicadas e registrar no plano os caminhos lidos. Swagger/OpenAPI é contrato técnico de paths, verbos, parâmetros, schemas e respostas; specs descrevem regras/uso de negócio; DDL informa tipos, tamanhos, nulabilidade, restrições e comentários quando disponíveis.
- Se Swagger não foi fornecido, criar `docs/swagger/openapi.yaml` somente se as specs/documentos sustentarem cada operação e elemento. Mostrar paths, verbos, argumentos e schemas ao usuário e solicitar confirmação antes de implementar. Registrar origem e lacunas.
- Não inventar endpoints, campos, nomes, mensagens, validações ou códigos de resposta. Em divergência ou insuficiência, perguntar e suspender apenas a parte afetada; sem contrato suficiente, deixar o projeto sem aquela funcionalidade e registrar pendência.
- Por padrão gerar tools somente de consulta e sem efeitos colaterais. Operações mutáveis somente quando spec exigir e o usuário confirmar expressamente. Usar os metadados de anotação/hints efetivamente disponíveis na versão MCP escolhida; nunca presumir suporte a hint específico.
- Agrupar classes por tag/domínio de API, em PascalCase sem acentos. Nomear tool em kebab-case e método C# em PascalCase, conforme convenções do SDK e do projeto. Nomes são sugestão, devem preservar vocabulário de contrato e requisitos.
- Cada tool chama uma camada de serviço/cliente testável; a requisição HTTP chama APIM conforme path completo publicado e parâmetros do Swagger. Não duplicar regra de negócio em controller/endpoint de diagnóstico.
- Se a funcionalidade inclui endpoint REST de diagnóstico, adicionar apenas conforme contrato/confirmação, com autorização correspondente, DTOs e validação coerentes com Swagger/DDL. Se não há insumo, não gerar endpoints de domínio nem tools fictícias.

## 5. Segurança e qualidade

- Usar tipos e validação compatíveis com o contrato. Não inferir formato/tamanho a partir de nomes. Evitar injection/path traversal; codificar parâmetros e não concatenar input não confiável em URL, SQL, shell ou logs.
- Nunca logar `Authorization`, tokens, API keys, client secrets, CPF/CNPJ/CEP completos ou payloads sensíveis. Redigir logs e incluir testes para o mascaramento necessário.
- Configurar CORS somente se requisitado; restringir origens, métodos e headers ao necessário, sem wildcard inseguro com credenciais.
- Manter dependências NuGet mínimas e suportadas. Não desabilitar TLS/cert validation para contornar problemas de rede. Não armazenar segredos em `appsettings*.json` versionado, Dockerfile, Postman, exemplos ou histórico.
- Gerar testes para comportamento das tools, cliente HTTP e autenticação. Buscar cobertura de linhas/branches de 100% nas classes geradas quando viável; reportar valor real do relatório Cobertura/coverlet, sem afirmar cobertura não medida.

## 6. Testes, documentação e coleção Postman

- Usar xUnit (ou framework existente/confirmado), `Microsoft.AspNetCore.Mvc.Testing`/`WebApplicationFactory<TEntryPoint>` para integração do host quando apropriado e handler HTTP fake para testar clientes sem chamar APIM. Confirmar pacote/versão compatível com o target framework.
- Testar cada tool: nome/descrição e registro MCP conforme SDK; argumentos obrigatórios/opcionais; chamada downstream; método/path/query/headers/body; sucesso; validações inválidas; respostas HTTP não sucesso; JSON inválido/vazio; e ausência de vazamento de dados em logs/erros.
- Testar host e segurança: status/contrato do endpoint MCP; autorização para token ausente, inválido e válido com claims corretas; rotas públicas/privadas; health check configurado; endpoint REST se existir. Não chamar produção nem exigir credenciais reais em testes.
- Executar testes e cobertura com os comandos .NET apropriados ao projeto, por exemplo `dotnet test` e coleta Cobertura/coverlet configurada. Inspecionar o resultado gerado; não usar caminhos/formatos de JaCoCo.
- Quando houver endpoints REST, gerar uma coleção Postman por domínio com `{{baseUrl}}`, requests derivados do contrato e Bearer placeholder vazio se necessário. Nunca inserir token, key, segredo ou dado sensível real.
- README deve documentar target framework e versões, requisitos de SDK, build/test/run, configuração segura, porta, endpoint MCP e transporte real, rota de health efetivamente mapeada, autenticação e tools geradas. Se o servidor não tiver tools por falta de insumos, declarar explicitamente. Docker e rotas Postman só se tiverem sido criados.

## 7. Validação obrigatória

Registrar comandos, exit codes e resultados no plano:

1. Verificar SDK .NET selecionado/instalado, target framework, NuGet restore e versão do SDK usada. Se `global.json` existir, validar que o SDK está presente e que a política de roll-forward está intencional.
2. Executar `dotnet restore`, `dotnet build` e `dotnet test` na solução/projeto gerado. Corrigir falhas introduzidas; separar e relatar bloqueios de feed/proxy e testes que dependam de serviços externos.
3. Gerar e inspecionar relatório de cobertura suportado pelo projeto (por exemplo, Coverlet) para as classes novas; informar percentuais e exceções.
4. Iniciar a aplicação localmente com configurações não secretas e secrets providos de modo seguro. Verificar startup, rota de health configurada, transporte/endpoint MCP e autenticação. Não presumir `/health` ou `/actuator/health`: confirmar rota realmente mapeada no ASP.NET Core.
5. Verificar as rotas MCP com cliente/protocolo de teste compatível com a versão implementada e exercitar ao menos discovery/listagem e invocação de tool quando houver tool. Registrar limitações se IdP/APIM reais não estiverem acessíveis.
6. Se Dockerfile for criado/solicitado, executar build e validar entrypoint, porta, usuário não-root e ausência de segredos, quando o ambiente permitir.
7. Ao final, conferir que não foram gerados endpoints/tools sem rastreabilidade; revisar arquivos de configuração, logs, README e Postman para confirmar que não contêm secrets.

## Resultado esperado

Servidor MCP em C#/.NET coerente com o SDK e transporte oficialmente suportados, compilável e testado, com autenticação configurada conforme os fluxos OAuth/OIDC realmente necessários, segredos externalizados e contrato rastreável a Swagger/spec/DDL. Sem insumos suficientes, entregar somente scaffold seguro sem funcionalidades inventadas. Atualizar o plano com histórico, decisões, comandos, resultados e pendências.