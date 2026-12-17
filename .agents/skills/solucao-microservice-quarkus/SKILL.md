---
name: solucao-microservice-quarkus
description: >-
  Cria a estrutura completa de um novo microsserviço Java Quarkus 3.30+ segundo a arquitetura corporativa de referência do XPTO-BACKEND, em camadas: resource, service, DAO, model, DTOs em records, envelope ApiResponse, enums, exception mappers e utils. Valida antes uma pasta de destino inexistente ou vazia e nunca sobrescreve conteúdo. Coleta interativamente o nome do projeto, a versão do Java (17, 21 ou 24), o prefixo de pacote, a porta HTTP, o caminho da JDK, o domínio inicial, a documentação e a DDL. Segredos são pedidos só no chat e gravados apenas em application-local.properties, nunca em arquivos versionados. Gera os scripts start.ps1 e stop.ps1 com PID e logs próprios, além de .gitignore, Dockerfile, README e coleção Postman. Aplica logging SLF4J padronizado e as regras Sonar e exige 100% de cobertura de testes. Valida o resultado por build Maven, execução e health check. Deve ser utilizada quando o usuário solicitar a criação de um novo microsserviço Quarkus no padrão XPTO-BACKEND.
argument-hint: 'Nome do projeto (ex: XPTO-BACKEND), versão do Java (ex: 21, 24, 17), prefixo do pacote (ex: br.com.imac.), porta HTTP (ex: 8083), URL OIDC (ex: https://www.des.xpto/auth/realms/intranet), secret OIDC, URL JDBC (ex: jdbc:postgresql://host:5432/BANCO:currentSchema=SCHEMA;), dialect Hibernate (ex: org.hibernate.dialect.PostgreSQLDialect), driver JDBC (ex: org.postgresql.Driver) e caminho da JDK (ex: C:\\software\\jdk-21)'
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


# Scaffold Dinâmico de Microsserviço Quarkus (Baseado em XPTO-BACKEND)

Esta skill guia e automatiza a criação interativa e dinâmica da estrutura completa de desenvolvimento de um novo microsserviço Java com **Quarkus 3.30+**, orientado aos padrões corporativos.

## Regra de Nomenclatura de Referência (obrigatória)

- **Nunca** citar como exemplo, nem usar como modelo de referência, as siglas `SICLI-micro`, `SIASG-micro` ou `SIABE` / `siabe`.
- Todos os exemplos, placeholders e referências de nome de projeto, sigla, artifactId, pacote, schema, arquivo ou documentação devem usar exclusivamente `XPTO` / `xpto` (ex.: `XPTO-BACKEND`, `xpto-micro`, `XPTO-DATAPREV.postman_collection.json`).

## Logging obrigatório

Toda classe com método explicitamente declarado deve importar `utils.Constantes`, declarar seu próprio logger SLF4J e `NOMECLASSE`, e iniciar cada método não construtor com a captura dinâmica de `nomeMetodo` e `logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo)`. Crie `Constantes.INFO_CLASSE_METODO = "{} - {}"`. Não instrumente construtores, `record`, `enum`, DTOs imutáveis ou accessors gerados pelo compilador.

Ela utiliza como modelo de referência arquitetural e de qualidade o **`XPTO-BACKEND`**, **solicitando dinamicamente ao usuário o nome do novo projeto, a versão do Java e o prefixo do pacote corporativo (ex: `br.com.imac.`)**, parametrizando e substituindo todas as ocorrências de `XPTO-BACKEND` / `XPTO`.

---

## Quando Utilizar Esta Skill

- Quando o usuário solicitar:
  - *"Criar estrutura de desenvolvimento de projeto"*
  - *"Criar novo microsserviço baseado no xpto-backend"*
  - *"Scaffold dinâmico de projeto Quarkus"*
  - *"Novo projeto Java (21, 24, etc.) com camadas Resource, Service, DAO, DTO, ApiResponse"*
  - *"Gerar esqueleto de projeto substituindo o nome XPTO-BACKEND"*

---

## 0. Pré-verificação Obrigatória: Pasta do Projeto (Nome Informado na Pergunta 1)

A resposta à pergunta **"Qual é o nome ou sigla do novo microsserviço?"** (Seção 1, item 1) é o **nome da pasta do projeto**. Antes de executar qualquer outro passo desta skill, o agente **DEVE**:
1. Obter o caminho **absoluto** da pasta pai onde a pasta do projeto será criada. Se o usuário não o informou, perguntar antes de prosseguir. O destino final é `<pasta pai>\<nome informado>`.
2. Verificar o destino (ex.: `Test-Path -LiteralPath <destino>` e, se existir, `Get-ChildItem -Force -LiteralPath <destino>`), incluindo arquivos e pastas ocultos.
   - Se a pasta **não existir**, criá-la (ex.: `New-Item -ItemType Directory -Path <destino>`) e prosseguir para a Seção 1.
   - Se a pasta **existir e estiver vazia** (sem arquivos e sem subpastas), prosseguir para a Seção 1.
   - Se a pasta existir e contiver **qualquer arquivo ou subpasta** (ex.: `pom.xml`, `src/`, `mvnw`, `.git`), **NÃO** criar, sobrescrever nem alterar nada e responder exatamente:
     > Não é possível criar a estrutura, porque ela está criada, então informe outra pasta sem arquivos e sem subpastas.
   - Aguardar um novo nome de projeto e repetir esta verificação até obter uma pasta inexistente (criada pelo agente) ou vazia.

---

## 1. Passo Inicial Obrigatório: Coleta Interativa (Nome do Projeto, Domínio/Recurso, Documentação, Java, Pacote, Porta, OIDC, Banco e JDK)

Antes de gerar qualquer arquivo ou pasta, o agente **DEVE OBRIGATORIAMENTE** verificar se o usuário já forneceu:
1. **Nome ou sigla do projeto** (ex: `XPTO-BACKEND`, `xpto-micro`); também é o nome da pasta do projeto, validada e criada conforme a **Seção 0**.
2. **Versão do Java** (ex: `21` [LTS corporativo], `24` [referência do XPTO-BACKEND], `17` [LTS]).
3. **Prefixo do Pacote Corporativo / GroupId Base** (ex: `br.com.imac.` ou `br.com.imac`). O agente **DEVE SOLICITAR EXPLICITAMENTE** esse valor para o usuário, sugerindo `br.com.imac.` como padrão para confirmação ou alteração.
4. **Porta HTTP da aplicação** (`quarkus.http.port`, ex: `8083`). O agente **DEVE SOLICITAR EXPLICITAMENTE** esse valor ao usuário e **NÃO** deve assumir um valor padrão silenciosamente.
5. **URL do servidor OIDC** (`quarkus.oidc.auth-server-url`, ex: `https://www.des.xpto/auth/realms/intranet`). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário (pergunta obrigatória, resposta opcional, ver a **Regra do OIDC**) e **NÃO** deve assumir um valor padrão silenciosamente.
6. **Secret do client OIDC** (`quarkus.oidc.credentials.secret`). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário (pergunta obrigatória, resposta opcional, ver a **Regra do OIDC**) e **NUNCA** deve reutilizar a secret do XPTO-BACKEND nem inventar um valor.
7. **URL JDBC do banco de dados** (`quarkus.datasource.jdbc.url`, ex: `jdbc:postgresql://host:5432/BANCO:currentSchema=SCHEMA;`). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário (pergunta obrigatória, resposta opcional, ver a **Regra do Datasource**) e **NÃO** deve reutilizar o host/porta do XPTO-BACKEND nem assumir um valor padrão silenciosamente.
8. **Dialect do Hibernate ORM** (`quarkus.hibernate-orm.dialect`, ex: `org.hibernate.dialect.PostgreSQLDialect`) (pergunta obrigatória, resposta opcional, ver a **Regra do Hibernate**). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário, mas o usuário **PODE** pular a resposta, e **NÃO** deve assumir um valor padrão silenciosamente.
9. **Driver JDBC** (`quarkus.datasource.jdbc.driver`, ex: `org.postgresql.Driver`). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário (pergunta obrigatória, resposta opcional, ver a **Regra do Datasource**) e **NÃO** deve assumir um valor padrão silenciosamente.
10. **Caminho da JDK local** (`JAVA_HOME` usado pelo `start.ps1`, ex: `C:\software\jdk-21`). O agente **DEVE SOLICITAR EXPLICITAMENTE** esse valor ao usuário e **NÃO** deve assumir nenhum diretório fixo (ex.: `C:\caixa\software`) nem tentar descobri-lo silenciosamente.
11. **Nome do Domínio / Recurso Inicial** (ex.: `Beneficiario`, `Contrato`, `Proposta`, `Pagamento`). O agente **DEVE SOLICITAR EXPLICITAMENTE** esse valor para definir o primeiro recurso funcional do microsserviço.
12. **Path Completo da Documentação de Referência** (pergunta obrigatória, resposta opcional): caminho **absoluto** (ex.: `C:\caminho\completo\_sdd\<Funcionalidade>`) da pasta ou arquivo com requisitos, DDL, contratos de API, telas, exemplos de payload e outros artefatos da funcionalidade inicial. O agente **DEVE SEMPRE PERGUNTAR** esse path completo, mas o usuário **PODE** pular a resposta.
   - O agente **NÃO DEVE** procurar, inferir ou presumir a localização da documentação; utiliza apenas o path que o usuário informar.
   - Se informado, o agente deve ler os documentos relevantes antes de criar as classes funcionais.
   - Se o usuário responder de forma genérica (ex.: *"leia a documentação"*) ou informar um caminho relativo/incompleto, o agente deve solicitar novamente o path absoluto, aceitando também que o usuário pule a pergunta.
   - Se o usuário pular a resposta, o agente prossegue com a criação da estrutura, cria as classes funcionais apenas com o domínio/recurso informado e registra no resumo final que a estrutura não foi conferida contra a documentação de referência.
13. **Path Completo da DDL do Banco** (pergunta obrigatória, resposta opcional): caminho **absoluto** do arquivo ou pasta com a DDL (ex.: `C:\caminho\completo\_sdd\database\<BANCO>.ddl`). O agente **DEVE SEMPRE PERGUNTAR**, mesmo que a documentação de referência já cite tabelas ou colunas, mas o usuário **PODE** pular a resposta.
   - Se informado, o agente deve validar que o caminho existe (pedindo novamente se for relativo/inválido) e conferir, para cada tabela/view usada, nomes de colunas, tipos, tamanhos, nulidade e chave primária, ajustando schema, DAO, validações e valores padrão de INSERT/UPDATE (colunas `NOT NULL`).
   - Se não informado, o agente prossegue com a documentação de referência (dicionário de dados) e registra no resumo final que a estrutura não foi conferida contra a DDL.
14. **Datasource — Tipo, Usuário e Senha** (`quarkus.datasource.db-kind`, `quarkus.datasource.username`, `quarkus.datasource.password`) (pergunta obrigatória, resposta opcional): tipo do banco (`db2`, `postgresql` ou `oracle`), usuário e senha. O agente **DEVE SEMPRE PERGUNTAR** esses valores por mensagem direta no chat (a senha é sensível), mas o usuário **PODE** pular a resposta. Aplicar a **Regra do Datasource**.
15. **Pacote das Entidades JPA** (`quarkus.hibernate-orm.packages`, ex: `${PACKAGE_PREFIX}.${PROJECT_ID}.api.domain.model`) (pergunta obrigatória, resposta opcional, ver a **Regra do Hibernate**). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário, mas o usuário **PODE** pular a resposta, e **NÃO** deve assumir um pacote padrão silenciosamente.
16. **Client ID OIDC** (`quarkus.oidc.client-id`, ex: `cli-web-${PROJECT_ID}`) (pergunta obrigatória, resposta opcional, ver a **Regra do OIDC**). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário, mas o usuário **PODE** pular a resposta, e **NÃO** deve reutilizar o client ID do XPTO-BACKEND.
17. **URL do servidor OIDC internet** (`quarkus.oidc.internet.auth-server-url`, ex: `https://logindes.caixa.gov.br/auth/realms/internet`) (pergunta obrigatória, resposta opcional, ver a **Regra do OIDC Internet**). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário, mas o usuário **PODE** pular a resposta, e **NÃO** deve assumir um valor padrão silenciosamente.
18. **Client ID OIDC internet** (`quarkus.oidc.internet.client-id`, ex: `cli-web-internet-${PROJECT_ID}`) (pergunta obrigatória, resposta opcional, ver a **Regra do OIDC Internet**). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário, mas o usuário **PODE** pular a resposta, e **NÃO** deve reutilizar o client ID do SSO de intranet.
19. **Secret do client OIDC internet** (`quarkus.oidc.internet.credentials.secret`) (pergunta obrigatória, resposta opcional, ver a **Regra do OIDC Internet**). O agente **DEVE SEMPRE PERGUNTAR** esse valor ao usuário, mas o usuário **PODE** pular a resposta, e **NUNCA** deve reutilizar a secret do SSO de intranet nem inventar um valor.

### Regra de Interação:
- Se qualquer uma dessas informações **NÃO** tiver sido especificada pelo usuário no prompt inicial:
  - O agente **DEVE PERGUNTAR** ao usuário antes de prosseguir, utilizando a ferramenta `vscode_askQuestions` (se disponível) ou mensagem direta no chat.
  - As perguntas a apresentar:
    1. **Nome do Projeto**: "Qual é o nome ou sigla do novo microsserviço? Ele será o nome da pasta do projeto. (ex.: XPTO-BACKEND, XPTO-micro, xpto-micro)"
       - *Tratamento*: a resposta é validada conforme a **Seção 0** (cria a pasta se não existir; se existir, deve estar vazia). Se a pasta existir com conteúdo, repetir a pergunta com outro nome.
    2. **Versão do Java**: "Qual versão do Java você deseja utilizar no projeto?"
       - Opções sugeridas:
         - `21` (LTS recomendada para produção corporativa)
         - `24` (Versão de referência do XPTO-BACKEND)
         - `17` (LTS legado)
    3. **Prefixo do Pacote Corporativo**: "Qual é o prefixo de pacote corporativo? (padrão sugerido: `br.com.imac.`)"
       - *Tratamento de formatação*: Se informado com ponto final (`br.com.imac.`), o ponto final pode ser preservado ou removido para compor `${PACKAGE_PREFIX}` normalizado (ex: `br.com.imac`).
    4. **Porta HTTP (`quarkus.http.port`)**: "Qual porta HTTP a aplicação deve utilizar (propriedade `quarkus.http.port`)? (ex.: 8083)"
       - *Validação*: deve ser um inteiro entre `1024` e `65535`; se inválida, perguntar novamente.
       - O valor informado é usado em `${HTTP_PORT}` no `application.properties` e nas verificações de saúde do `start.ps1`/README.
    5. **URL do servidor OIDC (`quarkus.oidc.auth-server-url`)**: "Qual é a URL do servidor OIDC/Keycloak (propriedade `quarkus.oidc.auth-server-url`)? (ex.: https://www.des.xpto/auth/realms/intranet) — opcional: deixe em branco para pular."
       - *Validação*: deve ser uma URL `https://` que inclua o realm (`.../auth/realms/<realm>`); se inválida, perguntar novamente.
       - Se informado, o valor vai **apenas** para `application-local.properties`; o `application.properties` referencia `${OIDC_AUTH_SERVER_URL}` (ver a **Regra do OIDC**).
    6. **Secret do client OIDC (`quarkus.oidc.credentials.secret`)**: "Qual é a secret do client OIDC (propriedade `quarkus.oidc.credentials.secret`)? — opcional: deixe em branco para pular. Responda `ENV` para que ela seja lida da variável de ambiente `OIDC_CLIENT_SECRET`."
       - **Esta pergunta DEVE ser feita por mensagem direta no chat**, nunca pela ferramenta `vscode_askQuestions` (dados sensíveis não devem trafegar por formulários de perguntas).
       - *Validação*: se informada, não pode ser vazia; a resposta pode ser pulada (ver a **Regra do OIDC**).
       - *Tratamento seguro do valor*:
         - O `application.properties` (versionado) **NUNCA** deve conter a secret literal; ele referencia `quarkus.oidc.credentials.secret=${OIDC_CLIENT_SECRET}`.
         - Se o usuário informou a secret, gravá-la **apenas** em `src/main/resources/application-local.properties` (`quarkus.oidc.credentials.secret=<valor informado>`), arquivo que consta no `.gitignore`.
         - Se o usuário respondeu `ENV`, não gravar nenhum valor; orientar a definir a variável de ambiente `OIDC_CLIENT_SECRET` antes de iniciar a aplicação.
         - **Não** repetir a secret em respostas do chat, README, logs, coleção Postman ou comandos de terminal.
    7. **URL JDBC (`quarkus.datasource.jdbc.url`)**: "Qual é a URL JDBC do banco de dados (propriedade `quarkus.datasource.jdbc.url`)? (ex.: jdbc:postgresql://host:5432/BANCO:currentSchema=SCHEMA;) — opcional: deixe em branco para pular."
       - *Validação*: deve começar com `jdbc:` e ser compatível com o banco escolhido (`jdbc:db2:`, `jdbc:postgresql:` ou `jdbc:oracle:`); se inválida, perguntar novamente.
       - Se a URL não contiver o schema (`currentSchema=`), perguntar ao usuário se deseja acrescentá-lo (sugerir `${DB_SCHEMA}`) antes de prosseguir.
       - O valor informado é usado em `${JDBC_URL}` no `application.properties`; a URL **não** deve conter usuário nem senha embutidos (ex.: `user=`/`password=`).
    8. **Dialect do Hibernate (`quarkus.hibernate-orm.dialect`)**: "Qual dialect do Hibernate ORM deve ser utilizado (propriedade `quarkus.hibernate-orm.dialect`)? — opcional: deixe em branco para pular."
       - Opções sugeridas (de acordo com o banco da URL JDBC informada):
         - `org.hibernate.dialect.DB2Dialect` (para `jdbc:db2:`, referência do XPTO-BACKEND)
         - `org.hibernate.dialect.PostgreSQLDialect` (para `jdbc:postgresql:`)
         - `org.hibernate.dialect.OracleDialect` (para `jdbc:oracle:`)
       - *Validação*: deve ser um nome de classe totalmente qualificado (`org.hibernate.dialect.<Nome>Dialect`) e compatível com o banco da URL JDBC; se incompatível, alertar o usuário e perguntar novamente.
       - O valor informado é usado em `${HIBERNATE_DIALECT}` no `application.properties`.
    9. **Driver JDBC (`quarkus.datasource.jdbc.driver`)**: "Qual driver JDBC deve ser utilizado (propriedade `quarkus.datasource.jdbc.driver`)? — opcional: deixe em branco para pular."
       - Opções sugeridas (de acordo com o banco da URL JDBC informada):
         - `com.ibm.db2.jcc.DB2Driver` (para `jdbc:db2:`, referência do XPTO-BACKEND)
         - `org.postgresql.Driver` (para `jdbc:postgresql:`)
         - `oracle.jdbc.OracleDriver` (para `jdbc:oracle:`)
       - *Validação*: deve ser um nome de classe totalmente qualificado e compatível com o banco da URL JDBC; se incompatível, alertar o usuário e perguntar novamente.
       - O valor informado é usado em `${JDBC_DRIVER}` no `application.properties`; a dependência Quarkus correspondente (`quarkus-jdbc-db2`, `quarkus-jdbc-postgresql` ou `quarkus-jdbc-oracle`) e o `quarkus.datasource.db-kind` (`db2`, `postgresql` ou `oracle`) devem ser coerentes com o driver escolhido.
    10. **Caminho da JDK (`JAVA_HOME`)**: "Qual é o caminho completo da JDK ${JAVA_VERSION} instalada na sua máquina (diretório raiz, que contém `bin\java.exe`)? (ex.: C:\software\jdk-21)"
       - *Validação*: o caminho deve existir e conter `bin\java.exe` (verificar com `Test-Path`); se não existir, informar o usuário e perguntar novamente. Alertar se a versão do JDK informado divergir de `${JAVA_VERSION}`.
       - O valor informado é usado em `${JDK_PATH}` no `start.ps1` e **só é aplicado quando a variável de ambiente `JAVA_HOME` não estiver definida**.
     11. **Domínio / Recurso Inicial**: "Qual é o nome do domínio ou recurso inicial do microsserviço? (ex.: Beneficiario, Contrato, Proposta, Pagamento)"
     12. **Path Completo da Documentação de Referência**: "Qual é o path completo (absoluto) da pasta ou arquivo que contém a documentação da funcionalidade inicial (requisitos, DDL, contratos, telas ou exemplos de payload)? (ex.: C:\caminho\completo\_sdd\<Funcionalidade>) — opcional: deixe em branco para pular."
       - O agente deve validar que a pasta existe e ler os documentos relevantes antes de gerar classes funcionais.
     13. **Path Completo da DDL do Banco**: "Qual é o path completo (absoluto) do arquivo ou pasta com a DDL do banco? (ex.: C:\caminho\completo\_sdd\database\<BANCO>.ddl) — opcional: deixe em branco para pular."
       - Pergunta obrigatória; resposta opcional. A ausência de resposta **não** bloqueia a geração do projeto.
     14. **Datasource — Tipo, Usuário e Senha** (por mensagem direta no chat, nunca por `vscode_askQuestions`): "Qual é o tipo do banco (`quarkus.datasource.db-kind`: `db2`, `postgresql` ou `oracle`), o usuário (`quarkus.datasource.username`) e a senha (`quarkus.datasource.password`)? — opcional: deixe em branco para pular."
     15. **Pacote das Entidades JPA (`quarkus.hibernate-orm.packages`)**: "Qual pacote contém as entidades JPA (propriedade `quarkus.hibernate-orm.packages`)? (ex.: ${PACKAGE_PREFIX}.${PROJECT_ID}.api.domain.model) — opcional: deixe em branco para pular."
    16. **Client ID OIDC (`quarkus.oidc.client-id`)**: "Qual é o client ID do OIDC (propriedade `quarkus.oidc.client-id`, ex.: `cli-web-${PROJECT_ID}`)? — opcional: deixe em branco para pular."
       - Se informado, o valor vai **apenas** para `application-local.properties`; o `application.properties` referencia `${OIDC_CLIENT_ID}` (ver a **Regra do OIDC**).
    17. **URL do servidor OIDC internet (`quarkus.oidc.internet.auth-server-url`)**: "Qual é a URL do servidor OIDC da internet (propriedade `quarkus.oidc.internet.auth-server-url`)? (ex.: https://logindes.caixa.gov.br/auth/realms/internet) — opcional: deixe em branco para pular."
       - Se informado, o valor vai **apenas** para `application-local.properties`; o `application.properties` referencia `${OIDC_AUTH_SERVER_INTERNET_URL}` (ver a **Regra do OIDC Internet**).
    18. **Client ID OIDC internet (`quarkus.oidc.internet.client-id`)**: "Qual é o client ID do OIDC da internet (propriedade `quarkus.oidc.internet.client-id`, ex.: `cli-web-internet-${PROJECT_ID}`)? — opcional: deixe em branco para pular."
       - Se informado, o valor vai **apenas** para `application-local.properties`; o `application.properties` referencia `${OIDC_CLIENT_INTERNET_ID}` (ver a **Regra do OIDC Internet**).
    19. **Secret do client OIDC internet (`quarkus.oidc.internet.credentials.secret`)** (por mensagem direta no chat, nunca por `vscode_askQuestions`): "Qual é a secret do client OIDC da internet (propriedade `quarkus.oidc.internet.credentials.secret`)? — opcional: deixe em branco para pular."
       - Se informado, o valor vai **apenas** para `application-local.properties`; o `application.properties` referencia `${OIDC_CLIENT_INTERNET_SECRET}` (ver a **Regra do OIDC Internet**). A secret **NUNCA** deve ser repetida no chat.

- Se o usuário já tiver informado todos os parâmetros obrigatórios, incluindo o domínio/recurso inicial e a pasta da documentação (ex: *"Crie o projeto XPTO-BACKEND em Java 21 com pacote br.com.imac."*):
  - Confirme os parâmetros derivados e prossiga diretamente para a geração da estrutura.
- Se o domínio/recurso inicial não for informado, o agente deve solicitá-lo antes de criar as classes funcionais.
- A pasta da documentação deve sempre ser perguntada. Se o usuário não informar, o agente prossegue com a criação da estrutura sem ler documentação.
- Se a pergunta sobre a DDL do banco ainda não tiver sido feita, ela deve ser feita antes de criar as classes funcionais, mesmo que todos os demais parâmetros já tenham sido informados; se o usuário pular, o agente prossegue normalmente.

#### Regra do Datasource (itens 7, 9 e 14)
- As propriedades `quarkus.datasource.db-kind`, `quarkus.datasource.username`, `quarkus.datasource.password`, `quarkus.datasource.jdbc.url` e `quarkus.datasource.jdbc.driver` **DEVEM SEMPRE SER PERGUNTADAS**; o usuário **PODE** deixar qualquer uma delas em branco.
- **Se todas forem informadas:** gravar em `src/main/resources/application.properties` as linhas ativas `quarkus.datasource.db-kind`, `quarkus.datasource.jdbc.url` e `quarkus.datasource.jdbc.driver` com os valores informados, e `quarkus.datasource.username=${QUARKUS_DATASOURCE_USERNAME}` / `quarkus.datasource.password=${QUARKUS_DATASOURCE_PASSWORD}`. Os valores literais de usuário e senha ficam **apenas** em `application-local.properties`.
- **Se nenhuma ou apenas parte for informada:** gravar em `src/main/resources/application.properties` o bloco de exemplo abaixo com **todas** as cinco linhas comentadas. Nas linhas de `db-kind`, `jdbc.url` e `jdbc.driver` usar o valor informado, quando houver. Usuário e senha permanecem como placeholders de variável de ambiente; se informados, os valores literais vão **apenas** para `application-local.properties`.
- A senha **NUNCA** deve aparecer literal em `application.properties`, respostas do chat, README ou logs.

Bloco de exemplo (as tags `<application>` e `</application>` são apenas delimitadores e **não** são gravadas):

<application>
```properties
# quarkus.datasource.db-kind=${QUARKUS_DATASOURCE_DB_KIND}
# quarkus.datasource.username=${QUARKUS_DATASOURCE_USERNAME}
# quarkus.datasource.password=${QUARKUS_DATASOURCE_PASSWORD}
# quarkus.datasource.jdbc.url=${DB_JDBC_URL:jdbc:db2://localhost:50000/DB:currentSchema=XPTO;}
# quarkus.datasource.jdbc.driver=${DB_DRIVER:com.ibm.db2.jcc.DB2Driver}
```
</application>

#### Regra do Hibernate (itens 8 e 15)
- As propriedades `quarkus.hibernate-orm.packages` e `quarkus.hibernate-orm.dialect` **DEVEM SEMPRE SER PERGUNTADAS**; o usuário **PODE** deixar qualquer uma delas em branco.
- **Se ambas forem informadas:** gravar em `src/main/resources/application.properties` as linhas ativas `quarkus.hibernate-orm.packages=<valor informado>` e `quarkus.hibernate-orm.dialect=<valor informado>`.
- **Se nenhuma ou apenas parte for informada:** gravar em `src/main/resources/application.properties` o bloco de exemplo abaixo com **ambas** as linhas comentadas. Na linha que tiver valor informado, usar esse valor; na que não tiver, deixar o valor vazio.

Bloco de exemplo (as tags `<application>` e `</application>` são apenas delimitadores e **não** são gravadas):

<application>
```properties
#quarkus.hibernate-orm.packages=
#quarkus.hibernate-orm.dialect=
```
</application>

#### Regra do OIDC (itens 5, 6, 16 e continuação)
- As propriedades `quarkus.oidc.auth-server-url`, `quarkus.oidc.client-id` e `quarkus.oidc.credentials.secret` **DEVEM SEMPRE SER PERGUNTADAS**; o usuário **PODE** deixar qualquer uma delas em branco.
- **Se as três forem informadas:** gravar em `src/main/resources/application.properties` as linhas ativas `quarkus.oidc.auth-server-url=${OIDC_AUTH_SERVER_URL}`, `quarkus.oidc.client-id=${OIDC_CLIENT_ID}` e `quarkus.oidc.credentials.secret=${OIDC_CLIENT_SECRET}`, seguidas das cinco linhas de continuação (`quarkus.oidc.application-type=service`, `quarkus.oidc.roles.source=accesstoken`, `quarkus.oidc.token.auto-refresh-interval=18000`, `quarkus.http.auth.permission.authenticated.paths=/api/*` e `quarkus.http.auth.permission.authenticated.policy=authenticated`) também ativas.
- Os valores literais informados de URL, client-id e secret ficam **apenas** em `application-local.properties`. A secret **NUNCA** deve aparecer literal em `application.properties`, respostas do chat, README ou logs.
- **Se nenhuma ou apenas parte das três for informada:** gravar em `src/main/resources/application.properties` o bloco de exemplo abaixo com **todas** as oito linhas comentadas (as três do OIDC e as cinco de continuação). Nas linhas com valor informado, o valor literal vai para `application-local.properties`; as demais permanecem como placeholders.

Bloco de exemplo (as tags `<application>` e `</application>` são apenas delimitadores e **não** são gravadas):

<application>
```properties
# quarkus.oidc.auth-server-url=${OIDC_AUTH_SERVER_URL}
# quarkus.oidc.client-id=${OIDC_CLIENT_ID}
# quarkus.oidc.credentials.secret=${OIDC_CLIENT_SECRET}
# quarkus.oidc.application-type=service
# quarkus.oidc.roles.source=accesstoken
# quarkus.oidc.token.auto-refresh-interval=18000
# quarkus.http.auth.permission.authenticated.paths=/api/*
# quarkus.http.auth.permission.authenticated.policy=authenticated
```
</application>

---

#### Regra do OIDC Internet (tenant `internet`, itens 17, 18 e 19)

- As propriedades `quarkus.oidc.internet.auth-server-url`, `quarkus.oidc.internet.client-id` e `quarkus.oidc.internet.credentials.secret` (SSO de internet) **DEVEM SEMPRE SER PERGUNTADAS**; o usuário **PODE** deixar qualquer uma delas em branco.
- Este conjunto é independente da **Regra do OIDC** (intranet): cada um pode estar completo ou incompleto sem afetar o outro.
- **Se as três forem informadas:** gravar em `src/main/resources/application.properties` as linhas ativas abaixo. Os valores literais informados ficam **apenas** em `application-local.properties`.
  ```properties
  quarkus.oidc.internet.auth-server-url=${OIDC_AUTH_SERVER_INTERNET_URL}
  quarkus.oidc.internet.application-type=service
  quarkus.oidc.internet.roles.source=accesstoken
  quarkus.oidc.internet.client-id=${OIDC_CLIENT_INTERNET_ID}
  quarkus.oidc.internet.credentials.secret=${OIDC_CLIENT_INTERNET_SECRET}
  quarkus.oidc.internet.token.auto-refresh-interval=18000
  ```
  A secret **NUNCA** deve aparecer literal em `application.properties`, respostas do chat, README ou logs.
- **Se nenhuma ou apenas parte das três for informada:** gravar em `src/main/resources/application.properties` o bloco de exemplo abaixo com **todas** as seis linhas comentadas. Os valores informados de URL, client-id e secret vão **apenas** para `application-local.properties`, como linhas ativas; o bloco de `application.properties` permanece conforme o exemplo.

Bloco de exemplo (as tags `<application>` e `</application>` são apenas delimitadores e **não** são gravadas):

<application>
```properties
# quarkus.oidc.internet.auth-server-url=https://logindes.caixa.gov.br/auth/realms/internet
# quarkus.oidc.internet.application-type=service
# quarkus.oidc.internet.roles.source=accesstoken
# quarkus.oidc.internet.client-id=
# quarkus.oidc.internet.credentials.secret=
# quarkus.oidc.internet.token.auto-refresh-interval=18000
```
</application>

---

## 2. Tabela de Derivação e Substituição Dinâmica

A partir dos dados fornecidos pelo usuário, calcule as variáveis e execute as substituições em todos os pontos onde o modelo original possui referências ao `XPTO-BACKEND` / `XPTO`, à versão do Java e ao pacote corporativo:

| Conceito | Variável Derivada | Modelo Original (XPTO-BACKEND) | Novo Projeto (Exemplo: XPTO em Java 21 com `br.com.imac.`) |
|---|---|---|---|
| **Nome Base do Projeto** | `${PROJECT_NAME}` | `XPTO-BACKEND` | `XPTO-BACKEND` |
| **Versão do Java** | `${JAVA_VERSION}` | `24` | `21` (ou a versão escolhida pelo usuário) |
| **Prefixo do Pacote** | `${PACKAGE_PREFIX}` | `br.com.imac` | `br.com.imac` (valor solicitado e confirmado com o usuário) |
| **Porta HTTP** | `${HTTP_PORT}` | `8083` | Valor informado pelo usuário (ex: `8083`) |
| **URL do Servidor OIDC** | `${OIDC_AUTH_SERVER_URL}` | `https://www.des.xpto/auth/realms/intranet` | Valor informado pelo usuário |
| **Secret do Client OIDC** | `${OIDC_CLIENT_SECRET}` | *(não reutilizar a do XPTO-BACKEND)* | Valor informado pelo usuário, gravado somente em `application-local.properties` (ou variável de ambiente `OIDC_CLIENT_SECRET`) |
| **Caminho do Pacote** | `${PACKAGE_PATH}` | `br/com/imac` | Caminho derivado de `${PACKAGE_PREFIX}` (ex: `br/com/imac`) |
| **Identificador / Sigla (minúsculo)** | `${PROJECT_ID}` | `xpto` | `xpto` |
| **Identificador / Sigla (maiúsculo)** | `${PROJECT_UPPER}` | `XPTO` | `XPTO` |
| **ArtifactId Maven** | `${ARTIFACT_ID}` | `xpto-backend` | `${PROJECT_ID}-micro` (ex: `xpto-backend`) |
| **GroupId Maven** | `${GROUP_ID}` | `br.com.imac.xpto` | `${PACKAGE_PREFIX}.${PROJECT_ID}` |
| **Pacote Base Java** | `${BASE_PACKAGE}` | `br.com.imac.xpto.api` | `${PACKAGE_PREFIX}.${PROJECT_ID}.api` |
| **Diretório Código-Fonte** | `${SRC_JAVA_DIR}` | `src/main/java/br/com/imac/xpto/api` | `src/main/java/${PACKAGE_PATH}/${PROJECT_ID}/api` |
| **Diretório Testes** | `${TEST_JAVA_DIR}` | `src/test/java/br/com/imac/xpto/api` | `src/test/java/${PACKAGE_PATH}/${PROJECT_ID}/api` |
| **Release do Compilador Java** | `${MAVEN_COMPILER_RELEASE}` | `24` | `${JAVA_VERSION}` (ex: `21`) |
| **Schema do Banco de Dados** | `${DB_SCHEMA}` | `XPTO` | `${PROJECT_UPPER}` |
| **URL JDBC** | `${JDBC_URL}` | `jdbc:postgresql://HOST:5432/DBD0:currentSchema=XPTO;` | Valor informado pelo usuário |
| **Dialect do Hibernate** | `${HIBERNATE_DIALECT}` | `org.hibernate.dialect.PostgreSQLDialect` | Valor informado pelo usuário |
| **Driver JDBC** | `${JDBC_DRIVER}` | `org.postgresql.Driver` | Valor informado pelo usuário |
| **Caminho da JDK** | `${JDK_PATH}` | *(não reutilizar caminho fixo)* | Valor informado pelo usuário (ex: `C:\software\jdk-21`) |
| **Client ID OIDC** | `${OIDC_CLIENT_ID}` | `cli-web-xpto` | `cli-web-${PROJECT_ID}` |
| **Arquivo PID da Aplicação** | `${PID_FILE}` | `.xpto-backend.pid` | `.${PROJECT_ID}-backend.pid` |
| **Arquivo Log de Saída** | `${OUT_LOG_FILE}` | `.xpto-backend.out.log` | `.${PROJECT_ID}-backend.out.log` |
| **Arquivo Log de Erro** | `${ERR_LOG_FILE}` | `.xpto-backend.err.log` | `.${PROJECT_ID}-backend.err.log` |
| **Coleção Postman** | `${POSTMAN_FILE}` | `postman/XPTO-DATAPREV.postman_collection.json` | `postman/${PROJECT_UPPER}.postman_collection.json` |
| **Título do README** | `${README_TITLE}` | `# XPTO Backend API` | `# ${PROJECT_UPPER} Backend API (Java ${JAVA_VERSION})` |

---

## 3. Estrutura Canônica de Diretórios Gerada

Ao executar a criação, crie a seguinte estrutura com o pacote e arquivos parametrizados para `${PACKAGE_PATH}` e `${PROJECT_ID}`:

```text
<diretório-do-projeto>/
├── .mvn/
│   └── wrapper/
│       ├── maven-wrapper.jar
│       └── maven-wrapper.properties
├── postman/
│   └── ${PROJECT_UPPER}.postman_collection.json
├── src/
│   ├── main/
│   │   ├── java/${PACKAGE_PATH}/${PROJECT_ID}/api/
│   │   │   ├── domain/
│   │   │   │   ├── dao/                 # DAOs com native query / EntityManager
│   │   │   │   ├── exception/           # ExceptionMappers JAX-RS customizados
│   │   │   │   ├── model/               # Entidades JPA, registros de banco e Mappers
│   │   │   │   └── service/             # Regras de negócio e transações (@Transactional)
│   │   │   ├── dto/                     # Records Java imutáveis (Request/Response)
│   │   │   ├── enums/                   # Enums (ResultadoConsulta)
│   │   │   ├── resource/                # Endpoints REST (JAX-RS + OpenAPI + Test Seams)
│   │   │   ├── retorno/                 # Envelope padrão ApiResponse<T>
│   │   │   └── utils/                   # Constantes corporativas e utilitários
│   │   └── resources/
│   │       ├── application.properties
│   │       └── application-local.properties
│   └── test/
│       └── java/${PACKAGE_PATH}/${PROJECT_ID}/api/
│           ├── domain/
│           │   ├── exception/           # Testes de ExceptionMappers (100% cobertura)
│           │   ├── model/               # Testes de Mappers de domínio
│           │   └── service/             # Testes unitários com stubs/mocks
│           ├── resource/                # Testes de Resource (sucesso e falhas via seam)
│           └── retorno/                 # Teste do envelope ApiResponse
├── .dockerignore
├── .gitignore
├── Dockerfile
├── mvnw
├── mvnw.cmd
├── pom.xml
├── README.md
├── start.ps1
└── stop.ps1
```

---

## 4. Passo a Passo de Implementação dos Arquivos

### 4.1. `pom.xml` Dinâmico
- Configurar:
  - `<groupId>${PACKAGE_PREFIX}.${PROJECT_ID}</groupId>`
  - `<artifactId>${PROJECT_ID}-micro</artifactId>`
  - `<name>${PROJECT_NAME}</name>`
  - `<maven.compiler.release>${JAVA_VERSION}</maven.compiler.release>`
- Dependências essenciais:
  - Quarkus BOM `3.30.5` (compatível com Java 17, 21 e 24)
  - `quarkus-rest-jackson`
  - `quarkus-hibernate-orm-panache`
  - `quarkus-jdbc-postgresql` (ou driver correspondente ao banco escolhido)
  - `quarkus-smallrye-openapi`
  - `quarkus-smallrye-health`
  - `jacoco-maven-plugin` 0.8.13+
- **Regra do OIDC (dependência no `pom.xml`)**:
  - Se todas as três propriedades do OIDC intranet (`quarkus.oidc.auth-server-url`, `quarkus.oidc.client-id` e `quarkus.oidc.credentials.secret`) **ou** todas as três do OIDC internet (`quarkus.oidc.internet.auth-server-url`, `quarkus.oidc.internet.client-id` e `quarkus.oidc.internet.credentials.secret`) tiverem sido informadas, incluir no `<dependencies>` do `pom.xml` a dependência abaixo (a versão é gerenciada pelo BOM):
    ```xml
    <dependency>
        <groupId>io.quarkus</groupId>
        <artifactId>quarkus-oidc</artifactId>
    </dependency>
    ```
  - Se nenhum dos dois conjuntos estiver completo, **NÃO** incluir a dependência `quarkus-oidc` no `pom.xml`.
- **Regra do Driver DB2 (dependências no `pom.xml`)**:
  - Se o banco escolhido for DB2 (`quarkus.datasource.db-kind=db2`) **e** todas as variáveis do datasource (`quarkus.datasource.db-kind`, `quarkus.datasource.username`, `quarkus.datasource.password`, `quarkus.datasource.jdbc.url` e `quarkus.datasource.jdbc.driver`) tiverem sido informadas, incluir no `<dependencies>` do `pom.xml` as dependências abaixo, no lugar do driver PostgreSQL:
    ```xml
    <dependency>
        <groupId>io.quarkus</groupId>
        <artifactId>quarkus-jdbc-db2</artifactId>
    </dependency>
    <dependency>
        <groupId>com.ibm.db2</groupId>
        <artifactId>db2jcc4</artifactId>
        <version>4</version>
    </dependency>
    <dependency>
        <groupId>com.ibm.db2</groupId>
        <artifactId>db2jcc_license_cisuz</artifactId>
        <version>4</version>
    </dependency>
    ```
  - Caso contrário (banco diferente de DB2 ou variáveis do datasource não informadas por completo), **não** incluir essas três dependências DB2.
- Referência: [pom-template.xml](./references/pom-template.xml).

### 4.2. `src/main/resources/application.properties` Dinâmico
- **Destino alternativo:** tudo o que as regras da Seção 1 mandam gravar em `application.properties` (linhas ativas, placeholders e blocos de exemplo comentados) **PODE** ser gravado também em `src/main/resources/application-local.properties`, arquivo ignorado pelo Git. Informar ao usuário em qual arquivo cada propriedade foi gravada. A secret e a senha literais continuam **NUNCA** em `application.properties`.
- Configurações com substituição direta:
  ```properties
  quarkus.http.port=${HTTP_PORT}
  quarkus.resteasy.path=/api
  quarkus.transaction-manager.default-transaction-timeout=PT60M

  # OIDC
  quarkus.oidc.auth-server-url=${OIDC_AUTH_SERVER_URL}
  quarkus.oidc.client-id=cli-web-${PROJECT_ID}
  quarkus.oidc.credentials.secret=${OIDC_CLIENT_SECRET}
  quarkus.oidc.application-type=service
  quarkus.oidc.roles.source=accesstoken
  quarkus.oidc.token.auto-refresh-interval=18000

  quarkus.http.auth.permission.authenticated.paths=/api/*
  quarkus.http.auth.permission.authenticated.policy=authenticated

  # OIDC internet: linhas geradas conforme a Regra do OIDC Internet (Seção 1, itens 17 a 19)
  # Datasource: linhas geradas conforme a Regra do Datasource (Seção 1, itens 7, 9 e 14)
  # Hibernate: linhas geradas conforme a Regra do Hibernate (Seção 1, itens 8 e 15)
  quarkus.datasource.jdbc.max-size=40
  quarkus.hibernate-orm.log.sql=true
  quarkus.hibernate-orm.log.bind-parameters=true

  # Logs
  quarkus.log.level=INFO
  quarkus.log.category."${PACKAGE_PREFIX}.${PROJECT_ID}".level=DEBUG
  ```
- **Propriedades obrigatórias**: todas as linhas do bloco acima devem constar no `application.properties` gerado. Em especial, `quarkus.resteasy.path=/api` deve ser mantida logo após `quarkus.http.port`, seguindo o padrão corporativo.
  - O build emite o aviso `Unrecognized configuration key "quarkus.resteasy.path"` porque a extensão `quarkus-rest` não lê essa chave. O aviso é esperado: **não** remover a linha por causa dele.
  - **Não** trocar por `quarkus.rest.path=/api`: os Resources já declaram o prefixo no `@Path("/api/...")`, e a troca geraria rotas duplicadas (`/api/api/...`), quebrando a regra OIDC `quarkus.http.auth.permission.authenticated.paths=/api/*`.
- Referência: [application-properties.template](./references/application-properties.template).

### 4.3. Classes Java Dinâmicas (com Pacote `${PACKAGE_PREFIX}.${PROJECT_ID}.api`)
Consulte o [Guia de Arquitetura](./references/architecture-guide.md):
1. **`ApiResponse<T>`**: Em `${PACKAGE_PREFIX}.${PROJECT_ID}.api.retorno`.
2. **`ResultadoConsulta`**: Em `${PACKAGE_PREFIX}.${PROJECT_ID}.api.enums`.
3. **`ExceptionMappers`**: Em `${PACKAGE_PREFIX}.${PROJECT_ID}.api.domain.exception`.
4. **`Resource` com Test Seam**: Em `${PACKAGE_PREFIX}.${PROJECT_ID}.api.resource`, incluindo o método `void registrarHealth(String status)` para permitir teste de falhas sem reflection.

### 4.4. Script de Ciclo de Vida Local (`start.ps1`) Dinâmico
- Parametrizar a verificação de versão do Java de acordo com `${JAVA_VERSION}`:
  ```powershell
  $projectRoot = $PSScriptRoot
  $pidFile = Join-Path $projectRoot '.${PROJECT_ID}-backend.pid'
  $outputLogFile = Join-Path $projectRoot '.${PROJECT_ID}-backend.out.log'
  $errorLogFile = Join-Path $projectRoot '.${PROJECT_ID}-backend.err.log'
  $runnerJar = Join-Path $projectRoot 'target\quarkus-app\quarkus-run.jar'
  $applicationDat = Join-Path $projectRoot 'target\quarkus-app\quarkus\quarkus-application.dat'
  $applicationProperties = Join-Path $projectRoot 'src\main\resources\application.properties'
  $mavenWrapper = Join-Path $projectRoot 'mvnw.cmd'

  if (-not $env:JAVA_HOME) {
      # ${JDK_PATH}: caminho da JDK informado pelo usuário na coleta interativa
      $defaultJavaHome = '${JDK_PATH}'
      if (Test-Path $defaultJavaHome) {
          $env:JAVA_HOME = $defaultJavaHome
      } else {
          throw "JAVA_HOME não definido e o caminho do JDK '$defaultJavaHome' não existe. Configure JAVA_HOME para um JDK ${JAVA_VERSION} antes de iniciar a aplicação."
      }
  }
  ```
- Referência: [lifecycle-script.ps1](./references/lifecycle-script.ps1).
- Gerar o `start.ps1` **e, em seguida, obrigatoriamente, o `stop.ps1`** (seção 4.4.1). Os dois scripts são um par indissociável: gerar apenas o `start.ps1` é falha de execução.

### 4.4.1. Script de Parada Local (`stop.ps1`) Dinâmico
- **Obrigatório**: gerar o `stop.ps1` na raiz do projeto, ao lado do `start.ps1`, copiando integralmente o template [stop-script.ps1](./references/stop-script.ps1) e substituindo apenas `${PROJECT_ID}`. Este passo não é opcional e não pode ser omitido, mesmo que o `start.ps1` já tenha sido gerado.
- O PID deve usar o mesmo nome de arquivo do `start.ps1`:
  ```powershell
  $projectRoot = $PSScriptRoot
  $pidFile = Join-Path $projectRoot '.${PROJECT_ID}-backend.pid'
  $runnerJar = Join-Path $projectRoot 'target\quarkus-app\quarkus-run.jar'
  $runnerJar = [System.IO.Path]::GetFullPath($runnerJar)
  ```
- Comportamento esperado (não simplificar):
  - Encerrar somente processos `java.exe` cuja linha de comando contenha o caminho absoluto do `quarkus-run.jar` **deste** projeto (nunca matar todos os `java.exe`).
  - Validar o conteúdo do arquivo PID; se o PID pertencer a outro processo, manter o arquivo e emitir aviso.
  - Remover o arquivo PID obsoleto quando a aplicação já estiver parada.
  - Aguardar até 10 segundos pelo encerramento e retornar `exit 1` se algum processo continuar ativo.
- Referência: [stop-script.ps1](./references/stop-script.ps1).

### 4.5. `.gitignore` Dinâmico e Completo
O arquivo `.gitignore` deve cobrir **todos** os arquivos e pastas que não devem subir para o repositório Git, organizados por categorias:
- **Build & Maven**: `target/`, `.mvn/wrapper/maven-wrapper.jar`, `pom.xml.tag`, `release.properties`, etc.
- **Logs & Processos Locais**: `*.log`, `.${PROJECT_ID}-backend.pid`, `.${PROJECT_ID}-backend.out.log`, `.${PROJECT_ID}-backend.err.log`, `start.ps1`, `stop.ps1`.
- **Configurações Locais & Segredos**: `application-local.properties`, `.env*`, `credentials.json`, etc.
- **IDEs & Editores**: `.idea/`, `*.iml`, `.vscode/*` (preservando configurações úteis se houver), `.settings/`, `.classpath`, `.project`, `*.code-workspace`.
- **Sistema Operacional**: `Thumbs.db`, `Desktop.ini`, `.DS_Store`, etc.
- **Assistentes & Temporários**: `tmp/`, `.agents/`, `.claude/`, `.solucao/`, `AGENTS.md`, `CLAUDE.md`, `_${PROJECT_ID}_sdd/`.
- Referência completa: [gitignore.template](./references/gitignore.template).

### 4.6. `README.md` Dinâmico
- Gerar o README com o título `# ${PROJECT_UPPER} Backend API (Java ${JAVA_VERSION})`, pré-requisito de JDK `${JAVA_VERSION}`, comandos de build com Maven Wrapper (`./mvnw.cmd clean package`), execução com `./start.ps1`, parada com `./stop.ps1` e endpoints de documentação (`/q/swagger-ui`, `/q/openapi`, `/q/health`).

### 4.7. Regras de Qualidade Sonar (Obrigatórias nas Classes Geradas)
Para evitar apontamentos do SonarQube na etapa de deploy, todo código Java gerado deve respeitar:

- **Logger e identificação da classe**: toda classe Java concreta gerada ou alterada (`Resource`, `Service`, `Dao`, `Mapper`, entidade, `ExceptionMapper` e utilitário) deve declarar, no topo da classe e antes dos campos injetados, um logger SLF4J e o nome completo da própria classe. Substitua `<ClasseAtual>` pelo nome real da classe sendo criada ou alterada. Não reutilize `McpIcoFeriadosTools`.
  ```java
  import org.slf4j.Logger;
  import org.slf4j.LoggerFactory;

  // Dentro de <ClasseAtual>
  private static final Logger logger =
          LoggerFactory.getLogger(<ClasseAtual>.class);
  static final String NOMECLASSE = <ClasseAtual>.class.getName();
  ```
  - Todo log da classe deve usar `logger`; não criar campos paralelos como `LOGGER`.
  - Mensagens que precisem identificar a origem devem usar `NOMECLASSE`.
  - Não adicionar esses campos a `record`, `enum`, DTOs imutáveis ou classes de teste quando não houver logging, evitando campos privados sem uso e novos apontamentos do SonarQube.
- **Log obrigatório na entrada de método**: em toda implementação explícita de método (exceto construtores e accessors gerados pelo compilador para `record`), registre a entrada como as primeiras instruções executáveis usando exatamente o padrão abaixo. `Constantes.INFO_CLASSE_METODO` deve ser o template SLF4J `"{} - {}"`; `logger` e `NOMECLASSE` devem identificar a própria classe.
  ```java
  String nomeMetodo = Thread.currentThread()
          .getStackTrace()[1]
          .getMethodName();
  logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
  ```
- **Literais String duplicados (regra "Define a constant instead of duplicating this literal \"X\" N times")**: qualquer literal String usado 3 ou mais vezes na mesma classe deve ser extraído para uma constante `private static final String`, nomeada em `UPPER_SNAKE_CASE`. Isso vale principalmente para nomes de parâmetros de `Query` (`.setParameter("beneficio", ...)`), chaves de mapas, mensagens e códigos de situação.
  - Convenção de nomes: `PARAM_<NOME>` para parâmetros de query (ex.: `PARAM_BENEFICIO`, `PARAM_NIT`, `PARAM_PV`, `PARAM_CONTA`); `MSG_<NOME>` para mensagens; `SIT_<NOME>` para códigos de situação.
  - A constante deve ficar no topo da classe, antes dos campos injetados.
  - A mesma constante deve ser usada em todos os `setParameter` do mesmo nome, mas o nome dentro do SQL (`:beneficio`) continua literal, pois está dentro do text block.
  - Exemplo incorreto:
    ```java
    List<Object[]> rows = entityManager.createNativeQuery(sql)
            .setParameter("beneficio", numeroBeneficio)
            .getResultList();
    // ... mais 5 métodos repetindo .setParameter("beneficio", ...)
    ```
  - Exemplo correto:
    ```java
    @ApplicationScoped
    public class BeneficioContaDao {

        private static final String PARAM_BENEFICIO = "beneficio";

        // ...
        List<Object[]> rows = entityManager.createNativeQuery(sql)
                .setParameter(PARAM_BENEFICIO, numeroBeneficio)
                .getResultList();
    }
    ```
  - **Classes de teste (`*Test.java`)**: a regra vale também para os testes gerados. Valores de massa de teste repetidos (CPF, NIT, nomes, mensagens esperadas, valores monetários como `"500.00"`) usados 3 ou mais vezes na mesma classe, inclusive em `assertEquals(...)` e nas chamadas ao método testado, devem virar constantes `private static final String` no topo da classe de teste. Classes internas estáticas e classes anônimas (stubs/fakes) acessam as constantes da classe externa.
    - Convenção de nomes: `CPF_VALIDO`, `CPF_BASE`, `VALOR_<NOME>`, `COMPETENCIA_<NOME>`, `MSG_<NOME>`.
    - Exemplo incorreto (Sonar: `Define a constant instead of duplicating this literal "12345678901" 4 times`):
      ```java
      resource.extratoPagamentoService = new ExtratoPagamentoService() {
          @Override
          public ApiResponse<ExtratoPagamentoResponse> consultar(Long beneficio, String cpf, LocalDate dataReferencia) {
              assertEquals(987654L, beneficio);
              assertEquals("12345678901", cpf);
              // ...
          }
      };
      var response = resource.consultar(987654L, "12345678901", referencia);
      ```
    - Exemplo correto:
      ```java
      class ResourceTest {

          private static final String CPF_VALIDO = "12345678901";

          // ...
          assertEquals(CPF_VALIDO, cpf);
          var response = resource.consultar(987654L, CPF_VALIDO, referencia);
      }
      ```
  - Antes de finalizar uma classe (principal ou de teste), revisar se algum literal se repete 3 ou mais vezes e, se houver, extrair a constante. Para listar candidatos, agrupar os literais do arquivo (regex `"[^"\r\n]{4,}"`) e tratar todos com contagem maior ou igual a 3, não apenas o apontado pelo Sonar.
- **Operador ternário aninhado (regra "Extract this nested ternary operation into an independent statement")**: nunca usar um `? :` dentro de outro `? :`, na condição, no resultado verdadeiro ou no falso. Extrair a lógica interna para uma variável local, para `if/else` ou para um método privado com nome descritivo.
  - Ternários simples (um único `? :` por expressão) continuam permitidos.
  - Antes de aninhar, verificar se o ternário interno é redundante. Expressões como `x != null ? x : null` equivalem apenas a `x`.
  - Exemplo incorreto:
    ```java
    String mensagemFinal = mensagemAviso != null ? mensagemAviso : (rejeicao != null ? rejeicao : null);
    ```
  - Exemplo correto (ternário interno redundante removido):
    ```java
    String mensagemFinal = mensagemAviso != null ? mensagemAviso : rejeicao;
    ```
  - Exemplo correto (lógica interna realmente necessária, extraída para método privado com `if`):
    ```java
    String cpfFormatado = formatarCpf(cpf, dvCpf);

    private String formatarCpf(Long cpf, Integer dvCpf) {
        if (cpf == null) {
            return null;
        }
        if (dvCpf == null) {
            return String.format("%09d", cpf);
        }
        return String.format("%09d%02d", cpf, dvCpf);
    }
    ```
  - Cada ramificação extraída deve ser coberta por teste unitário, mantendo os 100% de cobertura.
  - Antes de finalizar uma classe, procurar ternários aninhados (regex `\?[^:;\n]*\?[^;\n]*:|:[^;\n]*\?[^;\n]*:` e também expressões em várias linhas) e eliminá-los.
- **Reutilizar constante já definida (regra "Use already-defined constant 'X' instead of duplicating its value here")**: se a classe já declara uma constante com determinado valor (ex.: `CPF_BASE = "123456789"`), nenhum outro trecho da mesma classe pode repetir esse valor literal. Isso vale também para código adicionado depois, como um novo método de teste ou um novo helper.
  - Antes de escrever um literal em uma classe, verificar as constantes `private static final` já declaradas no topo e usar a existente.
  - A regra vale para qualquer tipo de literal (String, números), inclusive em `assertEquals(...)` e em chamadas de métodos.
  - Ao adicionar um teste a uma classe existente, reler as constantes do topo da classe antes de criar massa de dados nova.
  - Exemplo incorreto (a classe de teste já declara `CPF_BASE = "123456789"`):
    ```java
    @Test
    void deveFormatarCpfDoProcuradorSemDvOuSemCpf() {
        assertNull(consultarProcuradorComLinha(new Object[]{"SEM CPF", null, null}).cpf());
        assertEquals("123456789", consultarProcuradorComLinha(new Object[]{"SEM DV", 123456789, null}).cpf());
    }
    ```
  - Exemplo correto:
    ```java
    @Test
    void deveFormatarCpfDoProcuradorSemDvOuSemCpf() {
        assertNull(consultarProcuradorComLinha(new Object[]{"SEM CPF", null, null}).cpf());
        assertEquals(CPF_BASE, consultarProcuradorComLinha(new Object[]{"SEM DV", 123456789, null}).cpf());
    }
    ```
  - Para detectar, listar as constantes da classe (`private static final`) e buscar o valor de cada uma no restante do arquivo; qualquer ocorrência fora da declaração deve ser trocada pela constante.
- **Especificadores de formato em vez de concatenação (regra "Format specifiers should be used instead of string concatenation")**: mensagens de log, `String.format`, `printf` e `formatted` não devem montar texto com o operador `+`. Usar placeholders `{}` nos logs SLF4J e `%s`, `%d` etc. nos métodos de formatação.
  - Exemplo incorreto:
    ```java
    logger.error(NOMECLASSE + " - " + nomeMetodo + " - " + e.getMessage(), e);
    String chave = "CPF-" + cpf;
    ```
  - Exemplo correto:
    ```java
    logger.error("{} - {} - {}", NOMECLASSE, nomeMetodo, e.getMessage(), e);
    String chave = String.format("CPF-%s", cpf);
    ```
  - Concatenação com `+` entre literais e variáveis só é aceitável fora de logs e de formatação, quando não houver outra forma clara de compor o valor.

---

## 5. Validação Pós-Criação

Após gerar a estrutura dinâmica:
0. Conferir se o `application.properties` gerado contém todas as propriedades obrigatórias da seção 4.2, incluindo `quarkus.resteasy.path=/api`, `quarkus.hibernate-orm.log.sql=true` e `quarkus.hibernate-orm.log.bind-parameters=true`. Se faltar alguma, adicioná-la antes do build.
0a. Conferir se `start.ps1` e `stop.ps1` existem na raiz do projeto (ex.: `Test-Path .\start.ps1; Test-Path .\stop.ps1`). Se `stop.ps1` estiver ausente, gerá-lo a partir de [stop-script.ps1](./references/stop-script.ps1) (seção 4.4.1) antes de prosseguir.
1. Executar a suíte de testes unitários:
   ```powershell
   .\mvnw.cmd clean package
   ```
2. Iniciar a aplicação e verificar a saúde no endpoint `/q/health/live`:
   ```powershell
   .\start.ps1
   ```
3. Garantir 100% de cobertura nos testes e ausência de literais duplicados (constantes `private static final String` para qualquer literal repetido 3 ou mais vezes, conforme a seção 4.7) para conformidade no SonarQube.

---

## Recursos e Referências

- [Guia Detalhado de Arquitetura](./references/architecture-guide.md)
- [Template Dinâmico de pom.xml](./references/pom-template.xml)
- [Template Dinâmico de application.properties](./references/application-properties.template)
- [Template Dinâmico de start.ps1](./references/lifecycle-script.ps1)
- [Template Dinâmico de stop.ps1](./references/stop-script.ps1)
- [Template Dinâmico de .gitignore](./references/gitignore.template)