package br.gov.caixa.siico.mcp.tools;

import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

@ApplicationScoped
public class McpIcoLocalidadeTools {

    private static final Logger logger =
            LoggerFactory.getLogger(McpIcoLocalidadeTools.class);
    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    private static final String SIGLA_UF = "sigla-uf";
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    @ConfigProperty(name = "ico.endpoint.localidades.municipios", defaultValue = "/municipios")
    String pathMunicipios;

    @ConfigProperty(name = "ico.endpoint.localidades.v1", defaultValue = "/informacoes-corporativas-publicas/v1/localidades")
    String endpointLocalidadesV1;

    @ConfigProperty(name = "ico.endpoint.localidades.v2", defaultValue = "/informacoes-corporativas-publicas/v2/localidades")
    String endpointLocalidadesV2;

    @ConfigProperty(name = "url.apim")
    String urlApim;

    @ConfigProperty(name = "api.key.acx")
    String apiKeyAcx;

    @Tool(name = "consulta-bairros-por-municipio",
            title = "Consulta localidade por Bairros (Lista de Bairros de um Município)",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte a LISTA de BAIRROS 
                    de um município específico (retorna os nomes dos bairros).
                    Use APENAS para obter a lista de bairros de um município.
                    NÃO use para buscar correspondentes - use "consulta-correspondentes" para isso.
                    @Args:
                        codigoMunicipio (String): Código do município.
                    @Returns:
                        _type_: Retorna a lista de nomes de bairros do municipio.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta Bairros (Lista de Bairros de um Município)",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaBairrosPorLocalidade(
            @ToolArg(description = "Código do município para consulta de bairros.") String codigoMunicipio) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put("codigo-localidade", codigoMunicipio);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/bairros", null, filtros);
    }

    @Tool(name = "consulta-bairro-por-codigo",
            title = "Consulta Município por Bairro e por Código",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte os 
                    dados de um bairro por código.
                    @Args:
                        codigoBairro (String): Código do bairro.
                    @Returns:
                        _type_: Retorna os dados do bairro.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta Município por Bairro e por Código",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaBairroPorCodigo(
            @ToolArg(description = "Código do bairro.") String codigoBairro) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/bairros", codigoBairro, new LinkedHashMap<>());
    }

    @Tool(name = "consulta-cep",
            title = "Consulta Município por CEP",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte os 
                    dados de município por CEP.
                    @Args:
                        cep (String): CEP no formato NNNNN-NNN.
                    @Returns:
                        _type_: Retorna os dados do CEP informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta CEP",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCep(
            @ToolArg(description = "CEP no formato NNNNN-NNN.") String cep) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/ceps", cep, new LinkedHashMap<>());
    }

    @Tool(name = "consulta-logradouros",
            title = "Consulta Município por Logradouros",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte os
                    logradouros por bairro, com filtro opcional por tipo.
                    @Args:
                        filtros (map): Informe codigo-bairro e opcionalmente tipo.
                    @Returns:
                        _type_: Retorna os logradouros encontrados.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta Logradouros",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaLogradouros(Map<String, ?> filtros) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/logradouros", null, filtros);
    }

    @Tool(name = "consultaLogradourosBairro",
            title = "Consulta Logradouros por Bairro",
            description = "Consulta os logradouros de um bairro, informando o código do bairro e o tipo.",
            annotations = @Tool.Annotations(
                    title = "Consulta Logradouros por Bairro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaLogradourosBairro(
            @ToolArg(name = "codigo-bairro", description = "Código do bairro.") String codigoBairro,
            @ToolArg(name = "tipo", description = "Tipo de logradouro, por exemplo rua.") String tipo) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put("codigo-bairro", codigoBairro);
        filtros.put("tipo", tipo);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/logradouros", null, filtros);
    }

    @Tool(name = "consulta-municipios-por-uf",
            title = "Consulta Municípios por UF",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte os municípios
                    de uma Unidade Federativa (UF).
                    @Args:
                        siglaUf (String): Sigla da Unidade Federativa (UF), por exemplo SP, RJ.
                    @Returns:
                        _type_: Retorna os municípios da UF informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta Municípios por UF",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaMunicipiosPorUf(
            @ToolArg(description = "Sigla da Unidade Federativa, por exemplo SP.") String siglaUf) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaMunicipiosV1(siglaUf, null);
    }

    @Tool(name = "consulta-municipios-v1",
            title = "Consulta Município por Municípios V1",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte os
                    municípios por UF e opcionalmente por nome.
                    @Args:
                        siglaUf (String): Sigla da UF.
                        nome (String): Nome do município (opcional).
                    @Returns:
                        _type_: Retorna os municípios encontrados.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta Municípios V1",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaMunicipiosV1(
            @ToolArg(description = "Sigla da Unidade Federativa, por exemplo SP.") String siglaUf,
            @ToolArg(description = "Nome do município.", required = false) String nome) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        Map<String, Object> filtros = new LinkedHashMap<>();
        if (siglaUf != null && !siglaUf.isBlank()) {
            filtros.put(SIGLA_UF, siglaUf.trim());
        }
        if (nome != null && !nome.isBlank()) {
            filtros.put("nome", nome.trim());
        }
        return consultaPorEndpoint(endpointLocalidadesV1 + pathMunicipios, null, filtros);
    }

    @Tool(name = "consultaMunicipioUf",
            title = "Consulta Município por UF e Nome",
            description = "Consulta municípios pela sigla da UF e, opcionalmente, pelo nome do município.",
            annotations = @Tool.Annotations(
                    title = "Consulta Município por UF e Nome",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaMunicipioUf(
            @ToolArg(name = SIGLA_UF, description = "Sigla da Unidade Federativa, por exemplo SP.") String siglaUf,
            @ToolArg(name = "nome", description = "Nome do município.", required = false) String nome) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        Map<String, Object> filtros = new LinkedHashMap<>();
        if (siglaUf != null && !siglaUf.isBlank()) {
            filtros.put(SIGLA_UF, siglaUf.trim());
        }
        if (nome != null && !nome.isBlank()) {
            filtros.put("nome", nome.trim());
        }
        return consultaPorEndpoint(endpointLocalidadesV1 + pathMunicipios, null, filtros);
    }

    public JsonNode consultaMunicipiosV1(Map<String, ?> filtros) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaPorEndpoint(endpointLocalidadesV1 + pathMunicipios, null, filtros);
    }

    @Tool(name = "consulta-municipio-por-codigo",
            title = "Consulta Município por Código",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte os dados 
                    de um município por código.
                    @Args:
                        codigoMunicipio (String): Código do município.
                    @Returns:
                        _type_: Retorna os dados do município.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta Município por Código",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaMunicipioPorCodigo(
            @ToolArg(description = "Código do município.") String codigoMunicipio) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaPorEndpoint(endpointLocalidadesV1 + pathMunicipios, codigoMunicipio, new LinkedHashMap<>());
    }

    @Tool(name = "consulta-pais",
            title = "Consulta Município por País",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte países pelos filtros informados.
                    @Args:
                        filtros (map): Filtros opcionais: codigo-pais, nome,
                        codigo-instituicao, codigo-pais-externo.
                    @Returns:
                        _type_: Retorna os países encontrados.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta País",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaPais(Map<String, ?> filtros) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/pais", null, filtros);
    }

    @Tool(name = "consulta-uf-por-sigla",
            title = "Consulta Município por Sigla da UF",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte uma UF pela sigla.
                    @Args:
                        siglaUf (String): Sigla da UF.
                    @Returns:
                        _type_: Retorna os dados da UF.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta UF por Sigla",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUfPorSigla(
            @ToolArg(description = "Sigla da UF.") String siglaUf) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put(SIGLA_UF, siglaUf);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/ufs", null, filtros);
    }

    @Tool(name = "consulta-ufs",
            title = "Consulta Município por UFs",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte todas as UFs.
                    @Returns:
                        _type_: Retorna a lista de UFs.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta UFs",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUfs() {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        return consultaPorEndpoint(endpointLocalidadesV1 + "/ufs/", null, new LinkedHashMap<>());
    }

    @Tool(name = "consulta-municipios-v2-por-codigo-ibge",
            title = "Consulta Município por Municípios V2 e por Código IBGE",
            description = """
                    Para utilizar essa ferramenta, precisar estar EXPRESSO na frase a 
                    palavra MUNICIPIOS OU MUNICÍPIO, então consulte os municípios da 
                    versão v2 por código IBGE.
                    @Args:
                        codigoIbge (String): Um ou mais códigos IBGE separados por vírgula.
                    @Returns:
                        _type_: Retorna os municípios encontrados.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta Municípios V2 por Código IBGE",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaMunicipiosV2PorCodigoIbge(
            @ToolArg(description = "Um ou mais códigos IBGE separados por vírgula.") String codigoIbge) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put("codigo-ibge", codigoIbge);
        return consultaPorEndpoint(endpointLocalidadesV2 + pathMunicipios, null, filtros);
    }

    private JsonNode consultaPorEndpoint(String endpoint, Object codigoPath, Map<String, ?> filtros) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        ObjectMapper objectMapper = new ObjectMapper();

        try {
            Map<String, Object> filtrosPresentes = new LinkedHashMap<>();
            if (filtros != null) {
                filtros.forEach((chave, valor) -> {
                    if (valor != null) {
                        filtrosPresentes.put(chave, valor);
                    }
                });
            }
            filtrosPresentes.remove("pagina");

            StringBuilder urlBuilder = new StringBuilder(urlApim)
                    .append(endpoint);

            if (codigoPath != null) {
                if (!endpoint.endsWith("/")) {
                    urlBuilder.append("/");
                }
                urlBuilder.append(encode(String.valueOf(codigoPath)));
            }

            if (!filtrosPresentes.isEmpty()) {
                String parametros = filtrosPresentes.entrySet().stream()
                        .map(filtro -> filtro.getKey() + "="
                                + encode(String.valueOf(filtro.getValue())))
                        .reduce((primeiro, segundo) -> primeiro + "&" + segundo)
                        .orElse("");
                urlBuilder.append("?").append(parametros);
            }

            String urlIco = urlBuilder.toString();
            logger.info("urlIco - consultaPorEndpoint {} ", urlIco);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlIco))
                    .timeout(Duration.ofSeconds(Constantes.INFO_DURATION))
                    .header(Constantes.INFO_AUTHORIZATION, Constantes.INFO_NO_AUTH)
                    .header(Constantes.INFO_APIKEY, apiKeyAcx)
                    .header(Constantes.INFO_CONTENT_TYPE, Constantes.INFO_APPLICATION_JSON)
                    .GET()
                    .build();

            HttpResponse<String> response =
                    HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

            logger.info(Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO, response.statusCode());

            JsonNode json = objectMapper.readTree(response.body());
            if (json.has(Constantes.ERRO)) {
                return objectMapper.createObjectNode()
                        .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);
            }

            return json;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_THREAD, nomeMetodo, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);
        } catch (Exception e) {
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_GERAL, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, e.getMessage());
        }
    }

    static String obterPaginaOuPadrao(Map<String, ?> filtros) {
        if (filtros == null) {
            return "1";
        }

        Object pagina = filtros.get("pagina");
        if (pagina == null) {
            return "1";
        }

        String valorPagina = String.valueOf(pagina).trim();
        return valorPagina.isEmpty() ? "1" : valorPagina;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
