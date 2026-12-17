# Guia de geração de funcionalidades (Resource + Tools)

Aplicar este guia somente depois que a estrutura base for criada pelo script e houver documentação suficiente para definir as funcionalidades, além de um contrato Swagger/OpenAPI informado pelo usuário ou criado a partir dos documentos fornecidos e confirmado pelo usuário. Specs e DDL enriquecem regras e validações, mas a DDL é opcional. Os arquivos de [exemplos/](exemplos/) vêm do servidor MCP do SIICO e servem **só como referência de padrão**: nunca copiar endpoints, nomes de domínio, regras ou textos deles para o projeto novo.

## 1. Papel de cada insumo

| Insumo | Fonte de | Uso |
| --- | --- | --- |
| Swagger/OpenAPI (`.json`, `.yaml`, `.yml`), fornecido ou derivado da documentação | Contrato técnico | Paths, métodos HTTP, parâmetros (path/query), obrigatoriedade, tipos, enums, exemplos e schemas de resposta. É a fonte técnica usada para implementar endpoints; quando gerado, cada elemento deve estar sustentado pelos documentos e o usuário deve confirmar o contrato antes da implementação. |
| Specs (`.md`, `.txt`, `.docx` convertido etc.) | Regras de negócio | Quais consultas viram tools, nomes e descrições das tools, exemplos de perguntas do usuário, regras de validação e de negócio, paginação. |
| DDL (`.sql`) | Dicionário de dados | Tipos e tamanhos dos campos (ex.: `CHAR(14)` → CNPJ com 14 dígitos), domínios (`CHECK`), nulidade e comentários (`COMMENT ON`) para descrever argumentos e retornos. |

Regras:

1. Ler **todos** os arquivos das pastas de documentação informadas antes de gerar código; registrar no plano a lista de arquivos lidos.
2. Se a pasta/arquivo Swagger não foi informado, criar `docs/swagger/openapi.yaml` no projeto a partir das specs e demais documentos disponíveis, mas somente quando estes sustentarem o contrato. Registrar a origem de cada operação e elemento relevante no plano, apresentar ao usuário o resumo de paths, métodos, parâmetros e schemas e aguardar confirmação explícita.
3. Endpoint só pode ser implementado se constar no Swagger fornecido ou no OpenAPI derivado e confirmado pelo usuário. Nunca inventar paths, métodos, parâmetros, nomes de campos, códigos ou respostas.
4. Se os documentos não forem suficientes para definir o contrato, ou houver ambiguidade, perguntar ao usuário pelos detalhes faltantes. Não gerar as operações afetadas até obter resposta explícita; se o contrato não puder ser estabelecido, não gerar essa funcionalidade e registrar a lacuna no plano.
5. Divergência entre insumos (ex.: Swagger diz opcional, spec diz obrigatório): perguntar ao usuário qual prevalece e registrar a decisão.
6. Por padrão gerar somente operações `GET` (tools somente leitura, `readOnlyHint = true`, `destructiveHint = false`). Operações `POST/PUT/PATCH/DELETE` apenas se a spec pedir explicitamente **e** o usuário confirmar; nesse caso estender `UtilTools` com o método HTTP necessário (com testes) e marcar a tool com `readOnlyHint = false` e `destructiveHint` coerente.
7. O `url.apim` do projeto é a URL base; o endpoint da tool é o path do Swagger **incluindo** o `basePath`/prefixo do servidor (como `/informacoes-corporativas-publicas/v1/correspondentes` no exemplo). Se o contrato fornecido ou derivado não deixar claro o prefixo publicado no APIM, perguntar.

## 2. Agrupamento e nomes

Considere `<Prefixo>` em PascalCase (ex.: `ICO` → `Ico`) e `<Dominio>` derivado da tag do Swagger (ou do primeiro segmento de recurso, se não houver tags), em PascalCase e sem acentos.

| Artefato | Padrão | Exemplo (referência) |
| --- | --- | --- |
| Classe de tools | `tools/Mcp<Prefixo><Dominio>Tools.java` | `McpIcoCorrespondentesTools` |
| Classe resource | `resource/<Prefixo>Mcp<Dominio>Resource.java` | `IcoMcpCorrespondeResource` |
| Teste das tools | `src/test/.../tools/Mcp<Prefixo><Dominio>ToolsTest.java` | `McpIcoCorrespondentesToolsTest` |
| Teste do resource | `src/test/.../resource/<Prefixo>Mcp<Dominio>ResourceTest.java` | `IcoMcpCorrespondeResourceTest` |
| Nome da tool (`@Tool.name`) | kebab-case, verbo + objeto + filtro | `consulta-correspondentes-por-cnpj` |
| Método Java | camelCase do nome da tool | `consultaCorrespondentesPorCnpj` |
| Path do resource | `@Path("/api/<dominio-kebab>")` + `@Path("/v1/...")` por método | `/api/correspondente/v1/correspondentes/por-cnpj` |
| Postman | `postman/<Prefixo>Mcp<Dominio>Resource.postman_collection.json` | `IcoMcpUnidadeResource.postman_collection.json` |

Uma classe de tools e um resource por domínio/tag. Uma tool por combinação de filtros prevista no Swagger e na spec (como os exemplos fazem para UF, localidade, CEP etc.).

## 3. Classe de tools

Seguir [exemplos/main/tools/McpIcoCorrespondentesTools.java](exemplos/main/tools/McpIcoCorrespondentesTools.java) e [exemplos/main/tools/McpIcoUnidadesTools.java](exemplos/main/tools/McpIcoUnidadesTools.java) (padrão preferido com `executarTool`). Esqueleto:

```java
package <pacote-base>.tools;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.regex.Pattern;

import static <pacote-base>.utils.UtilTools.adicionarObrigatorio;
import static <pacote-base>.utils.UtilTools.adicionarPagina;
import static <pacote-base>.utils.UtilTools.executarTool;

@ApplicationScoped
public class Mcp<Prefixo><Dominio>Tools {

    private static final String NOME_CLASSE = Mcp<Prefixo><Dominio>Tools.class.getName();

    /** Path copiado do Swagger (incluindo o prefixo publicado no APIM). */
    private static final String ENDPOINT_<RECURSO> = "/<path-do-swagger>";

    /** Nome exato do parâmetro de query no Swagger. */
    private static final String PARAM_<NOME> = "<nome-no-swagger>";

    /** Derivado da DDL (ex.: CHAR(14) numérico). */
    private static final Pattern <CAMPO>_PATTERN = Pattern.compile("\\d{14}");

    @ConfigProperty(name = "url.apim")
    String urlApim;

    @ConfigProperty(name = "api.key.acx")
    String apiKeyAcx;

    @Tool(
            name = "<verbo-objeto-por-filtro>",
            title = "<Título curto>",
            description = """
                    <O que a tool faz, segundo a spec.>

                    Utilize esta ferramenta quando <gatilho de uso descrito na spec>.

                    Exemplo:
                    - "<pergunta de exemplo da spec>"

                    @Args:
                        <arg>: <descrição a partir da spec/DDL, com formato e tamanho>.

                    @Returns:
                        <descrição do schema de resposta do Swagger>.
                    """,
            annotations = @Tool.Annotations(
                    title = "<Título curto>",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode <metodo>(
            @ToolArg(description = "<descrição>") String <arg>,
            @ToolArg(description = "Número da página. Padrão 1.", required = false) String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "<metodo>",
                urlApim,
                apiKeyAcx,
                ENDPOINT_<RECURSO>,
                parametros -> {
                    adicionarObrigatorio(parametros, PARAM_<NOME>, <arg>, "<arg>");
                    adicionarPagina(parametros, pagina);
                }
        );
    }
}
```

Regras da classe de tools:

- Parâmetro de path: validar antes (`validarObrigatorio` + `validarPadrao`) e concatenar com `encode(...)`, como em `consultaCorrespondentePorCodigo`.
- Parâmetro de query obrigatório: `adicionarObrigatorio`; opcional: `if (valor != null && !valor.isBlank()) parametros.put(PARAM, valor.trim());`.
- Paginação somente se o Swagger tiver o parâmetro `pagina` (ou equivalente); caso o nome seja outro, usar o nome do Swagger.
- Normalizações disponíveis em `UtilTools`: `normalizarUf`, `somenteNumeros`, `valorNormalizado`, `normalizarLocalidadeParaConsulta`, `normalizarCepParaConsulta`, `encode`. Criar novas validações na própria classe de tools (constantes `Pattern`) com base na DDL.
- Usar `@ToolArg` para descrever cada argumento (descrição vinda da spec/DDL; `required = false` para opcionais).
- **Segurança**: nunca registrar token, `apikey`, segredo ou dado pessoal completo em log. Não reproduzir o log `"Token recebido: {}"` de `McpIcoBancosTools` (exemplo legado com defeito). Dados sensíveis em query (CPF, CNPJ, CEP etc.) devem ser incluídos em `UtilTools.ocultarParametrosSensiveis` se ainda não estiverem cobertos (com teste).
- Sem segredos ou URLs fixas no código: tudo via `application.properties` + variáveis de ambiente.

## 4. Resource

Seguir [exemplos/main/resource/IcoMcpCorrespondeResource.java](exemplos/main/resource/IcoMcpCorrespondeResource.java):

```java
@ApplicationScoped
@Path("/api/<dominio-kebab>")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class <Prefixo>Mcp<Dominio>Resource {

    private static final Logger logger = LoggerFactory.getLogger(<Prefixo>Mcp<Dominio>Resource.class);
    private static final String NOME_CLASSE = <Prefixo>Mcp<Dominio>Resource.class.getName();

    private final Mcp<Prefixo><Dominio>Tools tools;

    public <Prefixo>Mcp<Dominio>Resource(Mcp<Prefixo><Dominio>Tools tools) {
        this.tools = tools;
    }

    @GET
    @Path("/v1/<recurso>/por-<filtro>")
    public Response <metodo>(@QueryParam("<nome-no-swagger>") String <arg>,
                             @QueryParam("pagina") String pagina) {
        logger.info(Constantes.INFO_CLASSE_METODO, NOME_CLASSE, "<metodo>");
        return Response.ok(tools.<metodo>(<arg>, pagina)).build();
    }
}
```

- Um método REST por tool, delegando sem lógica de negócio.
- Nomes de `@QueryParam`/`@PathParam` iguais aos do Swagger.
- `/api/*` exige autenticação OIDC (já configurado no `application.properties`).

## 5. Testes (cobertura 100% das classes novas)

- **Tools** — seguir [exemplos/test/tools/McpIcoCorrespondentesToolsTest.java](exemplos/test/tools/McpIcoCorrespondentesToolsTest.java): `HttpServer` local em `127.0.0.1:0` respondendo JSON; atribuir `urlApim` e `apiKeyAcx` diretamente; cobrir sucesso de cada tool, cada validação inválida (resposta com `sucesso=false`), parâmetros opcionais nulos/vazios, paginação padrão, HTTP não 2xx e corpo vazio. Verificar path e query recebidos pelo servidor (capturar `exchange.getRequestURI()`).
- **Resource** — seguir [exemplos/test/resource/IcoMcpCorrespondeResourceTest.java](exemplos/test/resource/IcoMcpCorrespondeResourceTest.java): subclasse stub da classe de tools que registra os argumentos e devolve um `JsonNode` fixo; validar status 200, entidade e argumentos repassados.
- Não usar `@QuarkusTest` (os testes base não sobem o Quarkus nem o OIDC).
- Executar `mvn test` e conferir `target/site/jacoco/index.html` (ou `jacoco.csv`): linhas e branches das classes novas em 100%.

## 6. Postman e README

- Criar uma coleção por resource seguindo [exemplos/postman/IcoMcpUnidadeResource.postman_collection.json](exemplos/postman/IcoMcpUnidadeResource.postman_collection.json): variável `{{baseUrl}}`, uma requisição por método com exemplos de parâmetros vindos da spec. Diferente do exemplo, incluir no nível da coleção `"auth": { "type": "bearer", "bearer": [{ "key": "token", "value": "{{token}}", "type": "string" }] }` com a variável `token` vazia, pois `/api/*` exige OIDC. Nunca gravar tokens reais.
- Atualizar a seção **Tools MCP disponíveis** do `README.md`: tabela com nome da tool, descrição curta, endpoint APIM e rota REST de diagnóstico.

## 7. Checklist final

- [ ] Toda tool tem endpoint rastreável no Swagger e regra/descrição rastreável na spec.
- [ ] Validações (`Pattern`, obrigatoriedade) coerentes com a DDL.
- [ ] Nenhum endpoint, campo ou regra inventado; lacunas registradas no plano.
- [ ] Nenhum token, apikey ou segredo em log ou código.
- [ ] Testes passando e cobertura 100% nas classes novas.
- [ ] Postman e README atualizados.
