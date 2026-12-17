package br.gov.caixa.siico.mcp.tools;

import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpIcoLocalidadeToolsTest {

    private static final String ESQUEMA_HTTP = "http";
    private static final String HOST = "127.0.0.1";
    private static final String CAMPO_RESULTADO = "resultado";
    private static final String VALOR_SUCESSO = "sucesso";
    private static final String CAMPO_PAGINA = "pagina";
    private static final String CODIGO = "3803";
    private static final String UF = "SP";
    private static final String BARRA = "/";
    private static final String PATH_MUNICIPIOS = BARRA + "municipios";
    private static final String PATH_BAIRROS = BARRA + "bairros";
    private static final String ENDPOINT_V1 = endpointConfigurado("endpointLocalidadesV1");
    private static final String ENDPOINT_V2 = endpointConfigurado("endpointLocalidadesV2");

    private final AtomicReference<String> requisicaoPath = new AtomicReference<>();
    private final AtomicReference<String> requisicaoQuery = new AtomicReference<>();
    private HttpServer server;
    private McpIcoLocalidadeTools tools;
    private String corpoResposta;

    private static String endpointConfigurado(String campo) {
        try {
            return McpIcoLocalidadeTools.class.getDeclaredField(campo)
                    .getAnnotation(ConfigProperty.class).defaultValue();
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    @BeforeEach
    void configurarServidorHttp() throws IOException, URISyntaxException {
        corpoResposta = new ObjectMapper().createObjectNode().put(CAMPO_RESULTADO, VALOR_SUCESSO).toString();
        server = HttpServer.create(new InetSocketAddress(HOST, 0), 0);
        server.createContext(BARRA, exchange -> {
            requisicaoPath.set(exchange.getRequestURI().getRawPath());
            requisicaoQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] corpo = corpoResposta.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, corpo.length);
            try (var output = exchange.getResponseBody()) {
                output.write(corpo);
            }
        });
        server.start();

        tools = new McpIcoLocalidadeTools();

        tools.pathMunicipios = PATH_MUNICIPIOS;
        tools.endpointLocalidadesV1 = ENDPOINT_V1;
        tools.endpointLocalidadesV2 = ENDPOINT_V2;
        tools.urlApim = new URI(ESQUEMA_HTTP, null, HOST, server.getAddress().getPort(), null, null, null).toString();
        tools.apiKeyAcx = "chave-de-teste";
    }

    @AfterEach
    void encerrarServidorHttp() {
        server.stop(0);
        Thread.interrupted();
    }

    private void assertRequisicao(JsonNode resposta, String path, String query) {
        assertEquals(VALOR_SUCESSO, resposta.get(CAMPO_RESULTADO).asText());
        assertEquals(path, requisicaoPath.get());
        assertEquals(query, requisicaoQuery.get());
    }

    @Test
    void deveConsultarBairros() {
        assertRequisicao(tools.consultaBairrosPorLocalidade(CODIGO), ENDPOINT_V1 + PATH_BAIRROS,
                "codigo-localidade=" + CODIGO);
        assertRequisicao(tools.consultaBairroPorCodigo(CODIGO), ENDPOINT_V1 + PATH_BAIRROS + BARRA + CODIGO, null);
    }

    @Test
    void deveConsultarCepELogradouros() {
        assertRequisicao(tools.consultaCep("01001-000"), ENDPOINT_V1 + "/ceps/01001-000", null);

        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put("codigo-bairro", CODIGO);
        filtros.put("tipo", null);
        filtros.put(CAMPO_PAGINA, "2");
        assertRequisicao(tools.consultaLogradouros(filtros), ENDPOINT_V1 + "/logradouros", "codigo-bairro=" + CODIGO);
        assertRequisicao(tools.consultaLogradouros(null), ENDPOINT_V1 + "/logradouros", null);
    }

    @Test
    void deveConsultarMunicipiosIgnorandoFiltrosVazios() {
        assertRequisicao(tools.consultaMunicipiosV1(null, null), ENDPOINT_V1 + PATH_MUNICIPIOS, null);
        assertRequisicao(tools.consultaMunicipiosV1(" ", " "), ENDPOINT_V1 + PATH_MUNICIPIOS, null);
        assertRequisicao(tools.consultaMunicipiosV1(UF, "Santos"), ENDPOINT_V1 + PATH_MUNICIPIOS,
                "sigla-uf=SP&nome=Santos");
        assertRequisicao(tools.consultaMunicipioUf(null, null), ENDPOINT_V1 + PATH_MUNICIPIOS, null);
        assertRequisicao(tools.consultaMunicipioUf(" ", " "), ENDPOINT_V1 + PATH_MUNICIPIOS, null);
        assertRequisicao(tools.consultaMunicipioPorCodigo(CODIGO), ENDPOINT_V1 + PATH_MUNICIPIOS + BARRA + CODIGO,
                null);
    }

    @Test
    void deveConsultarPaisUfsEMunicipiosV2() {
        assertRequisicao(tools.consultaPais(Map.of("nome", "Brasil")), ENDPOINT_V1 + "/pais", "nome=Brasil");
        assertRequisicao(tools.consultaUfPorSigla(UF), ENDPOINT_V1 + "/ufs", "sigla-uf=SP");
        assertRequisicao(tools.consultaUfs(), ENDPOINT_V1 + "/ufs/", null);
        assertRequisicao(tools.consultaMunicipiosV2PorCodigoIbge("3550308"), ENDPOINT_V2 + PATH_MUNICIPIOS,
                "codigo-ibge=3550308");
    }

    @Test
    void deveNaoDuplicarBarraQuandoEndpointTerminaComBarra() {
        tools.pathMunicipios = PATH_MUNICIPIOS + BARRA;

        JsonNode resposta = tools.consultaMunicipioPorCodigo(CODIGO);

        assertRequisicao(resposta, ENDPOINT_V1 + PATH_MUNICIPIOS + BARRA + CODIGO, null);
    }

    @Test
    void deveRetornarErroPadraoQuandoApiRetornaErro() {
        corpoResposta = new ObjectMapper().createObjectNode().put(Constantes.ERRO, "falha").toString();

        assertEquals(Constantes.ERRO_MENSAGEM_SUCESSO, tools.consultaUfs().get(Constantes.ERRO).asText());
    }

    @Test
    void deveRetornarErroQuandoUrlInvalida() {
        tools.urlApim = "url invalida";

        assertTrue(tools.consultaUfs().has(Constantes.ERRO));
    }

    @Test
    void deveRetornarErroPadraoQuandoThreadInterrompida() {
        Thread.currentThread().interrupt();

        assertEquals(Constantes.ERRO_MENSAGEM_SUCESSO, tools.consultaUfs().get(Constantes.ERRO).asText());
        assertTrue(Thread.interrupted());
    }

    @Test
    void deveObterPaginaOuPadrao() {
        assertEquals("1", McpIcoLocalidadeTools.obterPaginaOuPadrao(null));
        assertEquals("1", McpIcoLocalidadeTools.obterPaginaOuPadrao(Map.of()));
        assertEquals("1", McpIcoLocalidadeTools.obterPaginaOuPadrao(Map.of(CAMPO_PAGINA, "  ")));
        assertEquals("4", McpIcoLocalidadeTools.obterPaginaOuPadrao(Map.of(CAMPO_PAGINA, " 4 ")));
        assertNull(requisicaoPath.get());
    }
}
