package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoCanaisTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class IcoMcpCanalResourceTest {

    private final JsonNode resposta = JsonNodeFactory.instance.objectNode().put("resultado", "ok");
    private final StubCanaisTools tools = new StubCanaisTools(resposta);
    private final IcoMcpCanalResource resource = new IcoMcpCanalResource(tools);

    private void assertDelegado(Response response, Object... argumentos) {
        try (response) {
            assertEquals(200, response.getStatus());
            assertSame(resposta, response.getEntity());
        }
        assertEquals(Arrays.asList(argumentos), tools.argumentos);
    }

    @Test
    void deveDelegarConsultaDescricaoCanal() {
        assertDelegado(resource.consultaDescricaoCanal("agencia"), "agencia");
    }

    @Test
    void deveDelegarConsultaCodigoCanal() {
        assertDelegado(resource.consultaCodigoCanal("1"), "1");
    }

    @Test
    void deveDelegarConsultaTodosCanais() {
        assertDelegado(resource.consultaTodosCanais());
    }

    private static final class StubCanaisTools extends McpIcoCanaisTools {
        private final JsonNode resposta;
        private List<Object> argumentos;

        private StubCanaisTools(JsonNode resposta) {
            this.resposta = resposta;
        }

        private JsonNode registrar(Object... valores) {
            argumentos = Arrays.asList(valores);
            return resposta;
        }

        @Override
        public JsonNode consultaCodigoCanal(String codigoCanal) {
            return registrar(codigoCanal);
        }

        @Override
        public JsonNode consultaDescricaoCanal(String descricaoCanal) {
            return registrar(descricaoCanal);
        }

        @Override
        public JsonNode consultaTodosCanais() {
            return registrar();
        }
    }
}
