---
name: solucao-criar-mcp-quarkus
description: Cria a estrutura completa de um servidor MCP (Model Context Protocol) independente em Java Quarkus 3.38 com quarkus-mcp-server 1.12, segundo a arquitetura de referência do backend-mcp-server-sixpto. O objetivo é expor APIs corporativas (via APIM) como tools para agentes de IA. Pergunta primeiro o diretório do plano e encerra sem alterações se o destino já tiver conteúdo. Coleta a sigla, o sistema consumidor, o destino, o pacote base e groupId (sempre explícito), a porta HTTP, a URL do realm OIDC, o Client ID e a versão do Java (17, 21 ou 25), sem solicitar ou versionar segredos. Gera dto, enums, exception e utils com testes de cobertura total, certificados públicos, Dockerfile, catalog-info.yaml e scripts de inicialização e parada. Cria as classes Resource e Tools apenas a partir das specs, do Swagger/OpenAPI e da DDL informados e confirmados; sem esses insumos, o projeto é gerado sem funcionalidade. Deve ser utilizada quando o usuário solicitar a criação de um novo servidor MCP em Java Quarkus.
argument-hint: 'Diretório do plano, pasta de destino, sigla, sistema consumidor, pacote base/groupId, porta HTTP, URL do realm OIDC, client OIDC, Java e pastas de specs, Swagger e DDL'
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

# Scaffold de servidor MCP Quarkus

Gera um servidor MCP independente a partir do diretório [template/](template/), copiado e parametrizado pelo script [scripts/new-mcp-quarkus.ps1](scripts/new-mcp-quarkus.ps1). O template inclui `iniciar.ps1` e `parar.ps1` para iniciar e encerrar a aplicação no Windows; os dois caminhos devem permanecer listados no `.gitignore` do template. As funcionalidades (pacotes `resource` e `tools`) são criadas depois, pelo agente, seguindo [references/guia-geracao-funcionalidades.md](references/guia-geracao-funcionalidades.md).

Os arquivos de [references/exemplos/](references/exemplos/) (Resources, Tools, testes e coleção Postman do SIXPTO) servem **apenas como exemplo de padrão**. Nunca copie endpoints, domínios, regras ou textos deles para o projeto gerado. Nunca invente nomes, siglas, endpoints ou regras que o usuário ou os insumos não informaram.

Stack do template: Java 17/21/25 (`maven.compiler.release`), Quarkus 3.38.2, `quarkus-mcp-server-http` 1.12.0, Quarkus REST + Jackson, OIDC (Keycloak), REST Client, SmallRye Health, Micrometer, Lombok, JUnit 5 e JaCoCo 0.8.14.

## Registro obrigatório no plano

Regra obrigatória em toda execução desta skill:

1. **Perguntar sempre, antes de qualquer outra pergunta ou análise**, qual é o caminho completo do diretório onde o usuário deseja manter o plano. Essa pergunta é obrigatória mesmo que o usuário já tenha indicado ou que exista uma pasta `plano` no workspace; pedir confirmação explícita do caminho. Não inferir nem fixar o diretório a partir do workspace, da pasta do projeto ou de exemplos. Pergunta literal: **"Em qual diretório completo você quer que eu crie e mantenha o plano desta execução?"** Todo exemplo de caminho apresentado deve vir nos três formatos: Windows (ex.: `C:\docs\mcp-plans`), Linux (ex.: `/home/<usuario>/docs/mcp-plans`) e macOS (ex.: `/Users/<usuario>/docs/mcp-plans`).
2. Depois da resposta explícita, verificar o diretório informado. Se não existir, criá-lo no caminho exato indicado pelo usuário; se já existir, usá-lo sem alterar ou remover arquivos existentes.
3. Criar nesse diretório um arquivo por execução: `AAAA-MM-DD-HHmm-solucao-criar-mcp-quarkus.md`. Continuações da mesma execução (inclusive novas mensagens do usuário na mesma conversa) acrescentam ao mesmo arquivo; novas execuções geram novo arquivo. Nunca apagar nem sobrescrever registros existentes; se o nome já existir, escolher um nome livre acrescentando sufixo numérico.
4. Registrar o **histórico completo da conversa**: cada mensagem do usuário na íntegra (literal) e um resumo fiel de cada resposta do agente, em ordem cronológica. Registrar **todas** as perguntas feitas ao usuário e **todas** as respostas recebidas, incluindo opções oferecidas, confirmações e respostas livres; cada pergunta antes de enviá-la e cada resposta antes de usá-la.
5. Registrar o **passo a passo da construção**, numerado e na ordem em que foi executado: o que foi feito, por quê, arquivos lidos (inclusive specs, Swagger e DDL)/criados/alterados, comandos executados com exit code e resumo do resultado, erros e correções, decisões e justificativas, validações (testes, cobertura, build, health check) e pendências (ex.: funcionalidades sem endpoint no Swagger). O passo a passo deve permitir reproduzir a construção do projeto sem consultar a conversa.
6. Atualizar o arquivo de forma incremental durante a execução, não apenas no final.
7. Nunca registrar segredos (senhas, tokens, chaves, `OIDC_CLIENT_SECRET`, API keys, credenciais, dados pessoais sensíveis); substituir por `[REDACTED]`.
8. A execução só é concluída com o plano atualizado e com resumo final; informar ao usuário o caminho completo do arquivo do plano.

Modelo mínimo do arquivo:

```markdown
# Plano - <nome-da-skill> - <AAAA-MM-DD HH:mm>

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
1. <ação> — arquivos/comando — resultado (exit code)
## Histórico
| Data/hora | Ação | Resultado |
|---|---|---|
## Arquivos criados/alterados
## Resultado final
```

## Quando utilizar

Use esta skill quando o usuário pedir para criar um novo servidor MCP em Java/Quarkus que exponha APIs corporativas (via APIM) como tools para agentes de IA, opcionalmente já com as tools geradas a partir de specs, Swagger e DDL.

## Regra obrigatória: o que não entra no scaffold

Nunca copie para o projeto gerado: `target/`, `doc/`, `postman/` do projeto de referência, `EXEMPLOS_*.md`, `mcp-servidor-sixpto (1).iml`, as classes de `resource/` e `tools/` do SIXPTO, nem o diretório de plano escolhido pelo usuário. O segredo OIDC **nunca** é versionado: o `application.properties` do template usa `${OIDC_CLIENT_SECRET}`. A pasta `certs/` **é** copiada: contém apenas certificados públicos (`.crt`, sem chave privada) exigidos pelo `Dockerfile`; nunca acrescente chaves privadas (`.key`, `.pem` com `PRIVATE KEY`, `.p12`, `.jks`).

## 1. Coleta obrigatória

Pergunte ao usuário, usando a ferramenta de perguntas, **todos** os itens obrigatórios abaixo que ele não tiver informado. O `-BasePackage` deve ser perguntado **sempre**, mesmo que o usuário tenha fornecido ou o agente consiga inferir um valor: solicite confirmação/resposta explícita e registre-a antes de continuar. Porta HTTP e URL do realm OIDC também exigem resposta explícita e nunca recebem valor padrão. Não comece o scaffold sem todas as respostas. Todo exemplo de pasta/caminho apresentado ao usuário deve vir nos três formatos: Windows, Linux e macOS.

Antes de gerar, inspecione `template/src/main/resources/application.properties`: cada propriedade ativa cujo valor à direita de `=` esteja vazio deve ter uma pergunta obrigatória e uma resposta explícita do usuário; use uma pergunta já existente na skill quando ela já cobre essa propriedade, sem perguntar duas vezes. Grave cada resposta no valor correspondente, imediatamente após `=`, sem inventar defaults; se o template usa tokens `@@...@@`, substitua-os pela resposta explícita equivalente. Essa regra também vale para novas propriedades vazias adicionadas futuramente: acrescente uma pergunta obrigatória se nenhuma pergunta atual as cobrir. Valores preenchidos (incluindo referências como `${URL_APIM}` e `${API_KEY_ICO}`) não estão vazios e devem ser preservados, salvo se a skill pedir explicitamente uma configuração diferente. Segredos são a exceção de segurança: nunca solicitá-los na conversa nem gravá-los em texto claro; manter `${OIDC_CLIENT_SECRET}` e orientar o uso de secret manager/variável segura, mesmo que o template recebido tenha o valor do segredo vazio.

No template atual, a conferência das propriedades e perguntas fica assim:

| Propriedade | Estado no template | Tratamento/pergunta |
| --- | --- | --- |
| `quarkus.http.port` | Token `@@HTTP_PORT@@` | Já coberta pela pergunta obrigatória de porta HTTP (`-HttpPort`); inserir a resposta depois de `=`. |
| `quarkus.oidc.auth-server-url` | Token `@@OIDC_AUTH_SERVER_URL@@` | Já coberta pela pergunta obrigatória da URL do realm (`-OidcAuthServerUrl`); inserir a resposta depois de `=`. |
| `quarkus.oidc.client-id` | Token `@@OIDC_CLIENT_ID@@` | Já coberta pela pergunta obrigatória do Client ID (`-OidcClientId`); inserir a resposta depois de `=`. |
| `quarkus.oidc.credentials.secret` | `${OIDC_CLIENT_SECRET}` | Não perguntar o segredo; conservar a referência à variável segura e não substituir por valor literal. |
| `url.apim` | `${URL_APIM}` | Referência preenchida; conservar e orientar configuração da variável de ambiente no runtime. |
| `api.key.acx` | `${API_KEY_@@PREFIXO_UPPER@@}` | Referência preenchida, com token de prefixo; parametrizar o nome da variável e nunca pedir/gravar seu valor secreto. |

No conteúdo de `<prop>` fornecido pelo usuário, `quarkus.http.port=`, `quarkus.oidc.auth-server-url=` e `quarkus.oidc.client-id=` já correspondem às três perguntas obrigatórias existentes. Portanto, reutilize as respectivas respostas, não crie perguntas duplicadas e grave-as depois do `=`. `quarkus.oidc.credentials.secret=` é atendida pela exceção de segurança acima: usar `${OIDC_CLIENT_SECRET}`, não solicitar o segredo em texto claro.

**Obrigatórios (sempre perguntar):**

1. **Pasta completa do projeto** (`-Destination`) — usada exatamente como informada. Exemplos: Windows `C:\dev\<repositorio>`, Linux `/home/<usuario>/dev/<repositorio>`, macOS `/Users/<usuario>/dev/<repositorio>`. Assim que o usuário informar o destino, verificar imediatamente se ele existe e contém conteúdo, antes de pedir os demais dados do scaffold. Se já existir nele uma estrutura MCP (por exemplo `pom.xml`, `src/`, `.mvn/`, `mvnw` ou `catalog-info.yaml`), avisar que o projeto já existe e encerrar a execução, sem gerar o scaffold nem alterar ou sobrescrever arquivos. Por segurança, também encerrar sem alteração se o destino existir e não estiver vazio, ainda que não pareça ser uma estrutura MCP. Um diretório existente e vazio pode ser usado. O script deve repetir essa verificação como proteção final antes da escrita. O diretório do plano é uma resposta separada e não deve ser derivado deste destino.
2. **Sigla do sistema cujas APIs viram tools** (`-Sigla`), ex.: `SIXPTO`.
3. **Sistema consumidor/dono do MCP** (`-Sistema`), ex.: `SIACX` (vai para `spec.system` do `catalog-info.yaml` e para o nome do repositório).
4. **Pacote base Java e `groupId` Maven** (`-BasePackage`) — pergunta obrigatória e resposta obrigatória em toda execução. Pergunta literal: **"Qual pacote base Java e groupId Maven você deseja usar? Informe o nome completo, por exemplo br.com.xpto.sixpto.mcp."** Solicite o nome completo, mas não fixe nem derive `br.com.xpto.` (ou qualquer outro prefixo): o valor inteiro vem da resposta do usuário. Não comece a geração se não houver uma resposta explícita. O valor informado é usado exatamente no `pom.xml`, nos pacotes Java, nos caminhos e no README, após validação sintática.
5. **Porta HTTP** (`-HttpPort`) — perguntar sempre. Pergunta literal: **"Qual porta HTTP o servidor MCP deve usar? Informe um número de 1 a 65535."** Será escrita em `quarkus.http.port=`.
6. **URL do realm OIDC** (`-OidcAuthServerUrl`) — perguntar sempre. Pergunta literal: **"Qual é a URL absoluta do realm OIDC/Keycloak que este servidor deve usar?"** Aceitar somente URL `http://` ou `https://`; será escrita em `quarkus.oidc.auth-server-url=`.
7. **Versão do Java** (`-JavaVersion`): opções `17`, `21` ou `25`.
8. **Client ID OIDC** (`-OidcClientId`) do Keycloak. Pergunta literal: **"Qual é o Client ID OIDC/Keycloak deste servidor?"** Será escrito em `quarkus.oidc.client-id=`. O segredo não deve ser solicitado nem registrado na conversa; `quarkus.oidc.credentials.secret` continua usando `${OIDC_CLIENT_SECRET}`, que deve ser fornecida como variável segura no ambiente de execução.

**Insumos das funcionalidades (perguntar sempre; resposta pode ser "não possuo"):**

9. **Pasta das specs** — ex.: Windows `C:\docs\<sistema>\specs`, Linux `/home/<usuario>/docs/<sistema>/specs`, macOS `/Users/<usuario>/docs/<sistema>/specs`.
10. **Pasta do Swagger/OpenAPI das APIs** — ex.: Windows `C:\docs\<sistema>\swagger`, Linux `/home/<usuario>/docs/<sistema>/swagger`, macOS `/Users/<usuario>/docs/<sistema>/swagger`. Se o usuário não possuir ou não informar essa pasta, não encerrar a funcionalidade por falta de Swagger: avaliar as specs e demais documentos fornecidos e, se eles definirem o contrato suficiente, criar `<destino>/docs/swagger/openapi.yaml` antes de gerar Resources e Tools.
11. **Pasta da DDL** — ex.: Windows `C:\docs\<sistema>\ddl`, Linux `/home/<usuario>/docs/<sistema>/ddl`, macOS `/Users/<usuario>/docs/<sistema>/ddl`.

Validar que as pastas de specs e DDL informadas existem e contêm arquivos; se não, perguntar novamente. A pasta Swagger é opcional quando não existir: nesse caso seguir a regra de geração a partir da documentação abaixo. Se o usuário informar uma pasta Swagger, validar que ela existe e contém arquivos; se não, perguntar novamente ou oferecer o fluxo de geração a partir da documentação.

**Opcionais (apresentar os valores derivados/padrão e pedir confirmação):**

| Parâmetro | Padrão |
| --- | --- |
| `-Prefixo` | sigla sem o `SI` inicial (`SIXPTO` → `XPT`) |
| `-ArtifactId` | `mcp-servidor-<prefixo>` |
| `-RepoName` | `<sistema>-backend-mcp-server-<sigla>` |
| `-GithubOrg` | `caixagithub` |
| `-Owner` | `group:default/g_az_box_cxiar` |
| `-FeedbackEmail` | `cxnde04@corp.caixa.gov.br` |
| `-SonarProjectKey` | `sonarqube-produtos4/<repo>` |

## 2. Derivações e tokens

Exemplo com `-Sigla SIXPTO -BasePackage br.com.xpto.sixpto.mcp` (pacote mostrado apenas como exemplo de resposta do usuário):

| Item | Regra | Exemplo |
| --- | --- | --- |
| Prefixo (variáveis/classes) | sigla sem `SI` inicial | `XPT` / `Xpt` |
| Pacote base e groupId Maven | valor completo respondido pelo usuário; obrigatório, sem default nem prefixo fixo | `br.com.xpto.sixpto.mcp` (apenas exemplo) |
| ArtifactId / `.iml` | `mcp-servidor-<prefixo>` | `mcp-servidor-xpto` |
| Repositório | `backend-mcp-server-<sigla>` | `backend-mcp-server-sixpto` |
| Variáveis de ambiente de integração | `URL_APIM`, `API_KEY_<PREFIXO>`, `OIDC_CLIENT_SECRET` | `API_KEY_XPT` |
| Classes futuras | `Mcp<Prefixo><Dominio>Tools`, `<Prefixo>Mcp<Dominio>Resource` | `McpXptoUnidadesTools` |

Tokens do template (`@@NOME@@`): `BASE_PACKAGE`, `PACKAGE_DIR` (somente em caminhos), `PACKAGE_PATH`, `ARTIFACT_ID` (conteúdo e nome do `.iml`), `JAVA_VERSION`, `HTTP_PORT`, `REPO_NAME`, `SIGLA`, `SISTEMA`, `PREFIXO_UPPER`, `OIDC_AUTH_SERVER_URL`, `OIDC_CLIENT_ID`, `GITHUB_ORG`, `OWNER`, `FEEDBACK_EMAIL`, `SONAR_PROJECT_KEY`. O script falha, sem gravar nada, se sobrar algum token.

## 3. Execução do scaffold

```powershell
& '<skill>\scripts\new-mcp-quarkus.ps1' -Destination '<pasta-completa-do-projeto>' `
  -Sigla '<SIGLA>' -Sistema '<SISTEMA>' -BasePackage '<pacote-base-completo-respondido-pelo-usuario>' `
  -JavaVersion '<17|21|25>' -HttpPort <porta> -OidcAuthServerUrl '<url-absoluta-do-realm>' `
  -OidcClientId '<client-id>'
```

Acrescente os opcionais confirmados (ex.: `-Prefixo`). `-BasePackage` é obrigatório e nunca é derivado. Em Linux/macOS, executar com `pwsh`.

Após executar o script, conferir `<destino>/src/main/resources/application.properties`: confirmar que a porta, a URL do realm e o Client ID informados aparecem à direita de `=`, que não restou token `@@...@@` e que nenhuma propriedade ativa não secreta ficou vazia. Se encontrar outra propriedade vazia, interromper a geração, perguntar pelo valor e atualizar o arquivo antes de validar. O segredo OIDC deve continuar como `${OIDC_CLIENT_SECRET}`.

Estrutura gerada:

```text
<destino>/
├── .dockerignore, .gitignore, catalog-info.yaml, Dockerfile, iniciar.ps1, parar.ps1, <artifactId>.iml
├── mvnw, mvnw.cmd, pom.xml, README.md
├── .mvn/wrapper/ (maven-wrapper.properties, MavenWrapperDownloader.java)
├── certs/ (api.caixa, api.des.caixa, caixa-ca, login.des.caixa, login.prd.caixa — .crt públicos)
└── src/
    ├── main/docker/ (Dockerfile.jvm, .legacy-jar, .native, .native-micro)
    ├── main/java/<pacote>/
    │   ├── dto/ (AtributosRequest, UsuarioDTO)
    │   ├── enums/ (RespostaEnum)
    │   ├── exception/ (GeneralException, ServiceException)
    │   ├── resource/ (package-info.java — sem funcionalidade)
    │   ├── tools/ (package-info.java — sem funcionalidade)
    │   └── utils/ (Constantes, TokenUtils, UtilTools)
    ├── main/resources/application.properties
    └── test/java/<pacote>/ (dto, enums, exception, utils — testes com 100% de cobertura)
```

## 4. Funcionalidades (Resource e Tools)

- **Specs, Swagger e DDL informados:** ler todos os arquivos e gerar as classes conforme [references/guia-geracao-funcionalidades.md](references/guia-geracao-funcionalidades.md): uma classe `tools` e um `resource` por domínio/tag do Swagger, testes com 100% de cobertura, coleção Postman em `postman/` e seção **Tools MCP disponíveis** do README atualizada. Antes de gerar, apresentar ao usuário a lista de tools propostas (nome, endpoint do Swagger, argumentos) e pedir confirmação; registrar no plano.
- **Pasta Swagger ausente ou não informada:** usar os arquivos de especificação e demais documentos fornecidos como fonte para criar `<destino>/docs/swagger/openapi.yaml`. Só documentar paths, métodos, parâmetros, schemas e respostas que estejam explícitos nesses materiais; não inventar endpoints nem completar lacunas por suposição. Mostrar ao usuário o contrato resumido (paths e métodos, parâmetros e schemas inferidos) e pedir confirmação antes de usar o OpenAPI gerado para implementar. Registrar no plano a origem documental, as lacunas e a confirmação. Depois de confirmado, tratar o arquivo gerado como contrato técnico para gerar Resources, Tools, testes, Postman e README.
- **Documentação insuficiente ou conflitante:** se os documentos não definirem o endpoint ou houver ambiguidade/divergência, perguntar ao usuário pelos detalhes faltantes e não gerar a parte afetada até obter confirmação. Sem documentos que permitam derivar um contrato, não gerar funcionalidade e registrar a lacuna no plano. Sem spec, descrições e regras de negócio vêm do Swagger (`summary`/`description`) somente mediante confirmação do usuário. Sem DDL, validar apenas o que os documentos e o Swagger definirem (tipos, `pattern`, `maxLength`, `enum`); não inventar restrições.
- **Nenhum insumo informado:** o projeto fica **sem funcionalidade** (apenas os `package-info.java`); registrar no plano e informar o usuário.

## 5. Validação obrigatória

No projeto gerado (registrar comandos e resultados no plano):

1. `./mvnw test` (Linux/macOS) ou `.\mvnw.cmd test` (Windows). Se o wrapper falhar por proxy (HTTP 407), usar o Maven local instalado (`mvn test`). O JDK em uso deve ser **igual ou superior** à versão escolhida (`AtributosRequest` e `RespostaEnum` usam Lombok 1.18.32; se o JDK não processar as anotações, gerar getters/setters explícitos e registrar no plano).
2. Conferir a cobertura em `target/site/jacoco/index.html` (100% nas classes geradas).
3. `./mvnw package` (ou `mvn package`). No Windows, encerrar antes qualquer processo Java que esteja usando o `quarkus-run.jar` deste projeto, pois isso pode bloquear arquivos em `target/quarkus-app/lib`.
4. Subir localmente com as variáveis de ambiente definidas (`URL_APIM`, `API_KEY_<PREFIXO>` e `OIDC_CLIENT_SECRET`). A porta, o realm OIDC e o client ID já são escritos no `application.properties` com as respostas coletadas. No Windows, executar `.\iniciar.ps1`; o script valida os placeholders de ambiente e a versão do Java, gera o pacote se `target/quarkus-app/quarkus-run.jar` ainda não existir, inicia o processo em segundo plano, grava o PID em `target/application.pid`, salva stdout/stderr em `target/` e aguarda o health check. `.\iniciar.ps1 -Rebuild` força um novo `package`. Para Java fora do `JAVA_HOME`/`PATH`, pode-se informar `-JavaPath`. No Linux/macOS, executar `java -jar target/quarkus-app/quarkus-run.jar`. Usar o `java` do JDK de build (`$JAVA_HOME/bin/java`; Windows: `%JAVA_HOME%\bin\java.exe`), pois o `java` do PATH pode ser antigo (`UnsupportedClassVersionError`). Se o Keycloak não estiver acessível na máquina, apenas para o teste local usar `-Dquarkus.oidc.tenant-enabled=false` (nunca em configuração versionada).
5. Health check: `curl --noproxy "*" -m 15 http://localhost:<porta>/health` (Windows: `curl.exe`) deve retornar `"status": "UP"` (a inicialização pode levar ~20 s; o script do Windows aguarda até 90 s). Sem token, `/mcp` deve responder `401`. Depois da validação, parar no Windows com `.\parar.ps1`; o script verifica se o PID registrado corresponde ao `quarkus-run.jar` deste projeto antes de encerrá-lo. No Linux/macOS, interromper o processo com `Ctrl+C`.
6. Confirmar no projeto gerado que `.gitignore` contém `/iniciar.ps1` e `/parar.ps1`. Esses arquivos são copiados do template sem parametrização e não devem ser omitidos do scaffold.
7. Docker (opcional): o `Dockerfile` copia `certs/` (já gerada pelo scaffold com os `.crt` corporativos) para o trust store e valida com `grep -i caixa`. Se algum certificado expirar ou mudar, substituir o arquivo em `certs/` e registrar no plano.

## Resultado esperado

Projeto MCP compilando, com testes passando e health check `UP`; tools geradas e rastreáveis ao Swagger/spec/DDL quando os insumos forem informados, ou estrutura sem funcionalidade quando não forem; plano atualizado com todo o histórico.
