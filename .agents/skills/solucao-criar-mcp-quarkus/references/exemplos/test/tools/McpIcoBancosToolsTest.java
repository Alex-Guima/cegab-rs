package br.gov.caixa.siico.mcp.tools;

import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.ws.rs.core.HttpHeaders;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpIcoBancosToolsTest {

    private static final String ESQUEMA_HTTP = "http";
    private static final String HOST = "127.0.0.1";
    private static final String CAMPO_RESULTADO = "resultado";
    private static final String VALOR_SUCESSO = "sucesso";
    private static final String CODIGO = "104";

    private final AtomicReference<String> requisicaoPath = new AtomicReference<>();
    private final AtomicReference<String> requisicaoQuery = new AtomicReference<>();
    private final AtomicReference<String> apiKeyRecebida = new AtomicReference<>();
    private HttpServer server;
    private McpIcoBancosTools tools;
    private String corpoResposta;

    @BeforeEach
    void configurarServidorHttp() throws IOException, URISyntaxException {
        corpoResposta = new ObjectMapper().createObjectNode().put(CAMPO_RESULTADO, VALOR_SUCESSO).toString();
        server = HttpServer.create(new InetSocketAddress(HOST, 0), 0);
        server.createContext("/", exchange -> {
            requisicaoPath.set(exchange.getRequestURI().getRawPath());
            requisicaoQuery.set(exchange.getRequestURI().getRawQuery());
            apiKeyRecebida.set(exchange.getRequestHeaders().getFirst(Constantes.INFO_APIKEY));
            byte[] corpo = corpoResposta.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, corpo.length);
            try (var output = exchange.getResponseBody()) {
                output.write(corpo);
            }
        });
        server.start();

        tools = new McpIcoBancosTools();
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

    private static HttpHeaders headersComAutorizacao(String autorizacao) {
        return (HttpHeaders) Proxy.newProxyInstance(
                HttpHeaders.class.getClassLoader(),
                new Class<?>[]{HttpHeaders.class},
                (proxy, metodo, argumentos) -> "getHeaderString".equals(metodo.getName()) ? autorizacao : null);
    }

    @Test
    void deveConsultarNomeBanco() {
        assertSucesso(tools.consultaNomeBanco("Caixa Econômica"));
        assertEquals(McpIcoBancosTools.ENDPOINTBANCO, requisicaoPath.get());
        assertEquals("nome-banco=Caixa+Econ%C3%B4mica", requisicaoQuery.get());
        assertEquals("chave-de-teste", apiKeyRecebida.get());
    }

    @Test
    void deveConsultarCodigoBanco() {
        assertSucesso(tools.consultaCodigoBanco(CODIGO));
        assertEquals(McpIcoBancosTools.ENDPOINTBANCO + "/" + CODIGO, requisicaoPath.get());
    }

    @Test
    void deveConsultarCodigoIspbBanco() {
        assertSucesso(tools.consultaCodigoIspbBanco("00360305"));
        assertEquals("ispb=00360305", requisicaoQuery.get());
    }

    @Test
    void deveConsultarSituacaoBanco() {
        assertSucesso(tools.consultaSituacaoBanco("Ativo"));
        assertEquals("situacao=Ativo", requisicaoQuery.get());
    }

    @Test
    void deveConsultarTodosBancosComESemToken() {
        assertSucesso(tools.consultaTodosBancos(headersComAutorizacao("Bearer token")));
        assertSucesso(tools.consultaTodosBancos(null));
        assertEquals(McpIcoBancosTools.ENDPOINTBANCO, requisicaoPath.get());
    }

    @Test
    void deveRetornarErroPadraoQuandoApiRetornaErro() {
        corpoResposta = new ObjectMapper().createObjectNode().put(Constantes.ERRO, "falha").toString();

        assertErroPadrao(tools.consultaNomeBanco(CODIGO));
        assertErroPadrao(tools.consultaCodigoBanco(CODIGO));
        assertErroPadrao(tools.consultaCodigoIspbBanco(CODIGO));
        assertErroPadrao(tools.consultaSituacaoBanco(CODIGO));
        assertErroPadrao(tools.consultaTodosBancos(null));
    }

    @Test
    void deveRetornarErroQuandoUrlInvalida() {
        tools.urlApim = null;

        assertTrue(tools.consultaNomeBanco(CODIGO).has(Constantes.ERRO));
        assertTrue(tools.consultaCodigoBanco(CODIGO).has(Constantes.ERRO));
        assertTrue(tools.consultaCodigoIspbBanco(CODIGO).has(Constantes.ERRO));
        assertTrue(tools.consultaSituacaoBanco(CODIGO).has(Constantes.ERRO));
        assertTrue(tools.consultaTodosBancos(null).has(Constantes.ERRO));
    }

    @Test
    void deveRetornarErroPadraoQuandoThreadInterrompida() {
        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaNomeBanco(CODIGO));
        assertTrue(Thread.interrupted());

        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaCodigoBanco(CODIGO));
        assertTrue(Thread.interrupted());

        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaCodigoIspbBanco(CODIGO));
        assertTrue(Thread.interrupted());

        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaSituacaoBanco(CODIGO));
        assertTrue(Thread.interrupted());

        Thread.currentThread().interrupt();
        assertErroPadrao(tools.consultaTodosBancos(null));
        assertTrue(Thread.interrupted());
    }
}
