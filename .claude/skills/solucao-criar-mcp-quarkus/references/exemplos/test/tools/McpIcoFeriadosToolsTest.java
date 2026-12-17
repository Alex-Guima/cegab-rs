package br.gov.caixa.siico.mcp.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import br.gov.caixa.siico.mcp.utils.Constantes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.format.DateTimeParseException;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class McpIcoFeriadosToolsTest {

    private static final String DATA_INICIAL = "28/09/2026";
    private static final String DATA_INICIAL_API = "2026-09-28";
    private static final String CAMPO_RESULTADO = "resultado";
    private static final String QUERY_NACIONAL_DATA_INICIAL = "abrangencia=N&data-inicial=2026-09-28";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<String> requisicaoPath = new AtomicReference<>();
    private final AtomicReference<String> requisicaoQuery = new AtomicReference<>();
    private HttpServer server;
    private McpIcoFeriadosTools tools;
    private int statusResposta = 200;
    private String corpoResposta = "{\"resultado\":\"ok\"}";

    @BeforeEach
    void configurarServidorHttp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requisicaoPath.set(exchange.getRequestURI().getRawPath());
            requisicaoQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] corpo = corpoResposta.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(statusResposta, corpo.length);
            try (var output = exchange.getResponseBody()) {
                output.write(corpo);
            }
        });
        server.start();

        tools = new McpIcoFeriadosTools();
        tools.urlApim = "http://127.0.0.1:" + server.getAddress().getPort();
        tools.apiKeyAcx = "chave-de-teste";
    }

    @AfterEach
    void encerrarServidorHttp() {
        server.stop(0);
        Thread.interrupted();
    }

    @Test
    void deveConverterDataBrasileiraParaFormatoDaApi() {
        assertEquals(DATA_INICIAL_API, McpIcoFeriadosTools.formatarDataParaApi(DATA_INICIAL));
        assertEquals("2024-02-29", McpIcoFeriadosTools.formatarDataParaApi("29/02/2024"));
        assertEquals(DATA_INICIAL_API, McpIcoFeriadosTools.formatarDataParaApi(" 28/09/2026 "));
    }

        @Test
        void deveConsultarAbrangenciasSomenteComDataInicialSemEnviarDataFinal() {
        assertEquals("ok", tools.consultaFeriadosNacionaisPorDataInicial(DATA_INICIAL)
            .get(CAMPO_RESULTADO).asText());
        assertEquals(QUERY_NACIONAL_DATA_INICIAL, requisicaoQuery.get());

        assertEquals("ok", tools.consultaFeriadosEstaduaisPorDataInicial("SP", DATA_INICIAL)
            .get(CAMPO_RESULTADO).asText());
        assertEquals("abrangencia=E&sigla-uf=SP&data-inicial=2026-09-28", requisicaoQuery.get());

        assertEquals("ok", tools.consultaFeriadosMunicipaisPorDataInicial("RJ", "3304557", DATA_INICIAL)
            .get(CAMPO_RESULTADO).asText());
        assertEquals("abrangencia=M&sigla-uf=RJ&codigo-localidade=3304557&data-inicial=2026-09-28",
            requisicaoQuery.get());
        }

    @Test
    void deveRejeitarDataForaDoFormatoOuInvalida() {
        assertThrows(DateTimeParseException.class,
                () -> McpIcoFeriadosTools.formatarDataParaApi(DATA_INICIAL_API));
        assertThrows(DateTimeParseException.class,
                () -> McpIcoFeriadosTools.formatarDataParaApi("31/02/2026"));
        assertThrows(IllegalArgumentException.class,
                () -> McpIcoFeriadosTools.formatarDataParaApi(" "));
        assertThrows(IllegalArgumentException.class,
            () -> McpIcoFeriadosTools.formatarDataParaApi(null));
        }

        @Test
        void deveConsultarFeriadosNacionaisComPeriodoEConverterDatas() throws Exception {
        JsonNode resposta = tools.consultaFeriadosNacionais(DATA_INICIAL, "01/10/2026");

        assertEquals("ok", resposta.get(CAMPO_RESULTADO).asText());
        assertEquals(McpIcoFeriadosTools.ENDPOINT_FERIADOS_V1, requisicaoPath.get());
        assertEquals("abrangencia=N&data-inicial=2026-09-28&data-final=2026-10-01",
            requisicaoQuery.get());
        }

        @Test
        void deveConsultarFeriadosNacionaisSemDataFinalNulaOuEmBranco() {
        assertEquals("ok", tools.consultaFeriadosNacionais(DATA_INICIAL, null)
            .get(CAMPO_RESULTADO).asText());
        assertEquals(QUERY_NACIONAL_DATA_INICIAL, requisicaoQuery.get());

        assertEquals("ok", tools.consultaFeriadosNacionais(DATA_INICIAL, " ")
            .get(CAMPO_RESULTADO).asText());
        assertEquals(QUERY_NACIONAL_DATA_INICIAL, requisicaoQuery.get());
        }

        @Test
        void deveRetornarRespostaComNoProcuradorPreenchidoOuNulo() {
        corpoResposta = "{\"NO_PROCURADOR\":\"Fulano\"}";
        assertEquals("Fulano", tools.consultaFeriadosNacionais(DATA_INICIAL, null)
            .get("NO_PROCURADOR").asText());

        corpoResposta = "{\"NO_PROCURADOR\":null}";
        assertTrue(tools.consultaFeriadosNacionais(DATA_INICIAL, null)
            .get("NO_PROCURADOR").isNull());
        }

        @Test
        void deveConsultarFeriadosEstaduaisRemovendoEspacos() {
        JsonNode resposta = tools.consultaFeriadosEstaduais(" SP ", DATA_INICIAL, null);

        assertEquals("ok", resposta.get(CAMPO_RESULTADO).asText());
        assertEquals("abrangencia=E&sigla-uf=SP&data-inicial=2026-09-28",
            requisicaoQuery.get());
        }

        @Test
        void deveConsultarFeriadosMunicipaisComPeriodo() {
        JsonNode resposta = tools.consultaFeriadosMunicipais(
            "RJ", "3304557", DATA_INICIAL, "30/09/2026");

        assertEquals("ok", resposta.get(CAMPO_RESULTADO).asText());
        assertEquals("abrangencia=M&sigla-uf=RJ&codigo-localidade=3304557"
                + "&data-inicial=2026-09-28&data-final=2026-09-30",
            requisicaoQuery.get());
        }

        @Test
        void deveRetornarErroParaParametrosObrigatoriosEmBranco() {
        assertTrue(tools.consultaFeriadosEstaduais(" ", DATA_INICIAL, null)
            .has(Constantes.ERRO));
        assertTrue(tools.consultaFeriadosMunicipais("RJ", " ", DATA_INICIAL, null)
            .has(Constantes.ERRO));
        assertTrue(tools.consultaFeriadosNacionais(" ", null)
            .has(Constantes.ERRO));
        assertTrue(tools.consultaFeriadosNacionais(DATA_INICIAL, "31/02/2026")
            .has(Constantes.ERRO));
        assertNull(requisicaoPath.get());
        }

        @Test
        void deveRetornarErroQuandoApiResponderStatusNaoSucesso() {
        statusResposta = 503;

        JsonNode resposta = tools.consultaFeriadosNacionais(DATA_INICIAL, null);

        assertTrue(resposta.get(Constantes.ERRO).asText().contains("HTTP 503"));
        assertNotNull(requisicaoPath.get());
        }

        @Test
        void deveRetornarErroQuandoApiResponderJsonInvalido() {
        corpoResposta = "{";

        JsonNode resposta = tools.consultaFeriadosNacionais(DATA_INICIAL, null);

        assertTrue(resposta.has(Constantes.ERRO));
        assertNotNull(resposta.get(Constantes.ERRO).asText());
        }

        @Test
        void deveRestaurarInterrupcaoQuandoRequisicaoForInterrompida() {
        Thread.currentThread().interrupt();

        JsonNode resposta = tools.consultaFeriadosNacionais(DATA_INICIAL, null);

        assertTrue(resposta.has(Constantes.ERRO));
        assertTrue(Thread.currentThread().isInterrupted());
        }

        @Test
        void deveUsarMensagemPadraoQuandoErroNaoPossuiMensagem() {
        JsonNode resposta = McpIcoFeriadosTools.erro(objectMapper, null);

        assertEquals(Constantes.ERRO_MENSAGEM_SUCESSO,
            resposta.get(Constantes.ERRO).asText());
    }
}
