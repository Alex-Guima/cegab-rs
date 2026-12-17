# @@REPO_NAME@@

Servidor MCP (Model Context Protocol) do sistema **@@SIGLA@@**, consumido pelo **@@SISTEMA@@**, construído com Quarkus e a extensão `quarkus-mcp-server-http`.

## Stack

| Item | Versão |
| --- | --- |
| Java (`maven.compiler.release`) | @@JAVA_VERSION@@ |
| Quarkus | 3.38.2 |
| Quarkus MCP Server | 1.12.0 |
| Testes | JUnit 5 + JaCoCo 0.8.14 |

## Estrutura

```text
src/main/java/@@PACKAGE_PATH@@/
├── dto/        # DTOs (usuário do token, atributos de requisição)
├── enums/      # RespostaEnum (códigos e mensagens de retorno)
├── exception/  # GeneralException e ServiceException
├── resource/   # Endpoints REST /api/** que delegam para as tools
├── tools/      # Tools MCP (@Tool) expostas em /mcp
└── utils/      # Constantes, TokenUtils e UtilTools (chamada HTTP ao APIM)
```

## Variáveis de ambiente

| Variável | Uso |
| --- | --- |
| `URL_APIM` | URL base do APIM |
| `API_KEY_@@PREFIXO_UPPER@@` | API key enviada no cabeçalho `apikey` (propriedade `api.key.acx`) |
| `OIDC_CLIENT_SECRET` | Segredo do client OIDC (obrigatório, nunca versionar) |

A porta HTTP, CORS (`true`), nível de log MCP (`INFO`), URL do realm OIDC e client ID OIDC são definidos em `src/main/resources/application.properties` com os valores informados durante a geração.
O segredo do client OIDC permanece externalizado em `OIDC_CLIENT_SECRET` e deve ser fornecido por secret manager/ambiente seguro.

## Executar

```shell
./mvnw quarkus:dev
```

- MCP (Streamable HTTP): `http://localhost:<porta>/mcp`
- Health: `http://localhost:<porta>/health`
- Endpoints REST de diagnóstico: `http://localhost:<porta>/api/...`

`/mcp` e `/api/*` exigem Bearer token OIDC; `/health/*` é público.

## Testes e cobertura

```shell
./mvnw test
```

O relatório JaCoCo é gerado em `target/site/jacoco/`.

## Empacotar

```shell
./mvnw package
java -jar target/quarkus-app/quarkus-run.jar
```

## Docker

O `Dockerfile` registra no trust store os certificados corporativos públicos da pasta `certs/` (`.crt`, sem chave privada). Se algum certificado expirar ou mudar, substitua o arquivo correspondente antes do build:

```shell
docker build -t @@ARTIFACT_ID@@ .
```

## Tools MCP disponíveis

_Nenhuma tool cadastrada: projeto gerado sem specs, Swagger e DDL._
