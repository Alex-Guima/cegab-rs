---
name: solucao-incremental-springboot-microservice
description: Adiciona funcionalidades incrementais a um microsserviço Java Spring Boot existente, em geral criado ou alinhado à skill solucao-springboot-microservice, sem reestruturar o projeto nem copiar APIs, configurações ou dependências Quarkus. Antes de alterar qualquer arquivo, identifica o build Maven ou Gradle, as camadas e os contratos, tratando as convenções existentes como fonte de verdade. Exige o nome do recurso e o caminho absoluto da documentação. Coleta operação, contrato, regras de negócio e integrações sem inventar comportamento ou schema. Implementa, apenas no escopo solicitado, DTOs com Bean Validation, mapeamentos, repositórios parametrizados e sem migrations automáticas, services transacionais, RestControllers e documentação OpenAPI. Deve ser utilizada quando o usuário solicitar a inclusão de endpoint ou regra de negócio em um microsserviço Spring Boot existente; para criar um projeto do zero, deve-se usar solucao-springboot-microservice.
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

# Desenvolvimento Incremental de Funcionalidades em Microsserviços Spring Boot

Esta skill adapta para Spring Boot o fluxo incremental e os padrões de negócio de `solucao-incremental-quarkus-microservice`. O projeto existente é a fonte de verdade para versões, estrutura, convenções e dependências. Substitua somente componentes Java/Quarkus específicos por equivalentes Spring; não reestruture o projeto nem copie APIs, configurações ou dependências Quarkus.

## Logging e segurança obrigatórios

- Classes de produção com métodos explícitos seguem o padrão de logging do projeto com SLF4J (ou `Logger` da abstração usada localmente), logger próprio e identificação da classe quando exigido. Registrar entrada de métodos conforme convenção local; evitar stacktrace/reflection repetido se houver alternativa compatível.
- Não registrar tokens, secrets, senhas, API keys, dados pessoais completos ou parâmetros sensíveis. Não incluir secrets em chat, arquivos versionados, logs, Postman ou linha de comando.
- Client secret jamais deve ser solicitado em chat. Configurar somente por secret manager ou variável de ambiente protegida; arquivos locais ignorados pelo Git podem conter configurações não sensíveis.

## Quando utilizar

- O projeto Spring Boot já existe, criado/alinhado à skill `solucao-springboot-microservice`, e o usuário quer acrescentar endpoint ou regra de negócio sem reestruturar o microsserviço.
- Use para adicionar funcionalidade em camadas, testes, documentação OpenAPI/Postman e validação local.
- Não usar para criar projeto do zero; para isso, recorrer à skill `solucao-springboot-microservice`.

## 1. Fase 1: reconhecimento do projeto existente

Antes de criar ou alterar arquivos, inspecione o repositório e encontre o projeto Spring Boot correto. Não assuma que a raiz do workspace contém o projeto-alvo se houver monorepo.

1. **Build e módulos**: ler `pom.xml` e/ou `build.gradle`/`build.gradle.kts`, Maven/Gradle Wrapper, parent/BOM, `groupId`, `artifactId`, Java release/toolchain, Spring Boot e dependências relevantes. Verificar `settings.gradle*`, propriedades compartilhadas e plugins de teste/cobertura.
2. **Pacotes e camadas**: mapear pacote base e diretórios de `controller/resource`, `dto`, `domain/model`, `repository/dao`, `service`, `exception`, `config` e testes. Seguir convenção existente; não criar segunda cópia de camada nem mover código sem necessidade.
3. **Configuração e segurança**: ler `application.properties`/`application.yml` e variantes locais sem exibir valores sensíveis; identificar porta, context path, profiles, datasource, schema, OIDC, `SecurityFilterChain`, policies, CORS e endpoints Actuator/OpenAPI.
4. **Persistência**: identificar Spring Data JPA/JDBC, Hibernate, `EntityManager`, transaction boundaries, driver/provider, migrations (Flyway/Liquibase) e convenções SQL. Não executar migrations nem modificar schema automaticamente.
5. **Testes**: localizar JUnit 5/JUnit 4, Spring Boot Test, Mockito, MockMvc, fixtures e padrão de cobertura JaCoCo. Reutilizar o framework e as versões já adotadas.
6. **Contrato externo**: localizar coleção Postman existente e especificações OpenAPI/Swagger. Preservar requests, variáveis e scripts atuais; não substituir a coleção inteira.
7. Resumir a estrutura e convenções relevantes, apontando incertezas que afetem o desenho, antes de implementar.

Não acessar bancos, IdP ou endpoints de produção sem autorização explícita. Não executar comandos destrutivos.

## 2. Fase 2: coleta obrigatória dos requisitos

Antes de criar ou alterar código funcional, solicitar os dados ausentes via `vscode_askQuestions` ou diretamente no chat. As quatro perguntas abaixo devem ser feitas; só é obrigatório receber resposta para o nome da funcionalidade e o caminho absoluto da documentação. DDL e pasta do frontend podem ser puladas.

1. **Nome do domínio/recurso**: por exemplo, `Beneficiario`, `Contrato`, `Proposta` ou `Pagamento`.
2. **Caminho absoluto da documentação**: arquivo ou pasta com requisitos, DDL/dicionário, contratos de API, telas, payloads ou regras. Perguntar sempre; não procurar nem presumir documentação em outros diretórios. Se a resposta for genérica ou caminho relativo/incompleto, solicitar novamente o caminho absoluto. Validar o caminho e ler documentos relevantes antes de implementar.
3. **Caminho absoluto da DDL**: perguntar mesmo se a documentação já mostrar tabelas. Pode ser pulado. Se informado, validar existência e conferir tabela/view, colunas, tipos, tamanho, nulabilidade, PK e constraints para objetos usados.
4. **Pasta do frontend relacionado**: perguntar mesmo sem menção a frontend. Pode ser pulada; se informada, validar caminho e inspecionar integrações pertinentes. Alterar frontend somente quando necessário ao requisito e dentro do caminho fornecido.

Depois, coletar o que a documentação não definir e for necessário:

5. **Operação e contrato**: GET/POST/PUT/PATCH/DELETE, rota, parâmetros, headers, payload, respostas e status codes.
6. **Validação e regra de negócio**: campos obrigatórios, tamanhos, limites, formatos, estados permitidos, autorização e efeitos colaterais.
7. **Origem de dados/integrações**: consulta SQL ou repository, serviço externo, transações, paginação/limites, timeout, comportamento vazio/erro e idempotência.
8. **Requisitos adicionais**: compatibilidade retroativa, mensagens, mudança de documentação e restrições de execução, quando não estiverem claros.

Se nome do recurso ou documentação absoluta estiverem ausentes, não iniciar implementação. Solicitar somente os dados ausentes. A ausência da DDL ou do frontend não bloqueia o backend: registrar no resumo que a informação não foi conferida/inspecionada.

## 3. Fase 3: implementação incremental em camadas

Use os pacotes, nomes e abstrações descobertos na Fase 1. Implemente somente o escopo solicitado e o necessário para satisfazer o contrato.

### 3.1 DTOs e validação

- Criar DTOs de request/response conforme padrão existente; usar `record` Java quando compatível com Java configurado e conveniente, sem impor records a projetos que adotem outra convenção.
- Usar Jakarta Bean Validation (`@NotNull`, `@NotBlank`, `@Size`, `@Min`, `@Max`, `@Pattern`) somente conforme regras documentadas e dependências existentes; não adicionar validações inventadas.
- Não expor diretamente entidades JPA como contrato HTTP. Respeitar nullability, tipos, formatos e compatibilidade da API.

### 3.2 Domínio e mapeamentos

- Criar/alterar entidades JPA e mappers somente se a funcionalidade exigir; manter conversão entre entidades, projections e DTOs isolada conforme padrão local.
- Conferir tipos e nulabilidade na DDL quando fornecida. Não presumir nomes de colunas, schema, PK ou estratégia de geração de ID.
- Para resultados de native query ou projection, tratar nulos e conversões de tipos/datas explicitamente e cobrir com testes.

### 3.3 DAO/Repository

- Seguir o mecanismo já usado (Spring Data JPA, JDBC ou `EntityManager`); preferir `JpaRepository` quando atender à necessidade e usar DAO/query nativa quando requisito legado exigir. Não usar Panache.
- Parameterizar todos os valores de SQL/JPA; nunca interpolar entrada controlável na query. Para identificadores dinâmicos inevitáveis, usar allowlist validada.
- Aplicar filtros de tenant/owner/autorização na consulta e transações conforme comportamento existente. Usar limites/paginação quando definidos.
- Não criar migration, habilitar `ddl-auto=create/update`, executar Flyway/Liquibase nem modificar schema sem autorização explícita.

### 3.4 Service

- Concentrar regras e orquestração em services Spring (`@Service`), com dependências injetadas no estilo existente.
- Preservar envelope de resposta existente (`ApiResponse<T>` ou equivalente) e códigos/enum corporativos apenas se fizerem parte das convenções reais do projeto.
- Diferenciar retorno vazio, não encontrado e falha conforme contrato. Encaminhar exceções de negócio ao handler existente; nunca retornar stack trace ou detalhes internos.
- Aplicar `@Transactional` somente conforme a semântica de leitura/escrita e padrão local; preservar limites transacionais atuais.

### 3.5 Controller e OpenAPI

- Criar/alterar `@RestController` conforme padrão Spring MVC encontrado: rotas/verbo explícitos, validação, autorização e delegação ao service.
- Documentar endpoint, parâmetros, schemas, autenticação e status responses com a ferramenta OpenAPI já instalada e compatível com as versões do projeto.
- Respeitar `SecurityFilterChain`, `@PreAuthorize` e policies existentes. Não abrir endpoint como anônimo para facilitar testes; health/docs seguem política de segurança estabelecida.
- Não adicionar endpoint de health artificial nem test seam de produção para obter cobertura. Testar branches através de dependências substituíveis, handlers, fakes ou teste HTTP.

### 3.6 Qualidade e Sonar

Preservar as regras de qualidade aplicáveis da skill-base e traduzi-las a Java/Spring:

1. Usar logger SLF4J próprio nas classes de produção com logging e identificação da classe conforme convenção; não adicionar campos sem uso a records, enums, DTOs imutáveis ou testes sem logging.
2. Registrar entrada de métodos explicitamente implementados conforme padrão corporativo, exceto construtores e membros gerados; evitar reflexão/stacktrace repetido se houver alternativa compatível. Não registrar dados sensíveis.
3. Literais String repetidos três ou mais vezes na mesma classe devem virar `private static final` em `UPPER_SNAKE_CASE`, inclusive dados de testes; reutilizar constantes existentes.
4. Não aninhar ternários; extrair `if/else` ou helper testável e cobrir todos os ramos.
5. Reutilizar constantes existentes e evitar repetir seus valores na mesma classe.
6. Não concatenar mensagens de log ou texto de formatação com `+`; usar placeholders SLF4J e formatadores apropriados.
7. Não suprimir regras Sonar sem justificativa documentada; revisar código de produção e testes antes do build final.

Não alterar contratos públicos existentes fora do escopo; considerar compatibilidade de rota, DTO, status HTTP e comportamento.

## 4. Fase 4: testes automatizados

Adicionar testes ao projeto e framework existentes, normalmente JUnit 5/Spring Boot Test. Reutilizar a estratégia local de mocks, stubs, fixtures e versões de dependências; não adicionar bibliotecas de mocking sem necessidade. Não depender de Keycloak ou banco real em testes unitários.

1. **Service**: retorno com dados; vazio/não encontrado; regras/validações; falhas de DAO/integrador; transação/idempotência quando relevante.
2. **Controller/API**: status/body para sucesso, input inválido, não encontrado e exceções mapeadas. Usar teste unitário ou `MockMvc`/`@WebMvcTest`/`@SpringBootTest` conforme necessidade e infraestrutura existente.
3. **Persistência/mappers**: filtros, parâmetros, conversões, limites e nulabilidade. Testar SQL/provider-specific com banco compatível quando necessário; mocks e banco em memória não comprovam semântica de DB2/Oracle/PostgreSQL.
4. **Segurança**: testar 401/403/sucesso e claims/roles usando suporte de teste Spring Security e tokens/decoders de teste; nunca usar token real. Cobrir issuers separados se funcionalidade usar mais de um.
5. Buscar 100% de linhas e branches no código novo/alterado como meta. Gerar e ler o relatório JaCoCo; declarar cobertura medida e justificar exceções. Nunca afirmar 100% sem evidência.

## 5. Fase 5: atualização de Postman/OpenAPI

- Atualizar coleção existente em `postman/` ou no caminho identificado na Fase 1, preservando pastas, requests, variáveis e scripts. Mesclar somente a funcionalidade nova/modificada; não sobrescrever a coleção inteira.
- Se não existir coleção, informar e pedir confirmação antes de criar uma nova.
- Adicionar método, URL baseada em `{{baseUrl}}`, headers, query/path params ou body e exemplos que correspondam ao contrato. Incluir respostas/status relevantes sem dados reais.
- Em endpoints protegidos, manter placeholder Bearer vazio, sem tokens/secrets. Não gravar credenciais, dados pessoais ou tokens em collection/environment.
- Atualizar OpenAPI usando o pipeline existente e conferir contrato/paths gerados quando aplicável.

## 6. Fase 6: build, reinicialização e validação

Após qualquer alteração de código, executar build/testes, reiniciar a aplicação afetada e validar endpoint e healthcheck, sequencialmente:

1. Identificar módulo, profile, configuração local, porta, comandos existentes e se processo é local/compartilhado. Não assumir que um endpoint health está público.
2. Executar Maven ou Gradle Wrapper conforme o projeto e revisar exit code, por exemplo `mvnw.cmd test`/`mvnw.cmd package` ou `gradlew.bat test`/`gradlew.bat build`; em POSIX usar wrapper correspondente. Gerar/inspecionar JaCoCo conforme configuração. Diferenciar falha introduzida de falha preexistente.
3. Reiniciar usando `start.ps1`/`stop.ps1` ou perfil local existente. Se não houver mecanismo conhecido ou o processo parecer compartilhado, pedir autorização antes de encerrar/iniciar processos. Nunca matar todos `java.exe`; validar PID e linha de comando do JAR deste projeto. Não criar scripts novos sem pedido.
4. Validar healthcheck local real e chamar endpoint criado/modificado com payload não sensível. Conferir status/contrato e autenticação. Não contornar segurança; usar token local de teste sem expô-lo. Se DB/IdP estiver indisponível, registrar a validação pendente sem remover segurança.
5. Encerrar somente o processo iniciado para validação, quando aplicável, e confirmar estado final.

## Resumo final

Informar arquivos alterados, rotas/contrato, testes executados, cobertura medida, build, validações locais e limitações. Registrar se DDL ou frontend foram pulados, se contrato não pôde ser validado, ou se endpoint protegido não foi exercitado por ausência de IdP/token. Nunca incluir secrets ou dados sensíveis no resumo.