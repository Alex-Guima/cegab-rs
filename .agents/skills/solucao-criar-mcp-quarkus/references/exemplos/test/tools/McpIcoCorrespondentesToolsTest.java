package br.gov.caixa.siico.mcp.tools;

import br.gov.caixa.siico.mcp.utils.Constantes;
import br.gov.caixa.siico.mcp.utils.UtilTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class McpIcoCorrespondentesToolsTest {

    private static final String CEP_VALIDO = "27273270";
    private static final String CAMPO_PAGINA = "pagina";
    private static final String HOST = "127.0.0.1";
    private static final String CAMPO_RESULTADO = "resultado";
    private static final String VALOR_SUCESSO = "sucesso";
    private static final String CAMPO_SUCESSO = VALOR_SUCESSO;
    private static final String UF = "RJ";
    private static final String LOCALIDADE = "MANGARATIBA";
    private static final String BAIRRO = "CENTRO";
    private static final String LOGRADOURO = "RUA A";
    private static final String NOME_FANTASIA = "LOJA";
    private static final String PAGINA = "2";

    private HttpServer server;
    private McpIcoCorrespondentesTools toolsHttp;

    @BeforeEach
    void configurarServidorHttp() throws IOException, URISyntaxException {
        server = HttpServer.create(new InetSocketAddress(HOST, 0), 0);
        server.createContext("/", exchange -> {
            byte[] corpo = ("{\"" + CAMPO_RESULTADO + "\":\"" + VALOR_SUCESSO + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, corpo.length);
            try (var output = exchange.getResponseBody()) {
                output.write(corpo);
            }
        });
        server.start();
        toolsHttp = new McpIcoCorrespondentesTools();
        toolsHttp.urlApim = new URI("http", null, HOST, server.getAddress().getPort(), null, null, null).toString();
        toolsHttp.apiKeyAcx = "chave";
    }

    @AfterEach
    void encerrarServidorHttp() {
        server.stop(0);
    }

    private static void assertSucesso(JsonNode resposta) {
        assertEquals(VALOR_SUCESSO, resposta.path(CAMPO_RESULTADO).asText(), resposta::toString);
    }

    @Test
    void deveConsultarCorrespondentesComFiltrosSimples() {
        assertSucesso(toolsHttp.consultaCorrespondentePorCodigo("123"));
        assertSucesso(toolsHttp.consultaCorrespondentesPorRazaoSocial(NOME_FANTASIA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorCnpj("00.360.305/0001-04"));
        assertSucesso(toolsHttp.consultaCorrespondentesPorUf(UF, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorLocalidade(LOCALIDADE, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorCep(CEP_VALIDO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorBairro(BAIRRO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorLogradouro(LOGRADOURO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorNomeFantasia(NOME_FANTASIA, null));
        assertSucesso(toolsHttp.consultaCorrespondentesPorConvenio(1, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorConvenio(2, PAGINA));
    }

    @Test
    void deveConsultarCorrespondentesComFiltrosCombinados() {
        assertSucesso(toolsHttp.consultaCorrespondentesPorUfLocalidadeNomeFantasia(
                UF, LOCALIDADE, NOME_FANTASIA, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorUfLocalidadeLogradouro(
                UF, LOCALIDADE, LOGRADOURO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia(
                UF, LOCALIDADE, LOGRADOURO, NOME_FANTASIA, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorUfLocalidade(UF, LOCALIDADE, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorUfBairro(UF, BAIRRO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorUfLocalidadeBairro(UF, LOCALIDADE, BAIRRO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorUfLocalidadeBairroLogradouro(
                UF, LOCALIDADE, BAIRRO, LOGRADOURO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorBairroLogradouro(BAIRRO, LOGRADOURO, PAGINA));
        assertSucesso(toolsHttp.consultaCorrespondentesPorLocalidadeBairroLogradouro(
                LOCALIDADE, BAIRRO, LOGRADOURO, PAGINA));
    }

    @Test
    void deveRetornarErroQuandoParametrosCorrespondenteInvalidos() {
        assertFalse(toolsHttp.consultaCorrespondentesPorCnpj("123").path(CAMPO_SUCESSO).asBoolean(true));
        assertFalse(toolsHttp.consultaCorrespondentesPorCep("abc", PAGINA).path(CAMPO_SUCESSO).asBoolean(true));
        assertFalse(toolsHttp.consultaCorrespondentesPorUf(UF, "0").path(CAMPO_SUCESSO).asBoolean(true));
        assertFalse(toolsHttp.consultaCorrespondentesPorConvenio(null, PAGINA).path(CAMPO_SUCESSO).asBoolean(true));
        assertFalse(toolsHttp.consultaCorrespondentesPorConvenio(3, PAGINA).path(CAMPO_SUCESSO).asBoolean(true));
    }

    @Test
    void deveRetornarErroQuandoCodigoNuloVazioOuInvalido() {
        McpIcoCorrespondentesTools tools = new McpIcoCorrespondentesTools();
        tools.urlApim = "http://localhost";
        tools.apiKeyAcx = "chave";

        assertErro(tools.consultaCorrespondentePorCodigo(null), "O parâmetro 'codigo' é obrigatório.");
        assertErro(tools.consultaCorrespondentePorCodigo("   "), "O parâmetro 'codigo' é obrigatório.");
        assertErro(tools.consultaCorrespondentePorCodigo("12 34"), "O código contém caracteres inválidos.");
    }

    private static void assertErro(JsonNode resposta, String mensagemEsperada) {
        assertFalse(resposta.get(CAMPO_SUCESSO).asBoolean());
        assertEquals(mensagemEsperada, resposta.get(Constantes.ERRO).asText());
    }

    @Test
    void deveUsarPagina1QuandoNaoInformada() {
        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put("sigla-uf", "SP");

        assertEquals("1", UtilTools.obterPaginaOuPadrao(filtros));
        assertEquals("1", UtilTools.obterPaginaOuPadrao(Map.of(CAMPO_PAGINA, "")));
        assertEquals("3", UtilTools.obterPaginaOuPadrao(Map.of(CAMPO_PAGINA, "3")));
        assertEquals("1", McpIcoLocalidadeTools.obterPaginaOuPadrao(Map.of("sigla-uf", "SP")));
        assertEquals("5", McpIcoLocalidadeTools.obterPaginaOuPadrao(Map.of(CAMPO_PAGINA, "5")));
    }

        @Test
        void deveNormalizarLocalidadeParaConsulta() {
        assertEquals("VARRE-SAI",
            UtilTools.normalizarLocalidadeParaConsulta("correspondente com a  localidade VARRE-SAI"));
            assertEquals(LOCALIDADE,
                UtilTools.normalizarLocalidadeParaConsulta("correspondente com a localidade MANGARATIBA"));
        assertEquals("VARRE-SAI",
            UtilTools.normalizarLocalidadeParaConsulta("  VARRE-SAI  "));
        assertEquals("Varre Sai",
            UtilTools.normalizarLocalidadeParaConsulta("localidade   Varre   Sai"));
        assertNull(UtilTools.normalizarLocalidadeParaConsulta("   "));
        }

        @Test
        void deveNormalizarCepParaConsulta() {
                assertEquals(CEP_VALIDO,
                        UtilTools.normalizarCepParaConsulta("correspondente com a CEP 27273270"));
                assertEquals(CEP_VALIDO,
                        UtilTools.normalizarCepParaConsulta(CEP_VALIDO));
                assertNull(UtilTools.normalizarCepParaConsulta(LOCALIDADE));
                assertNull(UtilTools.normalizarCepParaConsulta("   "));
        }
}
