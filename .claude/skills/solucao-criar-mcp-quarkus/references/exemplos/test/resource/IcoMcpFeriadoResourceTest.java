package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoFeriadosTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class IcoMcpFeriadoResourceTest {

    private static final String DATA_INICIAL = "28/09/2026";
    private static final String DATA_FINAL = "30/09/2026";
    private static final String CODIGO_MUNICIPIO = "3304557";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void deveDelegarConsultaNacionalSomenteComDataInicial() throws Exception {
        StubFeriadosTools tools = new StubFeriadosTools(objectMapper.readTree("{\"scope\":\"N\"}"));
        IcoMcpFeriadoResource resource = new IcoMcpFeriadoResource(tools);

        try (Response response = resource.consultaFeriadosNacionaisPorDataInicial(DATA_INICIAL)) {
            assertEquals(200, response.getStatus());
            assertSame(tools.resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"nacionais-inicial", DATA_INICIAL}, tools.argumentos);
    }

    @Test
    void deveDelegarConsultaNacionalEDevolverResposta() throws Exception {
        StubFeriadosTools tools = new StubFeriadosTools(objectMapper.readTree("{\"scope\":\"N\"}"));
        IcoMcpFeriadoResource resource = new IcoMcpFeriadoResource(tools);

        try (Response response = resource.consultaFeriadosNacionais(DATA_INICIAL, DATA_FINAL)) {
            assertEquals(200, response.getStatus());
            assertSame(tools.resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"nacionais", DATA_INICIAL, DATA_FINAL}, tools.argumentos);
    }

    @Test
    void deveDelegarConsultaEstadualSomenteComDataInicial() throws Exception {
        StubFeriadosTools tools = new StubFeriadosTools(objectMapper.readTree("{\"scope\":\"E\"}"));
        IcoMcpFeriadoResource resource = new IcoMcpFeriadoResource(tools);

        try (Response response = resource.consultaFeriadosEstaduaisPorDataInicial("SP", DATA_INICIAL)) {
            assertEquals(200, response.getStatus());
            assertSame(tools.resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"estaduais-inicial", "SP", DATA_INICIAL}, tools.argumentos);
    }

    @Test
    void deveDelegarConsultaEstadualEDevolverResposta() throws Exception {
        StubFeriadosTools tools = new StubFeriadosTools(objectMapper.readTree("{\"scope\":\"E\"}"));
        IcoMcpFeriadoResource resource = new IcoMcpFeriadoResource(tools);

        try (Response response = resource.consultaFeriadosEstaduais("SP", DATA_INICIAL, null)) {
            assertEquals(200, response.getStatus());
            assertSame(tools.resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"estaduais", "SP", DATA_INICIAL, null}, tools.argumentos);
    }

    @Test
    void deveDelegarConsultaMunicipalSomenteComDataInicial() throws Exception {
        StubFeriadosTools tools = new StubFeriadosTools(objectMapper.readTree("{\"scope\":\"M\"}"));
        IcoMcpFeriadoResource resource = new IcoMcpFeriadoResource(tools);

        try (Response response = resource.consultaFeriadosMunicipaisPorDataInicial(
                "RJ", CODIGO_MUNICIPIO, DATA_INICIAL)) {
            assertEquals(200, response.getStatus());
            assertSame(tools.resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"municipais-inicial", "RJ", CODIGO_MUNICIPIO, DATA_INICIAL},
                tools.argumentos);
    }

    @Test
    void deveDelegarConsultaMunicipalEDevolverResposta() throws Exception {
        StubFeriadosTools tools = new StubFeriadosTools(objectMapper.readTree("{\"scope\":\"M\"}"));
        IcoMcpFeriadoResource resource = new IcoMcpFeriadoResource(tools);

        try (Response response = resource.consultaFeriadosMunicipais(
                "RJ", CODIGO_MUNICIPIO, DATA_INICIAL, DATA_FINAL)) {
            assertEquals(200, response.getStatus());
            assertSame(tools.resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"municipais", "RJ", CODIGO_MUNICIPIO, DATA_INICIAL, DATA_FINAL},
                tools.argumentos);
    }

    private static final class StubFeriadosTools extends McpIcoFeriadosTools {
        private final JsonNode resposta;
        private String[] argumentos;

        private StubFeriadosTools(JsonNode resposta) {
            this.resposta = resposta;
        }

        @Override
        public JsonNode consultaFeriadosNacionaisPorDataInicial(String dataInicial) {
            argumentos = new String[]{"nacionais-inicial", dataInicial};
            return resposta;
        }

        @Override
        public JsonNode consultaFeriadosNacionais(String dataInicial, String dataFinal) {
            argumentos = new String[]{"nacionais", dataInicial, dataFinal};
            return resposta;
        }

        @Override
        public JsonNode consultaFeriadosEstaduaisPorDataInicial(String siglaUf, String dataInicial) {
            argumentos = new String[]{"estaduais-inicial", siglaUf, dataInicial};
            return resposta;
        }

        @Override
        public JsonNode consultaFeriadosEstaduais(String siglaUf, String dataInicial, String dataFinal) {
            argumentos = new String[]{"estaduais", siglaUf, dataInicial, dataFinal};
            return resposta;
        }

        @Override
        public JsonNode consultaFeriadosMunicipaisPorDataInicial(String siglaUf, String codigoLocalidade,
                                                                 String dataInicial) {
            argumentos = new String[]{"municipais-inicial", siglaUf, codigoLocalidade, dataInicial};
            return resposta;
        }

        @Override
        public JsonNode consultaFeriadosMunicipais(String siglaUf, String codigoLocalidade,
                                                   String dataInicial, String dataFinal) {
            argumentos = new String[]{"municipais", siglaUf, codigoLocalidade, dataInicial, dataFinal};
            return resposta;
        }
    }
}
