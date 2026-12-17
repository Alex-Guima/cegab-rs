package @@BASE_PACKAGE@@.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilToolsTest {

    private static final String API_KEY = "chave-teste";
    private static final String CAMPO_STATUS_HTTP = "statusHttp";
    private static final String CAMPO_SUCESSO = "sucesso";
    private static final String CAMPO_DETALHES = "detalhes";
    private static final String CAMPO_BAIRRO = "bairro";
    private static final String CEP_TESTE = "70040902";

    private static final AtomicReference<String> ULTIMA_QUERY =
            new AtomicReference<>();

    private static final AtomicReference<String> ULTIMA_API_KEY =
            new AtomicReference<>();

    private static HttpServer servidor;
    private static String urlBase;

    @BeforeAll
    static void iniciarServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);

        servidor.createContext("/ok", exchange -> {
            ULTIMA_QUERY.set(exchange.getRequestURI().getRawQuery());
            ULTIMA_API_KEY.set(exchange.getRequestHeaders().getFirst(Constantes.INFO_APIKEY));
            responder(exchange, 200, "{\"resultado\":\"ok\"}");
        });
        servidor.createContext("/vazio", exchange -> responder(exchange, 200, ""));
        servidor.createContext("/nao-json", exchange -> responder(exchange, 200, "texto puro"));
        servidor.createContext("/erro-json", exchange -> responder(exchange, 500, "{\"mensagem\":\"falha\"}"));
        servidor.createContext("/erro-texto", exchange -> responder(exchange, 404, "x".repeat(1_500)));
        servidor.createContext("/erro-vazio", exchange -> responder(exchange, 503, ""));
        servidor.createContext("/lento", exchange -> {
            try {
                Thread.sleep(2_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            responder(exchange, 200, "{}");
        });

        servidor.start();
        urlBase = "http://127.0.0.1:" + servidor.getAddress().getPort() + "//";
    }

    @AfterAll
    static void pararServidor() {
        servidor.stop(0);
    }

    private static void responder(HttpExchange exchange, int status, String corpo) throws IOException {
        byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
        exchange.close();
    }

    private static JsonNode executar(String endpoint, java.util.function.Consumer<Map<String, String>> montador) {
        return UtilTools.executarTool("Classe", "metodo", urlBase, API_KEY, endpoint, montador);
    }

    // -------------------------------------------------------------------------
    // executarTool
    // -------------------------------------------------------------------------

    @Test
    void deveRetornarJsonDaApiQuandoSucesso() {
        JsonNode resposta = executar("/ok", parametros -> {
            parametros.put("cnpj", "12345678000190");
            parametros.put("nome", "Ana Maria");
            UtilTools.adicionarPagina(parametros, null);
        });

        assertEquals("ok", resposta.get("resultado").asText());
        assertEquals("cnpj=12345678000190&nome=Ana%20Maria&pagina=1", ULTIMA_QUERY.get());
        assertEquals(API_KEY, ULTIMA_API_KEY.get());
    }

    @Test
    void deveConsultarSemParametrosDeQuery() {
        JsonNode resposta = executar("/ok", parametros -> { });

        assertEquals("ok", resposta.get("resultado").asText());
        assertNull(ULTIMA_QUERY.get());
    }

    @Test
    void deveIgnorarEndpointNuloOuVazio() {
        JsonNode respostaNulo = executar(null, parametros -> { });
        JsonNode respostaVazio = executar("  ", parametros -> { });

        assertEquals(404, respostaNulo.get(CAMPO_STATUS_HTTP).asInt());
        assertEquals(404, respostaVazio.get(CAMPO_STATUS_HTTP).asInt());
    }

    @Test
    void deveRetornarErroQuandoRespostaVazia() {
        JsonNode resposta = executar("/vazio", parametros -> { });

        assertErro(resposta, "A API retornou uma resposta vazia.");
    }

    @Test
    void deveRetornarErroQuandoRespostaNaoForJson() {
        JsonNode resposta = executar("/nao-json", parametros -> { });

        assertFalse(resposta.get(CAMPO_SUCESSO).asBoolean());
        assertFalse(resposta.get(Constantes.ERRO).asText().isBlank());
    }

    @Test
    void deveRetornarErroHttpComDetalhesJson() {
        JsonNode resposta = executar("/erro-json", parametros -> { });

        assertErro(resposta, "Falha na consulta à API.");
        assertEquals(500, resposta.get(CAMPO_STATUS_HTTP).asInt());
        assertEquals("falha", resposta.get(CAMPO_DETALHES).get("mensagem").asText());
    }

    @Test
    void deveRetornarErroHttpComDetalhesTextoLimitados() {
        JsonNode resposta = executar("/erro-texto", parametros -> { });

        assertEquals(404, resposta.get(CAMPO_STATUS_HTTP).asInt());
        String detalhes = resposta.get(CAMPO_DETALHES).asText();
        assertEquals(1_003, detalhes.length());
        assertTrue(detalhes.endsWith("..."));
    }

    @Test
    void deveRetornarErroHttpSemDetalhesQuandoCorpoVazio() {
        JsonNode resposta = executar("/erro-vazio", parametros -> { });

        assertEquals(503, resposta.get(CAMPO_STATUS_HTTP).asInt());
        assertNull(resposta.get(CAMPO_DETALHES));
    }

    @Test
    void deveRetornarErroQuandoParametroInvalido() {
        JsonNode resposta = executar("/ok", parametros ->
                UtilTools.adicionarObrigatorio(parametros, "nome", " ", "nome"));

        assertErro(resposta, "O parâmetro 'nome' é obrigatório.");
    }

    @Test
    void deveRetornarErroQuandoConfiguracaoAusente() {
        JsonNode semUrl = UtilTools.executarTool("C", "m", null, API_KEY, "/ok", p -> { });
        JsonNode semChave = UtilTools.executarTool("C", "m", urlBase, " ", "/ok", p -> { });

        assertErro(semUrl, "O parâmetro 'url.apim' é obrigatório.");
        assertErro(semChave, "O parâmetro 'api.key.acx' é obrigatório.");
    }

    @Test
    void deveRetornarMensagemSeguraParaFalhaInesperada() {
        JsonNode comMensagem = executar("/ok", p -> {
            throw new IllegalStateException("falha interna");
        });
        JsonNode semMensagem = executar("/ok", p -> {
            throw new IllegalStateException();
        });
        JsonNode mensagemEmBranco = executar("/ok", p -> {
            throw new IllegalStateException(" ");
        });

        assertErro(comMensagem, "falha interna");
        assertErro(semMensagem, "Ocorreu uma falha inesperada durante a consulta.");
        assertEquals(semMensagem, mensagemEmBranco);
    }

    @Test
    void deveRetornarErroQuandoUrlInvalida() {
        JsonNode resposta = UtilTools.executarTool("C", "m", "url invalida", API_KEY, "/ok", p -> { });

        assertFalse(resposta.get(CAMPO_SUCESSO).asBoolean());
    }

    @Test
    void deveRetornarErroQuandoThreadInterrompida() {
        Thread.currentThread().interrupt();
        try {
            JsonNode resposta = executar("/lento", p -> { });

            assertErro(resposta, "A chamada à API foi interrompida.");
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    // -------------------------------------------------------------------------
    // Paginação
    // -------------------------------------------------------------------------

    @Test
    void deveNormalizarPagina() {
        Map<String, String> parametros = new HashMap<>();

        UtilTools.adicionarPagina(parametros, "  ");
        assertEquals("1", parametros.get(UtilTools.PARAM_PAGINA));

        UtilTools.adicionarPagina(parametros, " 03 ");
        assertEquals("3", parametros.get(UtilTools.PARAM_PAGINA));
    }

    @Test
    void deveRejeitarPaginaInvalida() {
        Map<String, String> parametros = new HashMap<>();

        assertMensagem("A página deve possuir um número inteiro positivo.",
                () -> UtilTools.adicionarPagina(parametros, "-1"));
        assertMensagem("A página deve ser maior ou igual a 1.",
                () -> UtilTools.adicionarPagina(parametros, "0"));
        assertMensagem("O valor informado para a página é inválido.",
                () -> UtilTools.adicionarPagina(parametros, "99999999999999999999"));
    }

    // -------------------------------------------------------------------------
    // Validações e normalizações
    // -------------------------------------------------------------------------

    @Test
    void deveAdicionarObrigatorioNormalizado() {
        Map<String, String> parametros = new LinkedHashMap<>();

        UtilTools.adicionarObrigatorio(parametros, CAMPO_BAIRRO, "  Asa   Sul ", CAMPO_BAIRRO);

        assertEquals("Asa Sul", parametros.get(CAMPO_BAIRRO));
    }

    @Test
    void deveValidarObrigatorio() {
        assertMensagem("O parâmetro 'x' é obrigatório.", () -> UtilTools.validarObrigatorio(null, "x"));
        assertMensagem("O parâmetro 'x' é obrigatório.", () -> UtilTools.validarObrigatorio("", "x"));
        UtilTools.validarObrigatorio(10, "x");
    }

    @Test
    void deveValidarPadrao() {
        Pattern padrao = Pattern.compile("\\d+");

        UtilTools.validarPadrao("123", padrao, "erro");
        assertMensagem("erro", () -> UtilTools.validarPadrao(null, padrao, "erro"));
        assertMensagem("erro", () -> UtilTools.validarPadrao("12a", padrao, "erro"));
    }

    @Test
    void deveNormalizarUf() {
        assertEquals("DF", UtilTools.normalizarUf(" df "));
        assertMensagem("O parâmetro 'siglaUf' é obrigatório.", () -> UtilTools.normalizarUf(null));
        assertMensagem("A sigla da UF deve possuir exatamente dois caracteres.",
                () -> UtilTools.normalizarUf("DFX"));
    }

    @Test
    void deveManterSomenteNumeros() {
        assertEquals(CEP_TESTE, UtilTools.somenteNumeros("70.040-902", "cep"));
        assertMensagem("O parâmetro 'cep' é obrigatório.", () -> UtilTools.somenteNumeros(" ", "cep"));
    }

    @Test
    void deveNormalizarValor() {
        assertEquals("a b c", UtilTools.valorNormalizado("  a   b\tc "));
        assertEquals("15", UtilTools.valorNormalizado(15));
        assertMensagem("O parâmetro 'valor' é obrigatório.", () -> UtilTools.valorNormalizado(null));
    }

    @Test
    void deveCodificarValor() {
        assertEquals("S%C3%A3o%20Paulo%2FSP", UtilTools.encode("São Paulo/SP"));
    }

    // -------------------------------------------------------------------------
    // Normalizações auxiliares
    // -------------------------------------------------------------------------

    @Test
    void deveObterPaginaOuPadrao() {
        Map<String, Object> semPagina = new HashMap<>();
        semPagina.put(UtilTools.PARAM_PAGINA, null);

        assertEquals("1", UtilTools.obterPaginaOuPadrao(null));
        assertEquals("1", UtilTools.obterPaginaOuPadrao(semPagina));
        assertEquals("1", UtilTools.obterPaginaOuPadrao(Map.of(UtilTools.PARAM_PAGINA, "  ")));
        assertEquals("2", UtilTools.obterPaginaOuPadrao(Map.of(UtilTools.PARAM_PAGINA, 2)));
    }

    @Test
    void deveNormalizarLocalidadeParaConsulta() {
        assertNull(UtilTools.normalizarLocalidadeParaConsulta(null));
        assertNull(UtilTools.normalizarLocalidadeParaConsulta("  "));
        assertEquals("Brasília", UtilTools.normalizarLocalidadeParaConsulta("na LOCALIDADE   Brasília"));
        assertEquals("localidade", UtilTools.normalizarLocalidadeParaConsulta(" localidade "));
        assertEquals("Goiânia", UtilTools.normalizarLocalidadeParaConsulta("Goiânia"));
    }

    @Test
    void deveNormalizarCepParaConsulta() {
        assertNull(UtilTools.normalizarCepParaConsulta(null));
        assertNull(UtilTools.normalizarCepParaConsulta(" "));
        assertNull(UtilTools.normalizarCepParaConsulta("CEP"));
        assertEquals(CEP_TESTE, UtilTools.normalizarCepParaConsulta("CEP 70040902"));
        assertEquals(CEP_TESTE, UtilTools.normalizarCepParaConsulta(70040902));
    }

    // -------------------------------------------------------------------------
    // Auxiliares de teste
    // -------------------------------------------------------------------------

    private static void assertErro(JsonNode resposta, String mensagemEsperada) {
        assertFalse(resposta.get(CAMPO_SUCESSO).asBoolean());
        assertEquals(mensagemEsperada, resposta.get(Constantes.ERRO).asText());
    }

    private static void assertMensagem(String mensagemEsperada, Runnable acao) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, acao::run);
        assertEquals(mensagemEsperada, e.getMessage());
    }
}
