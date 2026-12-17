package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoLocalidadeTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class IcoMcpLocalidadeResourceTest {

    private static final String UF = "SP";
    private static final String CODIGO = "3803";
    private static final String METODO_UFS = "ufs";

    private final JsonNode resposta = JsonNodeFactory.instance.objectNode().put("resultado", "ok");
    private final StubLocalidadeTools tools = new StubLocalidadeTools(resposta);
    private final IcoMcpLocalidadeResource resource = new IcoMcpLocalidadeResource(tools);

    private void assertDelegado(Response response, String metodo, Object... argumentos) {
        try (response) {
            assertEquals(200, response.getStatus());
            assertSame(resposta, response.getEntity());
        }
        List<Object> esperado = new ArrayList<>();
        esperado.add(metodo);
        esperado.addAll(Arrays.asList(argumentos));
        assertEquals(esperado, tools.chamada);
    }

    @Test
    void deveDelegarConsultasDeBairroCepEMunicipio() {
        assertDelegado(resource.consultaBairrosPorLocalidade(CODIGO), "bairros", CODIGO);
        assertDelegado(resource.consultaBairroPorCodigo(CODIGO), "bairro", CODIGO);
        assertDelegado(resource.consultaCep("01001-000"), "cep", "01001-000");
        assertDelegado(resource.consultaMunicipioPorCodigo(CODIGO), "municipio", CODIGO);
        assertDelegado(resource.consultaMunicipiosV2PorCodigoIbge(CODIGO), "ibge", CODIGO);
    }

    @Test
    void deveDelegarConsultaPaisComFiltros() {
        try (Response response = resource.consultaPais("1", "Brasil", "2", "3")) {
            assertSame(resposta, response.getEntity());
        }
        assertEquals(List.of("pais", Map.of("codigo-pais", "1", "nome", "Brasil",
                "codigo-instituicao", "2", "codigo-pais-externo", "3")), tools.chamada);
    }

    @Test
    void deveConsultarTodasUfsQuandoSiglaNulaOuVazia() {
        assertDelegado(resource.consultaUfPorSigla(null), METODO_UFS);
        assertDelegado(resource.consultaUfPorSigla("  "), METODO_UFS);
    }

    @Test
    void deveConsultarUfPorSiglaQuandoInformada() {
        assertDelegado(resource.consultaUfPorSigla(UF), "uf", UF);
    }

    private static final class StubLocalidadeTools extends McpIcoLocalidadeTools {
        private final JsonNode resposta;
        private List<Object> chamada;

        private StubLocalidadeTools(JsonNode resposta) {
            this.resposta = resposta;
        }

        private JsonNode registrar(Object... valores) {
            chamada = Arrays.asList(valores);
            return resposta;
        }

        @Override
        public JsonNode consultaBairrosPorLocalidade(String codigoMunicipio) {
            return registrar("bairros", codigoMunicipio);
        }

        @Override
        public JsonNode consultaBairroPorCodigo(String codigoBairro) {
            return registrar("bairro", codigoBairro);
        }

        @Override
        public JsonNode consultaCep(String cep) {
            return registrar("cep", cep);
        }

        @Override
        public JsonNode consultaMunicipioPorCodigo(String codigoMunicipio) {
            return registrar("municipio", codigoMunicipio);
        }

        @Override
        public JsonNode consultaPais(Map<String, ?> filtros) {
            return registrar("pais", filtros);
        }

        @Override
        public JsonNode consultaUfPorSigla(String siglaUf) {
            return registrar("uf", siglaUf);
        }

        @Override
        public JsonNode consultaUfs() {
            return registrar(METODO_UFS);
        }

        @Override
        public JsonNode consultaMunicipiosV2PorCodigoIbge(String codigoIbge) {
            return registrar("ibge", codigoIbge);
        }
    }
}
