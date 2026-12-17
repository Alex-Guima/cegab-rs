package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoLocalidadeTools;
import br.gov.caixa.siico.mcp.tools.McpIcoUnidadesTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class IcoMcpUnidadeResourceTest {

    private static final String UNIDADE = "4174";
    private static final String CEP = "01001000";
    private static final String SIGLA = "AG";
    private static final String UF = "DF";
    private static final String TIPO = "1";
    private static final String LOCALIDADE = "9701";
    private static final String BAIRRO = "10";
    private static final String PAGINA = "2";

    @Test
    void deveDelegarConsultaLogradourosBairroParaTool() throws Exception {
        JsonNode resposta = new ObjectMapper().readTree("{\"resultado\":\"sucesso\"}");
        StubUnidadesTools tools = new StubUnidadesTools(resposta);
        IcoMcpLocalidadeResource resource = new IcoMcpLocalidadeResource(tools);

        try (Response response = resource.consultaLogradourosBairro("3803", "rua")) {
            assertEquals(200, response.getStatus());
            assertSame(resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"3803", "rua"}, tools.argumentos);
    }

    @Test
    void deveDelegarConsultaMunicipioUfParaTool() throws Exception {
        JsonNode resposta = new ObjectMapper().readTree("{\"resultado\":\"sucesso\"}");
        StubUnidadesTools tools = new StubUnidadesTools(resposta);
        IcoMcpLocalidadeResource resource = new IcoMcpLocalidadeResource(tools);

        try (Response response = resource.consultaMunicipioUf("SP", "São Paulo")) {
            assertEquals(200, response.getStatus());
            assertSame(resposta, response.getEntity());
        }
        assertArrayEquals(new String[]{"SP", "São Paulo"}, tools.argumentos);
    }

    @Test
    void deveDelegarConsultasV1DeUnidadeParaTool() {
        StubUnidadeTools tools = new StubUnidadeTools();
        IcoMcpUnidadeResource resource = new IcoMcpUnidadeResource(tools);

        assertUnidade(resource.consultaCorrespondentesDaUnidade(UNIDADE), tools, UNIDADE);
        assertUnidade(resource.consultaVinculosDaUnidade(UNIDADE), tools, UNIDADE);
        assertUnidade(resource.consultaAgenciasPorCep(CEP), tools, CEP);
        assertUnidade(resource.consultaUnidadePorSigla(SIGLA), tools, SIGLA);
        assertUnidade(resource.consultaUnidadesPorUfENome(UF, SIGLA), tools, UF, SIGLA);
        assertUnidade(resource.consultaUnidadePorNumeroNatural(UNIDADE), tools, UNIDADE);
        assertUnidade(resource.consultaUnidadesPorUfETipo(UF, TIPO), tools, UF, TIPO);
        assertUnidade(resource.consultaUnidadesPorUfELocalidade(UF, LOCALIDADE), tools, UF, LOCALIDADE);
        assertUnidade(resource.consultaUnidadesPorUfLocalidadeEBairro(UF, LOCALIDADE, BAIRRO),
                tools, UF, LOCALIDADE, BAIRRO);
        assertUnidade(resource.consultaUnidadesPorUfLocalidadeETipo(UF, LOCALIDADE, TIPO),
                tools, UF, LOCALIDADE, TIPO);
        assertUnidade(resource.consultaUnidadesPorUfLocalidadeBairroETipo(UF, LOCALIDADE, BAIRRO, TIPO),
                tools, UF, LOCALIDADE, BAIRRO, TIPO);
        assertUnidade(resource.consultaUnidadesComPenhorPorLocalidade(UF, LOCALIDADE, "S"),
                tools, UF, LOCALIDADE, "S");
        assertUnidade(resource.consultaUnidadesPorTelefone("61", "34567890"), tools, "61", "34567890");
    }

    @Test
    void deveDelegarConsultasV2DeUnidadeParaTool() {
        StubUnidadeTools tools = new StubUnidadeTools();
        IcoMcpUnidadeResource resource = new IcoMcpUnidadeResource(tools);

        assertUnidade(resource.consultaUnidadesPorUfETipoV2(UF, TIPO), tools, UF, TIPO);
        assertUnidade(resource.consultaUnidadesPorCodigoTipoPaginado(TIPO, PAGINA), tools, TIPO, PAGINA);
        assertUnidade(resource.consultaUnidadesPorSiglaTipoPaginado(SIGLA, PAGINA), tools, SIGLA, PAGINA);
        assertUnidade(resource.consultaUnidadePorNumeroNaturalV2(UNIDADE), tools, UNIDADE);
    }

    private static void assertUnidade(Response response, StubUnidadeTools tools, String... argumentos) {
        try (response) {
            assertEquals(200, response.getStatus());
            assertSame(tools.resposta, response.getEntity());
        }
        assertArrayEquals(argumentos, tools.argumentos);
    }

    private static final class StubUnidadeTools extends McpIcoUnidadesTools {
        private final JsonNode resposta = JsonNodeFactory.instance.objectNode();
        private String[] argumentos;

        private JsonNode registrar(String... valores) {
            argumentos = valores;
            return resposta;
        }

        @Override
        public JsonNode consultaCorrespondentesDaUnidade(String codigoUnidade) {
            return registrar(codigoUnidade);
        }

        @Override
        public JsonNode consultaVinculosDaUnidade(String codigoUnidade) {
            return registrar(codigoUnidade);
        }

        @Override
        public JsonNode consultaAgenciasPorCep(String cep) {
            return registrar(cep);
        }

        @Override
        public JsonNode consultaUnidadePorSigla(String sigla) {
            return registrar(sigla);
        }

        @Override
        public JsonNode consultaUnidadesPorUfENome(String siglaUf, String nome) {
            return registrar(siglaUf, nome);
        }

        @Override
        public JsonNode consultaUnidadePorNumeroNatural(String numeroNatural) {
            return registrar(numeroNatural);
        }

        @Override
        public JsonNode consultaUnidadesPorUfETipo(String siglaUf, String codigoTipoUnidade) {
            return registrar(siglaUf, codigoTipoUnidade);
        }

        @Override
        public JsonNode consultaUnidadesPorUfELocalidade(String siglaUf, String codigoLocalidade) {
            return registrar(siglaUf, codigoLocalidade);
        }

        @Override
        public JsonNode consultaUnidadesPorUfLocalidadeEBairro(
                String siglaUf, String codigoLocalidade, String codigoBairro) {
            return registrar(siglaUf, codigoLocalidade, codigoBairro);
        }

        @Override
        public JsonNode consultaUnidadesPorUfLocalidadeETipo(
                String siglaUf, String codigoLocalidade, String codigoTipoUnidade) {
            return registrar(siglaUf, codigoLocalidade, codigoTipoUnidade);
        }

        @Override
        public JsonNode consultaUnidadesPorUfLocalidadeBairroETipo(
                String siglaUf, String codigoLocalidade, String codigoBairro, String codigoTipoUnidade) {
            return registrar(siglaUf, codigoLocalidade, codigoBairro, codigoTipoUnidade);
        }

        @Override
        public JsonNode consultaUnidadesComPenhorPorLocalidade(
                String siglaUf, String localidade, String possuiPenhor) {
            return registrar(siglaUf, localidade, possuiPenhor);
        }

        @Override
        public JsonNode consultaUnidadesPorTelefone(String ddd, String numeroTelefone) {
            return registrar(ddd, numeroTelefone);
        }

        @Override
        public JsonNode consultaUnidadesPorUfETipoV2(String siglaUf, String codigoTipoUnidade) {
            return registrar(siglaUf, codigoTipoUnidade);
        }

        @Override
        public JsonNode consultaUnidadesPorCodigoTipoPaginado(String codigoTipoUnidade, String pagina) {
            return registrar(codigoTipoUnidade, pagina);
        }

        @Override
        public JsonNode consultaUnidadesPorSiglaTipoPaginado(String siglaTipoUnidade, String pagina) {
            return registrar(siglaTipoUnidade, pagina);
        }

        @Override
        public JsonNode consultaUnidadePorNumeroNaturalV2(String numeroNatural) {
            return registrar(numeroNatural);
        }
    }

    private static final class StubUnidadesTools extends McpIcoLocalidadeTools {
        private final JsonNode resposta;
        private String[] argumentos;

        private StubUnidadesTools(JsonNode resposta) {
            this.resposta = resposta;
        }

        @Override
        public JsonNode consultaLogradourosBairro(String codigoBairro, String tipo) {
            argumentos = new String[]{codigoBairro, tipo};
            return resposta;
        }

        @Override
        public JsonNode consultaMunicipioUf(String siglaUf, String nome) {
            argumentos = new String[]{siglaUf, nome};
            return resposta;
        }
    }
}