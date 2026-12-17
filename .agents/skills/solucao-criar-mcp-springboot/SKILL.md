---
name: solucao-criar-mcp-springboot
description: Cria um servidor MCP (Model Context Protocol) independente em Java com Spring Boot, usando a integração MCP oficialmente compatível com Spring AI, para expor APIs corporativas (via APIM) como tools para agentes de IA. Antes de fixar versões e transporte, consulta a documentação oficial vigente e confirma a compatibilidade entre Spring Boot, Spring AI, MCP Java SDK e Java. Pergunta primeiro o diretório do plano e encerra sem alterações se o destino já tiver conteúdo. Coleta a sigla, o sistema consumidor, o pacote base e groupId (sempre explícito), a porta HTTP, a URL do realm OIDC, a versão do Java, o modo de segurança (Resource Server, OAuth2 Client ou ambos) e as pastas de specs, Swagger/OpenAPI e DDL, sem solicitar ou versionar segredos. Cria resources REST e tools MCP, somente leitura por padrão, apenas quando sustentados pelos documentos ou confirmados pelo usuário. Deve ser utilizada quando o usuário solicitar a criação de um servidor MCP em Java com Spring Boot.
argument-hint: 'Diretório do plano, destino, sigla, sistema consumidor, pacote base/groupId, porta, Java, fluxo OAuth/OIDC e pastas de specs, Swagger e DDL'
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

# Scaffold de servidor MCP Spring Boot

Crie um servidor MCP independente em Java com Spring Boot. Esta skill adapta o fluxo e os requisitos funcionais da skill `solucao-criar-mcp-quarkus`, mas **não reutiliza o template, script, dependências, anotações ou configuração Quarkus**. A pasta desta skill ainda não inclui um template ou script de geração: crie a estrutura Spring Boot durante a execução, usando o Maven/Spring Initializr oficial quando disponível ou escrevendo os arquivos necessários diretamente. Não referencie artefatos que não existam nesta pasta.

A integração MCP deve ser implementada com a solução oficialmente suportada e compatível com as versões escolhidas de Spring Boot e Spring AI. Antes de fixar coordenadas, versões, APIs ou transporte, confira a documentação oficial vigente e a compatibilidade entre Spring Boot, Spring AI e MCP Java SDK; registre no plano as fontes, versões e decisão. Não copie `quarkus-mcp-server-http`, APIs `io.quarkiverse.mcp.*`, CDI, MicroProfile, anotações Quarkus ou configuração `quarkus.*`. Não invente dependências nem assuma que um starter, nome de artefato ou transporte continua vigente.

A estrutura de funcionalidades permanece rastreável aos insumos. `@Tool`/APIs equivalentes são as da integração MCP Spring oficialmente escolhida; endpoints REST de diagnóstico usam Spring MVC ou Spring WebFlux conforme a stack confirmada. O projeto deve documentar no README o endpoint MCP real configurado, o transporte utilizado e a rota de health check real.

## Registro obrigatório no plano

Regra obrigatória em toda execução desta skill:

1. **Perguntar sempre, antes de qualquer outra pergunta ou análise**, qual é o caminho completo do diretório onde o usuário deseja manter o plano. Essa pergunta é obrigatória mesmo que o usuário já tenha indicado ou que exista uma pasta `plano` no workspace; pedir confirmação explícita do caminho. Não inferir nem fixar o diretório a partir do workspace, da pasta do projeto ou de exemplos. Pergunta literal: **"Em qual diretório completo você quer que eu crie e mantenha o plano desta execução?"** Todo exemplo de caminho apresentado deve vir nos três formatos: Windows (ex.: `C:\docs\mcp-plans`), Linux (ex.: `/home/<usuario>/docs/mcp-plans`) e macOS (ex.: `/Users/<usuario>/docs/mcp-plans`).
2. Depois da resposta explícita, verificar o diretório informado. Se não existir, criá-lo no caminho exato indicado pelo usuário; se já existir, usá-lo sem alterar ou remover arquivos existentes.
3. Criar nesse diretório um arquivo por execução: `AAAA-MM-DD-HHmm-solucao-criar-mcp-springboot.md`. Continuações da mesma execução acrescentam ao mesmo arquivo; novas execuções geram novo arquivo. Nunca apagar nem sobrescrever registros existentes; se o nome já existir, escolher um nome livre acrescentando sufixo numérico.
4. Registrar o **histórico completo da conversa**: cada mensagem do usuário na íntegra (literal) e um resumo fiel de cada resposta do agente, em ordem cronológica. Registrar **todas** as perguntas feitas ao usuário e **todas** as respostas recebidas, incluindo opções, confirmações e respostas livres; cada pergunta antes de enviá-la e cada resposta antes de usá-la.
5. Registrar o **passo a passo da construção**, numerado e na ordem em que foi executado: o que foi feito e por quê; arquivos lidos/criados/alterados; fontes oficiais consultadas; comandos executados com exit code e resumo; erros e correções; decisões e justificativas; versões; validações (testes, cobertura, build, health check) e pendências. O registro deve permitir reproduzir a construção sem consultar a conversa.
6. Atualizar o arquivo incrementalmente durante a execução, não apenas no final.
7. Nunca registrar segredos (senhas, tokens, chaves, `OIDC_CLIENT_SECRET`, API keys, credenciais ou dados pessoais sensíveis); substituir por `[REDACTED]`.
8. Só concluir com o plano atualizado e um resumo final que informe o caminho completo do arquivo do plano.

Modelo mínimo do arquivo:

```markdown
# Plano - solucao-criar-mcp-springboot - <AAAA-MM-DD HH:mm>

Diretório escolhido pelo usuário: <caminho completo>

## Solicitação original
## Contexto
## Etapas
- [ ] <etapa>
## Histórico da conversa
### M1 - Usuário - <AAAA-MM-DD HH:mm>
> <mensagem integral>
### M2 - Agente - <AAAA-MM-DD HH:mm>
<resumo fiel da resposta>
## Perguntas e respostas
### P1 - <AAAA-MM-DD HH:mm>
**Pergunta:** <texto integral>
**Resposta:** <texto integral>
## Passo a passo da construção
1. <ação> — arquivos/fontes/comando — resultado (exit code)
## Histórico
| Data/hora | Ação | Resultado |
|---|---|---|
## Arquivos criados/alterados
## Resultado final
```

## Quando utilizar

Use quando o usuário pedir para criar um novo servidor MCP Java com Spring Boot, para expor APIs corporativas (por exemplo, via APIM) como tools para agentes de IA, opcionalmente geradas a partir de specs, Swagger/OpenAPI e DDL.

## Regra de segurança e escopo

- Não copiar para o projeto gerado `target/`, documentos ou arquivos de uma aplicação de referência sem autorização, diretórios de plano, credenciais, tokens ou segredos.
- Segredo OIDC nunca é solicitado em texto claro nem versionado. Configurar a propriedade pelo mecanismo externo seguro, por exemplo `${OIDC_CLIENT_SECRET}`, e orientar secret manager/variável protegida.
- Só incluir certificados corporativos públicos quando forem necessários e fornecidos/autorizados. Verificar que são certificados públicos (`.crt`) e nunca incluir chaves privadas (`.key`, `.pem` com `PRIVATE KEY`, `.p12`, `.jks`).
- Não sobrescrever projeto existente. Ao receber o destino, verificar imediatamente se existe e contém arquivos antes de coletar o restante. Se existir estrutura de projeto (`pom.xml`, `src/`, `.mvn/`, `mvnw`, `mvnw.cmd` ou similares), informar e encerrar sem alteração. Por segurança, encerrar sem alteração para qualquer destino existente não vazio. Destino existente vazio pode ser usado. Revalidar imediatamente antes da escrita.
- Não incluir funcionalidades baseadas apenas em exemplos. Exemplos de outros sistemas demonstram estilo, nunca contrato, domínio ou regra de negócio.

## 1. Coleta obrigatória

Pergunte ao usuário, usando a ferramenta de perguntas, todos os itens obrigatórios ainda não informados. O `-BasePackage` deve ser perguntado **sempre**, mesmo que o usuário tenha fornecido ou o agente consiga inferir um valor: solicite confirmação/resposta explícita e registre-a antes de continuar. Porta HTTP e URL do realm OIDC também exigem resposta explícita e nunca recebem valor padrão. Não comece a geração sem todas as respostas. Todo exemplo de caminho apresentado deve vir nos três formatos: Windows, Linux e macOS.

Antes de gerar, inspecione as propriedades que serão criadas em `src/main/resources/application.properties` ou `application.yml`: cada propriedade ativa cujo valor esteja vazio exige pergunta obrigatória e resposta explícita do usuário. Reutilize pergunta existente quando cobrir a propriedade, sem duplicá-la. Grave a resposta fornecida sem inventar defaults. Segredos são a exceção: nunca solicitar nem gravar em claro; usar placeholder seguro como `${OIDC_CLIENT_SECRET}`. Preserve referências de ambiente já preenchidas, como `${URL_APIM}` e `${API_KEY_<PREFIXO>}`, a menos que o usuário peça explicitamente alteração.

**Obrigatórios (sempre perguntar):**

1. **Diretório completo do plano**: obrigatório conforme a seção Registro obrigatório no plano; é separado do destino do projeto.
2. **Pasta completa do projeto** (`-Destination`) — usada exatamente como informada. Exemplos: Windows `C:\dev\<repositorio>`, Linux `/home/<usuario>/dev/<repositorio>`, macOS `/Users/<usuario>/dev/<repositorio>`. Validar imediatamente conforme a regra de segurança.
3. **Sigla do sistema cujas APIs viram tools** (`-Sigla`), ex.: `SIXPTO`.
4. **Sistema consumidor/dono do MCP** (`-Sistema`), ex.: `SIACX`; usar em metadados de catálogo e nome do repositório, se o usuário confirmar os padrões.
5. **Pacote base Java e `groupId` Maven** (`-BasePackage`) — pergunta obrigatória em toda execução. Pergunta literal: **"Qual pacote base Java e groupId Maven você deseja usar? Informe o nome completo, por exemplo br.com.xpto.sixpto.mcp."** O pacote inteiro vem da resposta; não fixar nem inferir prefixo corporativo. Validar sintaxe de pacote Java e usar coerentemente em `pom.xml`, pacotes, caminhos e README.
6. **Porta HTTP** (`-HttpPort`) — perguntar sempre. Pergunta literal: **"Qual porta HTTP o servidor MCP deve usar? Informe um número de 1 a 65535."**
7. **URL do realm OIDC** (`-OidcAuthServerUrl`) — perguntar sempre. Pergunta literal: **"Qual é a URL absoluta do realm OIDC/Keycloak que este servidor deve usar?"** Aceitar somente URL absoluta `http://` ou `https://`.
8. **Versão Java** (`-JavaVersion`): coletar a versão desejada e verificar compatibilidade com as versões Spring Boot/Spring AI selecionadas. Não oferecer versões incompatíveis como padrão; confirmar explicitamente a versão final.
9. **Modo de autenticação OAuth/OIDC**: confirmar se a aplicação valida Bearer JWT como Resource Server, obtém tokens como OAuth2 Client, ou faz ambos. Pergunta literal: **"Este servidor apenas valida tokens Bearer recebidos, precisa obter token OIDC para chamar outro serviço, ou precisa dos dois fluxos? A política exige validar audience do token?"** Somente se houver client registration ou audience exigida, coletar o client ID/audience correspondente e registrá-lo conforme a configuração definida. Client secret nunca é solicitado em texto claro; quando realmente necessário, referenciar `${OIDC_CLIENT_SECRET}` e orientar secret manager.
10. **Pasta das specs** — ex.: Windows `C:\docs\<sistema>\specs`, Linux `/home/<usuario>/docs/<sistema>/specs`, macOS `/Users/<usuario>/docs/<sistema>/specs`.
11. **Pasta do Swagger/OpenAPI** — ex.: Windows `C:\docs\<sistema>\swagger`, Linux `/home/<usuario>/docs/<sistema>/swagger`, macOS `/Users/<usuario>/docs/<sistema>/swagger`. Se não houver, seguir o fluxo de derivação documental abaixo.
12. **Pasta da DDL** — ex.: Windows `C:\docs\<sistema>\ddl`, Linux `/home/<usuario>/docs/<sistema>/ddl`, macOS `/Users/<usuario>/docs/<sistema>/ddl`.

Para specs e DDL informadas, verificar que as pastas existem e contêm arquivos; se não, perguntar novamente. A pasta Swagger é opcional quando não existir: se houver documentação suficiente, elaborar `docs/swagger/openapi.yaml` somente com elementos sustentados nos documentos e pedir confirmação explícita antes de implementar. Pasta Swagger informada deve existir e conter arquivos; se não, perguntar novamente ou oferecer o fluxo documental.

**Opcionais (apresentar valores sugeridos e pedir confirmação):**

| Parâmetro | Sugestão, não default obrigatório |
| --- | --- |
| `-Prefixo` | Sigla sem `SI` inicial (`SIXPTO` → `XPT`), confirmar com o usuário |
| `-ArtifactId` | `mcp-servidor-<prefixo>` |
| `-RepoName` | `<sistema>-backend-mcp-server-<sigla>` |
| `-GithubOrg` | `caixagithub` |
| `-Owner` | `group:default/g_az_box_cxiar` |
| `-FeedbackEmail` | `cxnde04@corp.caixa.gov.br` |
| `-SonarProjectKey` | `sonarqube-produtos4/<repo>` |

Não presuma que esses valores corporativos servem para todo usuário; confirmar antes de incluí-los.

## 2. Escolha e configuração da stack Spring

1. Consultar a documentação oficial atual de Spring Boot, Spring AI MCP, Spring Security OAuth2 Resource Server, Actuator e JaCoCo. Verificar a matriz de compatibilidade Spring Boot/Spring AI/Java e selecionar o transporte MCP e o starter Web correspondente; não escolher MVC/WebFlux isoladamente se o starter MCP determinar a stack. Anotar URLs consultadas, versões e data no plano. Não reaproveitar os números de versão de exemplos antigos de scaffold sem confirmar que ainda são suportados.
2. Configurar Maven com Spring Boot parent/BOM e BOM Spring AI compatíveis, seguindo a documentação oficial vigente. Incluir somente as dependências necessárias para MCP server, starter Web compatível, Security OAuth2 Resource Server se houver bearer JWT, Actuator, validação, testes e JaCoCo. Evitar versão duplicada de dependência gerenciada, conflito de BOM e mistura acidental de MVC com WebFlux. Usar `spring-boot-maven-plugin` e Maven Wrapper; não adicionar JPA, driver JDBC, Flyway ou camada de persistência apenas porque uma DDL foi fornecida. A DDL serve para compreender e validar o contrato, salvo requisito explícito de acesso a banco.
3. Implementar a configuração de segurança com as APIs suportadas pela versão Spring escolhida (por exemplo, bean `SecurityFilterChain` para stack servlet), sem APIs depreciadas ou a antiga `WebSecurityConfigurerAdapter`. Definir explicitamente autorização das rotas MCP, REST e Actuator; revisar os endpoints reais do transporte e não deixar o endpoint MCP desprotegido por erro de matcher. Health público somente se política e requisito confirmarem. Não desabilitar segurança em configuração versionada.
4. Distinguir os papéis OAuth/OIDC antes de coletar configuração: (a) como **Resource Server**, a aplicação valida tokens Bearer recebidos — normalmente configura `issuer-uri`/JWK e não precisa de `client-id` nem segredo de cliente; validar `audience` se a política do realm exigir, com configuração apropriada; (b) como **OAuth2 Client**, a aplicação obtém tokens para chamar APIM/serviços — client ID e segredo são necessários e o segredo deve ser externalizado; (c) pode haver os dois papéis. Perguntar qual modo é necessário ou derivá-lo de requisito explícito; nunca exigir `client-id`/segredo sem uso. A URL informada deve ser o issuer compatível com o `iss` do token, não presumir formato de URL de realm antigo. Não registrar tokens.
5. Propriedades externas em `application.properties` ou `application.yml`: `server.port`; `spring.application.name`; `spring.security.oauth2.resourceserver.jwt.issuer-uri` (quando Resource Server); propriedades de audience/client registration apenas quando requeridas; `URL_APIM`; `API_KEY_<PREFIXO>` e segredo de cliente como referência de ambiente/secret manager apenas se houver OAuth2 Client. Evitar manter em texto claro propriedades ativas sem valor. Documentar com clareza quais propriedades são obrigatórias por modo.
6. Criar uma aplicação Spring válida com classe `@SpringBootApplication`, estrutura de pacotes, configuração de segurança, cliente APIM, DTOs, enums, exceções e utilitários necessários, além de testes. Criar pacotes de funcionalidade vazios sem inventar endpoints caso não existam insumos.
7. Preferir o mecanismo nativo documentado da integração escolhida para registrar tools e anotações/hints. Se a integração MCP não oferecer hint equivalente, não inventá-lo: documentar a limitação e manter a semântica de somente leitura/destrutividade no desenho e testes.
8. Colocar a classe `@SpringBootApplication` no pacote raiz (ou definir explicitamente o component scan) para que componentes, configurações e tools sejam descobertos. Verificar se catálogo Backstage, Dockerfile, wrapper Maven e scripts Windows são solicitados ou estão claramente no padrão organizacional confirmado. Configurar o artefato executável Spring Boot e o entrypoint `java -jar`; não copiar `Dockerfile` Quarkus nem scripts específicos sem adaptá-los e testá-los.

## 3. Derivações e nomes

Considere `<Prefixo>` em PascalCase (ex.: `ICO` → `Ico`) e `<Dominio>` derivado da tag do Swagger (ou do primeiro segmento de recurso, se não houver tags), em PascalCase e sem acentos.

| Artefato | Padrão | Exemplo |
| --- | --- | --- |
| Classe de tools MCP | `tools/Mcp<Prefixo><Dominio>Tools.java` | `McpIcoCorrespondentesTools` |
| Classe REST | `resource/<Prefixo>Mcp<Dominio>Resource.java` ou `controller/...` se Spring MVC | `IcoMcpCorrespondentesController` |
| Teste das tools | `src/test/.../tools/Mcp<Prefixo><Dominio>ToolsTest.java` | `McpIcoCorrespondentesToolsTest` |
| Teste REST | `src/test/.../resource/...Test.java` | `IcoMcpCorrespondentesControllerTest` |
| Nome da tool | kebab-case, verbo + objeto + filtro | `consulta-correspondentes-por-cnpj` |
| Método Java | camelCase do nome da tool | `consultaCorrespondentesPorCnpj` |
| Postman | `postman/<Prefixo>Mcp<Dominio>Resource.postman_collection.json` | `IcoMcpUnidadeResource.postman_collection.json` |

Uma classe de tools e um controller/resource por domínio/tag. Uma tool por combinação de filtros prevista no Swagger e na spec.

## 4. Funcionalidades (REST + Tools MCP)

- **Specs, Swagger e DDL informados:** ler todos os arquivos antes de gerar código e mapear operações por tag/domínio. Antes de implementar, apresentar ao usuário a lista de tools propostas (nome, operação/path, argumentos) e pedir confirmação. Registrar no plano.
- **Swagger ausente ou não informado:** usar specs e demais documentos para preparar `docs/swagger/openapi.yaml` somente quando sustentarem o contrato. Documentar exclusivamente paths, métodos, parâmetros, schemas e respostas explícitos. Apresentar resumo ao usuário e pedir confirmação antes de implementar.
- **Documentação insuficiente ou conflitante:** pedir detalhes e não gerar a parte afetada até haver resposta explícita. Sem evidências para contrato, não gerar funcionalidade e registrar lacuna. Sem spec, usar descrições do Swagger somente com confirmação do usuário. Sem DDL, não inventar restrições de campo.
- Por padrão, gerar apenas operações de consulta (GET), tools de leitura e chamadas de APIM sem efeitos colaterais. Operações POST/PUT/PATCH/DELETE somente se previstas explicitamente na spec e confirmadas pelo usuário; marcar/documentar a semântica destrutiva usando recursos efetivamente suportados pelo SDK MCP escolhido.
- A URL `URL_APIM` é a base; path da operação deve incluir o prefixo publicado no APIM, conforme contrato. Se não estiver claro, perguntar.
- Implementar as tools usando a API MCP Spring oficialmente selecionada, seguindo a documentação correspondente para descoberta, nomes, descrições, argumentos, tipos, JSON Schema e transporte. Não transliterar exemplos Quarkus de forma mecânica.
- Implementar uma rota REST de diagnóstico por tool somente quando solicitada/padrão confirmado. Essa rota delega para o serviço/tool, sem duplicar regras. Usar validação Jakarta Bean Validation quando compatível e assegurar que as restrições vêm dos insumos.

## 5. Segurança e qualidade de código

- Não registrar tokens, `apikey`, segredo, dados pessoais completos ou parâmetros sensíveis. Redigir logs e incluir testes para mascaramento de CPF/CNPJ/CEP ou campos que a API classificar como sensíveis.
- Não inserir URLs de ambiente, tokens ou API keys no código. Obter integração APIM e credenciais via propriedades externas e variáveis de ambiente/secret manager.
- Validar parâmetros conforme Swagger e DDL; nunca aplicar formato ou tamanho presumido. Codificar parâmetros de URL corretamente e construir requests com APIs HTTP seguras, evitando concatenação manual de query.
- Tratar erros de HTTP, respostas vazias e JSON inválido sem expor conteúdo sensível. Definir tratamento de exceção adequado ao contrato e não capturar/excluir falhas silenciosamente.
- Testar cada classe nova; buscar 100% de cobertura de linhas e branches nas classes geradas quando razoável, reportando explicitamente qualquer exceção e sua justificativa. Não declarar cobertura total sem consultar relatório JaCoCo.

## 6. Testes, Postman e README

- **Tools/serviços**: preferir cliente HTTP mockado (`MockRestServiceServer` para `RestClient`/`RestTemplate`, `WebTestClient`/mock apropriado para WebFlux, ou alternativa documentada) sem depender de APIM real. Verificar método, path, query, headers e corpo; cobrir sucesso, validações inválidas, argumentos opcionais, erros HTTP, resposta vazia/JSON inválido e mascaramento de logs/parâmetros.
- **Controllers/resources REST**: testar status, payload, validações e delegação com `MockMvc` ou `WebTestClient`, conforme stack. Usar testes de slice quando apropriados; testes de contexto/security devem demonstrar rotas públicas e protegidas, rejeição de token ausente/inválido e autorização correta, sem chamar Keycloak ou APIM real. Usar tokens/JWKs de teste ou mocks locais e nunca incluir tokens reais. Não remover filtros de segurança de forma que esconda falhas.
- **Integração MCP**: testar registro/discovery e invocação das tools com a API de teste suportada pela versão escolhida. Verificar o endpoint MCP e transporte real; não afirmar compatibilidade por teste unitário isolado.
- Executar `mvnw test`/`mvnw.cmd test`; examinar `target/site/jacoco/index.html` e confirmar cobertura das classes novas.
- Criar uma coleção Postman por controller/resource com `{{baseUrl}}`, uma requisição por operação REST e exemplos vindos da spec. Configurar Bearer token como `{{token}}` vazio, nunca um token real.
- Atualizar README com stack e versões fixadas, estrutura, setup seguro de variáveis, comandos, endpoint/transporte MCP conforme configuração real, health check Spring Actuator exposto (por padrão `/actuator/health`, se não houver customização), testes/cobertura, build e Docker. A seção **Tools MCP disponíveis** deve listar tool, descrição, endpoint APIM e rota REST quando existir. Não expor detalhes de erro internos ao cliente: respostas de exceção não devem serializar `ex.getMessage()` ou stack trace sem sanitização; manter detalhe técnico apenas em logs seguros e com dados sensíveis mascarados.

## 7. Validação obrigatória

Registrar comandos, exit codes e resultados no plano:

1. Verificar JDK selecionado e versão Maven Wrapper; Java deve atender à versão fixada e às exigências oficiais da stack.
2. Executar `./mvnw test` (Linux/macOS) ou `.\mvnw.cmd test` (Windows). Se wrapper falhar por proxy (HTTP 407), tentar Maven local (`mvn test`) somente se disponível e registrar.
3. Conferir relatório JaCoCo em `target/site/jacoco/index.html` e confirmar cobertura das classes geradas, sem presumir 100%.
4. Executar `./mvnw package` ou `mvn package`. Em Windows, verificar se uma instância da própria aplicação está usando o JAR de destino antes de recompilar; não encerrar processos não relacionados.
5. Iniciar localmente com variáveis de ambiente não secretas e segredos por mecanismo seguro. Validar startup, rota de health real e autenticação das rotas protegidas. Não enfraquecer configuração versionada só para passar teste local. Se o Keycloak não estiver acessível, explicar claramente quais verificações ficaram pendentes; testes isolados com issuer/JWK mockados não substituem validação integrada real.
6. Se Dockerfile for criado/solicitado, conferir imagem e entrypoint específicos de Spring Boot, execução não-root, porta, certificados públicos necessários e ausência de segredos. Fazer build Docker somente se o ambiente permitir.
7. Se scripts Windows de iniciar/parar forem criados, verificar que apontam para o artefato Spring Boot correto, registram PID/logs e encerram apenas o processo pertencente ao projeto; testar ambos ou registrar pendência.

## Resultado esperado

Projeto MCP Spring Boot compilável, com testes passando e cobertura medida; endpoint MCP e health check coerentes com a integração e configuração escolhidas; autenticação/segredos externos corretamente tratados; tools rastreáveis a Swagger/spec/DDL quando insumos forem suficientes ou scaffold sem funcionalidades quando não forem; plano atualizado com histórico completo e decisões.