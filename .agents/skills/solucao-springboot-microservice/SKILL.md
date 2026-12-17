---
name: solucao-springboot-microservice
description: Cria a estrutura inicial (scaffold) de um novo microsserviço Java Spring Boot segundo a arquitetura corporativa em camadas derivada do XPTO-BACKEND, adaptada da skill solucao-microservice-quarkus sem reaproveitar APIs, dependências ou scripts Quarkus. Valida antes uma pasta de destino inexistente ou vazia, sem sobrescrever conteúdo. Coleta o nome, a versão do Java, o pacote base e groupId, a porta HTTP, o issuer OIDC (intranet e, se houver, internet), o fluxo Resource Server ou OAuth2 Client, o banco (URL JDBC, driver e dialect), o JDK local, o domínio inicial, a documentação, a DDL e o OpenAPI. Nunca solicita nem grava segredos, que ficam em variáveis seguras. Gera controllers REST, services transacionais, DAOs ou repositórios Spring Data, entidades, DTOs, ApiResponse e handlers de exceção. Valida o resultado por build, cobertura, execução e health check. Deve ser utilizada quando o usuário solicitar a criação de um novo microsserviço Spring Boot no padrão XPTO-BACKEND.
argument-hint: 'Nome do projeto, Java, pacote base, porta HTTP, issuer OIDC, banco/DDL, caminho da JDK e documentação da funcionalidade'
user-invocable: true
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  role: arquitetura
  team: newproject
---

# Scaffold Dinâmico de Microsserviço Spring Boot

Esta skill adapta a arquitetura, a coleta interativa e os requisitos de qualidade da skill `solucao-microservice-quarkus` para **Spring Boot**. Preservar os padrões de negócio e organização em camadas; substituir somente os componentes que dependem do framework/build/hosting. Não copiar APIs, dependências, propriedades, endpoints de diagnóstico nem scripts Quarkus.

A skill não inclui template/script de projeto. Gerar os arquivos durante a execução com Spring Initializr oficial ou por criação direta, conferindo as versões e APIs na documentação oficial vigente. Não utilizar versões fixas de exemplos antigos sem verificar compatibilidade com Java escolhido e dependências.

## Regra de nomenclatura

- Nunca citar como exemplo, nem usar como modelo, as siglas `SICLI-micro`, `SIASG-micro` ou `SIABE`/`siabe`.
- Usar exclusivamente `XPTO`/`xpto` em todos os exemplos, placeholders e referências de nome de projeto, sigla, artifactId, pacote, schema, arquivo ou documentação (ex.: `XPTO-BACKEND`, `xpto-micro`, `XPTO-DATAPREV.postman_collection.json`).

## Logging obrigatório

Toda classe de produção com métodos explicitamente declarados deve importar SLF4J, declarar seu logger e `NOMECLASSE` e registrar a entrada de cada método não construtor usando `utils.Constantes.INFO_CLASSE_METODO = "{} - {}"`. Não instrumentar construtores, `record`, `enum`, DTOs imutáveis ou accessors gerados. O método deve ser capturado e logado conforme a convenção do projeto; preferir solução direta sem reflexão/stacktrace repetido se a convenção corporativa permitir. Não registrar tokens, segredos, senhas, API keys, dados pessoais completos nem parâmetros sigilosos.

## Quando utilizar

Use quando o usuário solicitar criar a estrutura de um novo microsserviço Java com Spring Boot, baseado no padrão corporativo XPTO-BACKEND, com camadas Controller/Service/DAO, banco relacional, OIDC, documentação OpenAPI, testes e scripts locais Windows.

## 0. Pré-verificação obrigatória do destino

O nome/sigla do projeto informado na Pergunta 1 será o nome da pasta do projeto. Antes de coletar os demais parâmetros:

1. Obter caminho absoluto da pasta pai; se não informado, perguntar.
2. Determinar destino `<pasta pai>\<nome do projeto>` e verificar arquivos ocultos também (`Test-Path`, `Get-ChildItem -Force`).
3. Se destino não existir, criar e prosseguir. Se existir vazio, prosseguir. Se existir com qualquer arquivo/pasta (inclusive `.git`), não sobrescrever nem mesclar; responder exatamente: **"Não é possível criar a estrutura, porque ela está criada, então informe outra pasta sem arquivos e sem subpastas."** Aguardar novo nome/caminho e repetir a verificação.

## 1. Coleta interativa obrigatória

Antes de gerar arquivos, perguntar todos os dados ainda ausentes. Perguntas podem ser enviadas em uma coleta organizada; respostas marcadas como opcionais podem ser puladas. O destino deve ser validado primeiro conforme a Seção 0.

1. **Nome/sigla do microsserviço**: será o nome da pasta. Pergunta: **"Qual é o nome ou sigla do novo microsserviço? Ele será o nome da pasta do projeto. (ex.: XPTO-BACKEND, XPTO-micro, xpto-micro)"**
2. **Target Java**: coletar versão escolhida (por exemplo 17 ou 21) e confirmar compatibilidade com a versão Spring Boot selecionada. Não assumir versão fixa; verificar suporte oficial vigente.
3. **Prefixo/pacote base Java e groupId**: perguntar explicitamente, sugerindo `br.com.imac.` para confirmação ou alteração. Normalizar ponto final e derivar `${PACKAGE_PREFIX}.${PROJECT_ID}.api` somente após confirmação.
4. **Porta HTTP**: perguntar explicitamente, sem default silencioso; validar número 1024–65535.
5. **Issuer/URL OIDC**: perguntar se o serviço será Resource Server validando JWT recebido. Coletar o issuer real compatível com claim `iss` e confirmar se audience/roles específicas são exigidas. Validar URL absoluta HTTPS, exceto ambiente local expressamente confirmado.
6. **Fluxo OAuth/OIDC e client IDs/secrets**: distinguir Resource Server (validação de JWT normalmente não exige client ID/secret) de OAuth2 Client (client ID/secret necessários para obtenção de token em chamada de saída). Perguntar apenas os valores aplicáveis. Nunca solicitar, ecoar, gravar ou registrar secrets no chat, arquivo, comando ou log. Orientar usuário a fornecer secret por secret manager/ambiente protegido; manter referência como `${OIDC_CLIENT_SECRET}`. Se houver segundo issuer/realm (ex.: Internet além de Intranet), confirmar qual API/path utiliza cada issuer e como será feita a resolução; não simplesmente declarar dois issuers numa propriedade única.
7. **URL JDBC**: perguntar, opcional, sem reutilizar host/schema do projeto de referência. Validar prefixo de acordo com DB selecionado, sem user/password embutidos. Se faltar schema, perguntar se deve ser incluído e usar variável segura/configurada quando adequado.
8. **Dialect Hibernate**: perguntar, opcional; confirmar compatibilidade com banco e versão Hibernate. Preferir autodetecção quando apropriada e sustentada pelo provider, sem adicionar uma configuração redundante.
9. **Driver JDBC**: perguntar, opcional; garantir alinhamento com DB e dependência JDBC escolhida.
10. **JAVA_HOME/JDK local**: perguntar caminho completo explicitamente para `start.ps1`; validar existência de `bin\java.exe` e versão. Não inferir diretórios locais fixos.
11. **Domínio/recurso inicial**: perguntar para definir funcionalidade inicial.
12. **Pasta/arquivo absoluto de documentação**: perguntar sempre; a resposta pode ser “não possuo”. Se informado, validar existência, ler materiais relevantes antes das classes de domínio. Não procurar/inferir documentação em outros diretórios.
13. **Pasta/arquivo DDL**: perguntar sempre mesmo que specs citem tabelas; pode ser pulada. Se fornecida, validar e conferir tabelas/colunas, tipo, comprimento, nulidade, PK e constraints para objetos usados.
14. **OpenAPI/Swagger existente**: perguntar caminho. Se ausente, deriva-se contrato apenas de material explícito e exige confirmação do usuário antes de gerar documentação/código.
15. **OIDC Internet (se aplicável)**: perguntar issuer, audience/roles e paths associados. Client registration e secret só se o serviço inicia fluxo OAuth2 Client; nunca pedir secret em texto claro.
16. **PackageId, Sonar, catálogo e convenções**: apresentar os valores derivados (projeto, repositório, e-mail, owner) como propostas, nunca como defaults irrevogáveis, e obter confirmação.

Se qualquer valor necessário faltar, perguntar antes de gerar. Dados opcionais omitidos não devem resultar em valores inventados. Secrets devem ser configurados externamente; `application-local.properties` pode manter configurações locais **não secretas** e deve ser gitignored. Não incluir valor secreto literal, mesmo que o usuário o forneça.

### Regra do datasource

- Perguntar DB kind, JDBC URL, driver e username; password nunca é solicitada por chat e deve ser fornecida como variável segura (`DB_PASSWORD` ou secret manager).
- Se configuração completa e necessária, registrar no `application.properties` propriedades ativas referenciando variáveis (`${DB_KIND}`, `${DB_USER}`, `${DB_PASSWORD}`, `${DB_JDBC_URL}`) e usar dependência/provider alinhado ao banco. Se incompleta/opcional, manter bloco de exemplo todo comentado ou a configuração condicional explicitamente não ativa. Nunca inserir credenciais literais.
- Bancos suportados pelo padrão de referência: DB2, PostgreSQL e Oracle. Verificar driver/provider, coordenadas e licença/disponibilidade no repositório corporativo atual. Não inventar versões nem adicionar simultaneamente drivers não usados.
- Definir `spring.jpa.hibernate.ddl-auto=none` ou equivalente seguro para impedir alteração automática do schema, a menos que o usuário peça explicitamente estratégia diferente; não habilitar SQL/bind logging em produção, pois pode expor dados.

### Regra do Hibernate/JPA

- Perguntar pacote de entidades e dialect quando necessários. O pacote deve ser coerente com `${PACKAGE_PREFIX}.${PROJECT_ID}.api.domain.model`.
- Preferir Spring Data JPA (`JpaRepository`) quando atende ao uso; usar `EntityManager`/native query quando requisito legado exigir. Não usar Panache.
- Configurar transações com `org.springframework.transaction.annotation.Transactional`. Configuração de timeout, pool, schema e estratégia DDL deve seguir propriedade Spring/Hibernate vigente e documentação oficial.

### Regra de OIDC/Security

- Para API protegida por JWT, usar Spring Security OAuth2 Resource Server e `issuer-uri`/JWK, validando assinatura, issuer, expiração e audience quando exigida. OIDC issuer/JWKS não requer, por padrão, secret de client para validar bearer tokens.
- Só configurar OAuth2 Client/client secret se aplicação realmente precisar obter token para chamada de saída; segredo sempre em ambiente/secret manager.
- Usar configuração suportada na versão escolhida (por exemplo, bean `SecurityFilterChain` para servlet). Não usar `WebSecurityConfigurerAdapter`, APIs depreciadas, nem abrir `/api/**` inadvertidamente.
- Mapear roles do token para `GrantedAuthority` explicitamente conforme os claims reais do Keycloak (por exemplo, roles de realm/client), se autorização por role for necessária. Não assumir que os roles do Keycloak são convertidos automaticamente pelo default de scopes do Spring Security; testar role permitida e negada.
- Se houver dois issuer/realms, implementar estratégia explícita de resolução por issuer/rota compatível com Spring Security, com allowlist fixa dos issuers aprovados e testes; nunca aceitar issuer arbitrário do request. Proteger documentação OpenAPI/Swagger conforme política confirmada; health Actuator só é público se aprovado.

## 2. Derivações

| Conceito | Variável | Regra |
|---|---|---|
| Nome do projeto | `${PROJECT_NAME}` | Resposta do usuário; nome da pasta |
| ID de projeto | `${PROJECT_ID}` | Forma lowercase validada do nome/sigla |
| Sigla uppercase | `${PROJECT_UPPER}` | Forma uppercase |
| Prefixo Java | `${PACKAGE_PREFIX}` | Informado e confirmado |
| Pacote base | `${BASE_PACKAGE}` | `${PACKAGE_PREFIX}.${PROJECT_ID}.api` |
| Caminho Java | `${PACKAGE_PATH}` | Pacote com `.` convertido para `/` |
| Java release | `${JAVA_VERSION}` | Versão escolhida, compatível com Spring Boot |
| Porta | `${HTTP_PORT}` | Valor confirmado |
| GroupId Maven | `${GROUP_ID}` | Prefixo e projeto confirmados |
| ArtifactId | `${ARTIFACT_ID}` | `<project-id>-micro`, após confirmação |
| Schema | `${DB_SCHEMA}` | Informado pelo usuário ou documentado, nunca presumido como nome de projeto sem confirmação |
| PID/log | `${PID_FILE}`, `${OUT_LOG_FILE}`, `${ERR_LOG_FILE}` | Prefixados por id do projeto |
| Postman | `${POSTMAN_FILE}` | `postman/${PROJECT_UPPER}.postman_collection.json` |

## 3. Estrutura canônica

Criar a estrutura adaptada ao Spring Boot, sem copiar arquivos Quarkus:

```text
<projeto>/
├── .mvn/wrapper/
├── postman/${PROJECT_UPPER}.postman_collection.json
├── src/main/java/${PACKAGE_PATH}/${PROJECT_ID}/api/
│   ├── domain/
│   │   ├── dao/                 # DAO/repositories; Spring Data JPA ou EntityManager
│   │   ├── exception/           # Exceções + @RestControllerAdvice
│   │   ├── model/               # Entidades JPA e mappers
│   │   └── service/             # Regras, orquestração e @Transactional
│   ├── dto/                     # DTOs Request/Response
│   ├── enums/                   # enums de domínio/status
│   ├── resource/                # controllers REST Spring MVC
│   ├── retorno/                 # ApiResponse<T>
│   └── utils/                   # constantes e utilitários
├── src/main/resources/
│   ├── application.properties
│   └── application-local.properties # somente configuração local não secreta; gitignored
├── src/test/java/${PACKAGE_PATH}/${PROJECT_ID}/api/
│   ├── domain/{dao,exception,model,service}/
│   ├── resource/
│   └── retorno/
├── .dockerignore
├── .gitignore
├── Dockerfile
├── mvnw / mvnw.cmd
├── pom.xml
├── README.md
├── start.ps1
└── stop.ps1
```

Não gerar camada ou dependência de persistência se projeto de API não acessar DB, salvo pedido explícito.

## 4. Implementação Spring Boot

### 4.1 Maven

- Gerar Maven project JAR executável com Spring Boot parent/BOM compatível ao Java informado. Confirmar versões atuais oficiais antes de fixar; incluir `spring-boot-maven-plugin` e Maven Wrapper.
- Dependências mínimas, conforme necessidade: Spring Web MVC, Spring Data JPA, Bean Validation, Spring Security OAuth2 Resource Server (se JWT), OAuth2 Client (somente se houver fluxo cliente), Actuator, springdoc OpenAPI se aprovado/compatível, driver JDBC escolhido, Spring Boot Test, Security Test e JaCoCo. Não incluir Quarkus, CDI, MicroProfile, Panache ou extensões não utilizadas.
- Configurar JaCoCo para XML/HTML e integração Sonar. Não afirmar compatibilidade de versão sem validar build.

### 4.2 application.properties

Usar propriedades Spring, não `quarkus.*`. Base sugerida, parametrizada e apenas com itens confirmados:

```properties
spring.application.name=${PROJECT_NAME}
server.port=${HTTP_PORT}
server.servlet.context-path=/api
spring.jpa.hibernate.ddl-auto=none
spring.jpa.open-in-view=false
spring.datasource.url=${DB_JDBC_URL:}
spring.datasource.username=${DB_USER:}
spring.datasource.password=${DB_PASSWORD:}
spring.security.oauth2.resourceserver.jwt.issuer-uri=${OIDC_ISSUER_URI:}
management.endpoints.web.exposure.include=health
management.endpoint.health.probes.enabled=true
```

Ajustar ou omitir datasource/OIDC se não houver configuração completa. Não deixar valor sensível literal; não manter placeholder com fallback inseguro (por exemplo, `secret`, `senha`, issuer de produção inventado). `server.servlet.context-path` é apenas para Spring MVC servlet; ajustar authorization matchers, OpenAPI e Actuator à rota efetiva. Não prefixar `/api` também em cada controller se o context path já fizer isso. CORS deve ser restrito a origens/métodos/headers aprovados; nunca wildcard com credenciais.

Usar `application-local.properties` apenas para valores locais não sensíveis, incluído no `.gitignore`; segredo fica sempre fora do arquivo. Propriedades locais específicas não podem substituir silenciosamente configurações de produção.

### 4.3 Camadas e contratos

- `ApiResponse<T>` em `retorno`: manter envelope do padrão de referência com resultado, mensagem genérica segura, quantidade, timestamp e dados. Não devolver exception message/stack trace ao cliente.
- `ResultadoConsulta`: enum de sucesso/erro e códigos corporativos confirmados. Não inventar códigos/mensagens não previstos.
- Controllers (`@RestController`, `@RequestMapping`): rota REST documentada, validação de input e delegação ao service. Evitar regra de negócio no controller.
- Services (`@Service`): regras, validações e transações `@Transactional`; delegar persistência ao DAO/repository.
- Persistência: Spring Data repository ou DAO com `EntityManager`; parameterizar todas as consultas. Para native SQL, testar parâmetros e conversões de DB2/PostgreSQL/Oracle. Mapear campos/tipos contra DDL.
- Exceptions: `@RestControllerAdvice` e handlers tipados para validação, não encontrado, persistência e falha interna; HTTP status e corpo coerentes, logs sem segredos.
- Health: preferir Spring Boot Actuator; mapear `/actuator/health` e probes conforme configuração. Criar health controller próprio somente se requisito pedir. Não copiar SmallRye `/q/health` nem `@Path` JAX-RS.
- OpenAPI/Swagger UI: usar dependência Springdoc compatível com Spring Boot escolhido quando aprovada; documentar paths, schemas, segurança e exemplos. Confirmar rotas geradas, não pressupor `/q/openapi` ou `/q/swagger-ui`.

### 4.4 Scripts Windows

Gerar `start.ps1` e `stop.ps1` como par, adaptados ao JAR Spring Boot:

- `start.ps1`: verificar Java/JAVA_HOME e versão selecionada, wrapper e configuração; executar `mvnw.cmd clean package` com exit code validado; iniciar `java -jar target\${ARTIFACT_ID}-*.jar`, redirecionar stdout/stderr para logs do projeto, gravar PID em arquivo nomeado e aguardar healthcheck real com timeout e `curl.exe --noproxy "*"` ou chamada HTTP sem proxy local.
- `stop.ps1`: localizar processos pela linha de comando do JAR absoluto deste projeto, comparar PID registrado antes de encerrar, nunca matar todos os java.exe; limpar PID obsoleto e aguardar parada com timeout, retornando exit code de falha se processo persistir.
- Evitar assumir rota de health; ler configuração efetiva gerada. Não expor variáveis secretas em output.

### 4.5 .gitignore, Dockerfile e README

- `.gitignore`: `target/`, Maven wrapper jar se política adotada, `application-local.properties`, `.env*`, `*.log`, PID/logs do projeto, `start.ps1`/`stop.ps1` se política corporativa assim exigir, IDE artifacts, sistema operacional e temporários. Não ignorar por padrão arquivos fonte úteis `.vscode/` sem preservar configurações necessárias.
- Dockerfile: multi-stage Java/Spring Boot, Java runtime compatível, porta e JAR corretos, usuário não-root quando possível, sem copiar secrets; build opcional, só se solicitado/confirmado.
- README: Java e Spring Boot escolhidos, Maven Wrapper, env vars seguras, comandos build/run/stop, DB/DDL, OIDC, rotas reais (REST, OpenAPI, Actuator), coleção Postman e cobertura.

### 4.6 Padrões Sonar

Preservar regras de qualidade aplicáveis da skill-base:

1. Logger SLF4J e `NOMECLASSE` em classes de produção com logging; não adicionar logger a `record`, `enum`, DTO imutável, classe de teste sem logging ou classe simples sem necessidade.
2. Entradas de método logadas conforme padrão corporativo, exceto construtores e métodos gerados; evitar reflexão/stacktrace por chamada se regra permitir. Não logar dados sensíveis.
3. Literais String usados 3+ vezes numa classe devem virar `private static final` em `UPPER_SNAKE_CASE`; inclui testes e dados de massa.
4. Nunca aninhar ternários; extrair `if/else` ou método nomeado e cobrir ramos.
5. Reutilizar constantes existentes; não repetir valores já constantes na mesma classe.
6. Não concatenar mensagens de log/formatadas com `+`; usar placeholders SLF4J ou especificadores de formato.
7. Não suprimir regras Sonar sem justificativa documentada; revisar classes de produção e testes antes do build final.

## 5. Testes e validação

- Criar testes JUnit 5 com Spring Boot Test; preferir testes unitários sem subir contexto para Services/DAOs, `@WebMvcTest`/MockMvc para controllers e testes de integração delimitados para security/JPA. Usar mocks/stubs apropriados ao padrão do repositório; não chamar Keycloak ou banco real em unit tests.
- Testar APIResponse, mappers, validações, handlers de exceção e retornos HTTP; cobertura de linhas e branches de 100% como meta nas classes geradas, conferida no JaCoCo. Se não atingível, declarar cobertura observada e motivo.
- Testar security: sem token 401, token inválido 401, roles/audience indevidas 403 e token válido autorizado, usando decoder/JWK de teste sem token real. Cobrir issuer internet/intranet separadamente se ambos implementados.
- Testar DAOs contra DDL e queries parameterized; mocks não devem mascarar incompatibilidade óbvia entre SQL e schema.
- Validar coleção Postman: `{{baseUrl}}`, requests derivados da documentação, Bearer placeholder vazio, nenhuma credencial real.

Após gerar:
1. Confirmar properties configuradas, versões e paths; confirmar inexistência de segredos e que `/api` não foi duplicado no context path + controller.
2. Executar `mvnw.cmd clean package` a partir do PowerShell no Windows (ou `./mvnw clean package` em Linux/macOS); validar `$LASTEXITCODE`. Se proxy impedir wrapper e Maven local existir, executar `mvn clean package` e registrar.
3. Conferir JaCoCo HTML/XML e 100% onde requerido; revisar testes e Sonar smells configurados.
4. Iniciar com `start.ps1` no Windows; verificar rota Actuator/health e autenticação REST. Se IdP ou banco real indisponível, registrar quais validações ficaram pendentes; não remover segurança nem usar dependências reais de produção nos testes.
5. Parar com `stop.ps1` no Windows; confirmar processo encerrado e PID removido.

## Resultado esperado

Microsserviço Java Spring Boot construído no destino validado, com arquitetura em camadas, configuração Spring válida, integração OIDC/DB conforme respostas e sem segredos versionados, documentação/coleção alinhadas ao contrato, testes e cobertura verificados, scripts locais funcionais e nenhuma alteração não autorizada no destino.