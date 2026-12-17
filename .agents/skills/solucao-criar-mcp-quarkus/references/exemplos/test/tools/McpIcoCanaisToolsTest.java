package br.gov.caixa.siico.mcp.tools;

import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpIcoCanaisToolsTest {

    private static final String ESQUEMA_HTTP = "http";
    private static final String HOST = "127.0.0.1";
    private static final String CAMPO_RESULTADO = "resultado";
    private static final String VALOR_SUCESSO = "sucesso";
    private static final String CODIGO = "1";

    private final AtomicReference<String> requisicaoPath = new AtomicReference<>();
    private final AtomicReference<String> requisicaoQuery = new AtomicReference<>();
    private HttpServer server;
    private McpIcoCanaisTools tools;
    private String corpoResposta;

    @BeforeEach
    void configurarServidorHttp() throws IOException, URISyntaxException {
        corpoResposta = new ObjectMapper().createObjectNode().put(CAMPO_RESULTADO, VALOR_SUCESSO).toString();
        server = HttpServer.create(new InetSocketAddress(HOST, 0), 0);
        server.createContext("/", exchange -> {
            requisicaoPath.set(exchange.getRequestURI().getRawPath());
            requisicaoQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] corpo = corpoResposta.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, corpo.length);
            try (var output = exchange.getResponseBody()) {
                output.write(corpo);
            }
        });
        server.start();

        tools = new McpIcoCanaisTools();
        tools.urlApim = new URI(ESQUEMA_HTTP, null, HOST, server.getAddress().getPort(), null, null, null).toString();
        tools.apiKeyAcx = "chave-de-teste";
    }

    @AfterEach
    void encerrarServidorHttp() {
        server.stop(0);
        Thread.interrupted();
    }

    private static void assertSucesso(JsonNode resposta) {
        assertEquals(VALOR_SUCESSO, resposta.get(CAMPO_RESULTADO).asText());
    }

    private static void assertErroPadrao(JsonNode resposta) {
        assertEquals(Constantes.ERRO_MENSAGEM_SUCESSO, resposta.get(Constantes.ERRO).asText());
    }

    @Test
    void deveConsultarCodigoCanal() {
        assertSucesso(tools.consultaCodigoCanal(CODIGO));
        assertEquals(McpIcoCanaisTools.ENDPOINTBANCO, requisicaoPath.get());
        assertEquals("codigo-canal=1", requisicaoQuery.get());
    }

    @Test
    void deveConsultarDescricaoCanalEmMaiusculas() {
        assertSucesso(tools.consultaDescricaoCanal("agência"));
        assertEquals("descricao-canal=AG%C3%8ANCIA", requisicaoQuery.get());
    }

    @Test
    void deveConsultarTodosCanais() {
        assertSucesso(tools.consultaTodosCanais());
        assertEquals(McpIcoCanaisTools.ENDPOINTBANCO, requisicaoPath.get());
    }

    @Test
    void deveRetornarErroPadraoQuandoApiRetornaErro() {
        corpoResposta = new ObjectMapper().createObjectNode().put(Constantes.ERRO, "falha").toString();

        assertErroPadrao(tools.consultaCodigoCanal(CODIGO));
        assertErroPadrao(tools.consultaDescricaoCanal(CODIGO));
        assertErroPadrao(tools.consultaTodosCanais());
    }

    @Test
    void deveRetornarErroQuandoParametrosOuUrlInvalidos() {
        assertTrue(tools.consultaDescricaoCanal(null).has(Constantes.ERRO));
        tools.urlApim = null;

        assertTrue(tools.consultaCodigoCanal(CODIGO).has(Constantes.ERRO));
        assertTrue(tools.consultaTodosCanais().has(Constantes.ERRO));
    }

    @Test
    void deveRetornarErroPadraoQuandoThreadInterrompida() {
        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaCodigoCanal(CODIGO));
        assertTrue(Thread.interrupted());

        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaDescricaoCanal(CODIGO));
        assertTrue(Thread.interrupted());

        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaTodosCanais());
        assertTrue(Thread.interrupted());
    }
}
