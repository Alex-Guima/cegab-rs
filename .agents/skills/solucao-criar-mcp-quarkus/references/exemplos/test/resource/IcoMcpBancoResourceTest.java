package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoBancosTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class IcoMcpBancoResourceTest {

    private final JsonNode resposta = JsonNodeFactory.instance.objectNode().put("resultado", "ok");
    private final StubBancosTools tools = new StubBancosTools(resposta);
    private final IcoMcpBancoResource resource = new IcoMcpBancoResource(tools);

    private void assertDelegado(Response response, Object... argumentos) {
        try (response) {
            assertEquals(200, response.getStatus());
            assertSame(resposta, response.getEntity());
        }
        assertEquals(Arrays.asList(argumentos), tools.argumentos);
    }

    @Test
    void deveDelegarConsultaNomeBanco() {
        assertDelegado(resource.consultaNomeBanco("CAIXA"), "CAIXA");
    }

    @Test
    void deveDelegarConsultaCodigoBanco() {
        assertDelegado(resource.consultaCodigoBanco("104"), "104");
    }

    @Test
    void deveDelegarConsultaCodigoIspbBanco() {
        assertDelegado(resource.consultaCodigoIspbBanco("00360305"), "00360305");
    }

    @Test
    void deveDelegarConsultaSituacaoBanco() {
        assertDelegado(resource.consultaSituacaoBanco("Ativo"), "Ativo");
    }

    @Test
    void deveDelegarConsultaTodosBancos() {
        try (Response response = resource.consultaTodosBancos(null)) {
            assertSame(resposta, response.getEntity());
        }
        assertNull(tools.argumentos.get(0));
    }

    private static final class StubBancosTools extends McpIcoBancosTools {
        private final JsonNode resposta;
        private List<Object> argumentos;

        private StubBancosTools(JsonNode resposta) {
            this.resposta = resposta;
        }

        private JsonNode registrar(Object... valores) {
            argumentos = Arrays.asList(valores);
            return resposta;
        }

        @Override
        public JsonNode consultaNomeBanco(String banco) {
            return registrar(banco);
        }

        @Override
        public JsonNode consultaCodigoBanco(String codigo) {
            return registrar(codigo);
        }

        @Override
        public JsonNode consultaCodigoIspbBanco(String codigo) {
            return registrar(codigo);
        }

        @Override
        public JsonNode consultaSituacaoBanco(String situacao) {
            return registrar(situacao);
        }

        @Override
        public JsonNode consultaTodosBancos(HttpHeaders headers) {
            return registrar(headers);
        }
    }
}
