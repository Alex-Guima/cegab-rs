package br.gov.caixa.siico.mcp.tools;

import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpIcoUnidadesToolsTest {

    private static final String CAMPO_RESULTADO = "resultado";
    private static final String CAMPO_SUCESSO = "sucesso";
    private static final String PATH_MUNICIPIOS = endpointConfigurado("pathMunicipios");
    private static final String UNIDADE = "4174";
    private static final String UF = "DF";
    private static final String TIPO = "1";
    private static final String LOCALIDADE = "9701";
    private static final String BAIRRO = "10";
    private static final String ENDPOINT_LOCALIDADES_V1 = endpointConfigurado("endpointLocalidadesV1");

    private final AtomicReference<String> requisicaoPath = new AtomicReference<>();
    private final AtomicReference<String> requisicaoQuery = new AtomicReference<>();
    private HttpServer server;
    private McpIcoLocalidadeTools tools;
    private McpIcoUnidadesTools unidadesTools;
    private int statusResposta = 200;
    private String corpoResposta = "{\"resultado\":\"sucesso\"}";

    private static String endpointConfigurado(String campo) {
        try {
            return McpIcoLocalidadeTools.class.getDeclaredField(campo)
                    .getAnnotation(ConfigProperty.class).defaultValue();
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    @BeforeEach
    void configurarServidorHttp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requisicaoPath.set(exchange.getRequestURI().getRawPath());
            requisicaoQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] corpo = corpoResposta.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(statusResposta, corpo.length);
            try (var output = exchange.getResponseBody()) {
                output.write(corpo);
            }
        });
        server.start();

        tools = new McpIcoLocalidadeTools();

        tools.pathMunicipios = PATH_MUNICIPIOS;
        tools.endpointLocalidadesV1 = ENDPOINT_LOCALIDADES_V1;
        tools.urlApim = "http://127.0.0.1:" + server.getAddress().getPort();
        tools.apiKeyAcx = "chave-de-teste";

        unidadesTools = new McpIcoUnidadesTools();
        unidadesTools.urlApim = tools.urlApim;
        unidadesTools.apiKeyAcx = tools.apiKeyAcx;
    }

    @AfterEach
    void encerrarServidorHttp() {
        server.stop(0);
        Thread.interrupted();
    }

    @Test
    void deveConsultarMunicipiosPorUfENome() {
        JsonNode resposta = tools.consultaMunicipioUf("SP", "São Paulo");

        assertNotNull(resposta);
        assertEquals(CAMPO_SUCESSO, resposta.get(CAMPO_RESULTADO).asText());
        assertEquals(ENDPOINT_LOCALIDADES_V1 + PATH_MUNICIPIOS, requisicaoPath.get());
        assertTrue(requisicaoQuery.get().contains("sigla-uf=SP"));
        assertTrue(requisicaoQuery.get().contains("nome=S%C3%A3o+Paulo"));
    }

    @Test
    void deveConsultarMunicipiosApenasPorUf() {
        JsonNode resposta = tools.consultaMunicipiosPorUf("RJ");

        assertNotNull(resposta);
        assertEquals(CAMPO_SUCESSO, resposta.get(CAMPO_RESULTADO).asText());
        assertEquals(ENDPOINT_LOCALIDADES_V1 + PATH_MUNICIPIOS, requisicaoPath.get());
        assertEquals("sigla-uf=RJ", requisicaoQuery.get());
    }

    @Test
    void deveConsultarMunicipiosV1ComMapFiltros() {
        JsonNode resposta = tools.consultaMunicipiosV1(Map.of("sigla-uf", "MG", "nome", "Belo Horizonte"));

        assertNotNull(resposta);
        assertEquals(CAMPO_SUCESSO, resposta.get(CAMPO_RESULTADO).asText());
        assertEquals(ENDPOINT_LOCALIDADES_V1 + PATH_MUNICIPIOS, requisicaoPath.get());
        assertTrue(requisicaoQuery.get().contains("sigla-uf=MG"));
        assertTrue(requisicaoQuery.get().contains("nome=Belo+Horizonte"));
    }

    @Test
    void deveConsultarLogradourosPorCodigoBairroETipo() {
        JsonNode resposta = tools.consultaLogradourosBairro("3803", "rua");

        assertNotNull(resposta);
        assertEquals(CAMPO_SUCESSO, resposta.get(CAMPO_RESULTADO).asText());
        assertEquals(ENDPOINT_LOCALIDADES_V1 + "/logradouros", requisicaoPath.get());
        assertEquals("codigo-bairro=3803&tipo=rua", requisicaoQuery.get());
    }

    private void assertSucesso(JsonNode resposta) {
        assertEquals(CAMPO_SUCESSO, resposta.get(CAMPO_RESULTADO).asText(), resposta::toString);
    }

    @Test
    void deveConsultarUnidadesV1() {
        assertSucesso(unidadesTools.consultaCorrespondentesDaUnidade(UNIDADE));
        assertEquals(McpIcoUnidadesTools.ENDPOINT_UNIDADES_V1 + "/" + UNIDADE + "/correspondentes",
                requisicaoPath.get());
        assertSucesso(unidadesTools.consultaVinculosDaUnidade(UNIDADE));
        assertSucesso(unidadesTools.consultaUnidadePorSigla("AG"));
        assertSucesso(unidadesTools.consultaUnidadesPorUfENome(UF, "BRASILIA"));
        assertSucesso(unidadesTools.consultaUnidadePorNumeroNatural(UNIDADE));
        assertSucesso(unidadesTools.consultaUnidadesPorUfETipo(UF, TIPO));
        assertSucesso(unidadesTools.consultaUnidadesPorUfELocalidade(UF, LOCALIDADE));
        assertSucesso(unidadesTools.consultaUnidadesPorUfLocalidadeEBairro(UF, LOCALIDADE, BAIRRO));
        assertSucesso(unidadesTools.consultaUnidadesPorUfLocalidadeETipo(UF, LOCALIDADE, TIPO));
        assertSucesso(unidadesTools.consultaUnidadesPorUfLocalidadeBairroETipo(UF, LOCALIDADE, BAIRRO, TIPO));
        assertSucesso(unidadesTools.consultaUnidadesComPenhorPorLocalidade(UF, LOCALIDADE, "S"));
        assertSucesso(unidadesTools.consultaAgenciasPorCep("01001-000"));
        assertSucesso(unidadesTools.consultaUnidadesPorTelefone("61", "34567890"));
    }

    @Test
    void deveConsultarUnidadesV2() {
        assertSucesso(unidadesTools.consultaUnidadesPorUfETipoV2(UF, TIPO));
        assertSucesso(unidadesTools.consultaUnidadesPorCodigoTipoPaginado(TIPO, null));
        assertSucesso(unidadesTools.consultaUnidadesPorSiglaTipoPaginado("AG", "2"));
        assertSucesso(unidadesTools.consultaUnidadePorNumeroNaturalV2(UNIDADE));
        assertTrue(requisicaoPath.get().startsWith(McpIcoUnidadesTools.ENDPOINT_UNIDADES_V2));
    }

    @Test
    void deveRetornarErroQuandoParametrosDeUnidadeInvalidos() {
        assertTrue(unidadesTools.consultaCorrespondentesDaUnidade(null).has(Constantes.ERRO));
        assertTrue(unidadesTools.consultaVinculosDaUnidade("12 34").has(Constantes.ERRO));
        assertTrue(unidadesTools.consultaAgenciasPorCep(null).has(Constantes.ERRO));
        assertTrue(unidadesTools.consultaUnidadePorNumeroNatural("abc").has(Constantes.ERRO));
        assertTrue(unidadesTools.consultaUnidadePorNumeroNaturalV2(null).has(Constantes.ERRO));
    }
}
