package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoCorrespondentesTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class IcoMcpCorrespondeResourceTest {

    private static final String CODIGO = "123";
    private static final String UF = "RJ";
    private static final String LOCALIDADE = "MANGARATIBA";
    private static final String BAIRRO = "CENTRO";
    private static final String LOGRADOURO = "RUA A";
    private static final String NOME_FANTASIA = "LOJA";
    private static final String PAGINA = "2";

    private final JsonNode resposta = JsonNodeFactory.instance.objectNode().put("resultado", "ok");
    private final StubCorrespondentesTools tools = new StubCorrespondentesTools(resposta);
    private final IcoMcpCorrespondeResource resource = new IcoMcpCorrespondeResource(tools);

    private void assertDelegado(Response response, Object... argumentos) {
        try (response) {
            assertEquals(200, response.getStatus());
            assertSame(resposta, response.getEntity());
        }
        assertEquals(Arrays.asList(argumentos), tools.argumentos);
    }

    @Test
    void deveDelegarConsultasPorCodigoRazaoSocialECnpj() {
        assertDelegado(resource.consultaCorrespondentePorCodigo(CODIGO), CODIGO);
        assertDelegado(resource.consultaCorrespondentePorCodigoNoPath(CODIGO), CODIGO);
        assertDelegado(resource.consultaCorrespondentesPorRazaoSocial(NOME_FANTASIA), NOME_FANTASIA);
        assertDelegado(resource.consultaCorrespondentesPorCnpj("00360305000104"), "00360305000104");
    }

    @Test
    void deveDelegarConsultasSimplesPaginadas() {
        assertDelegado(resource.consultaCorrespondentesPorUf(UF, PAGINA), UF, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorLocalidade(LOCALIDADE, PAGINA), LOCALIDADE, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorCep("27273270", PAGINA), "27273270", PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorBairro(BAIRRO, PAGINA), BAIRRO, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorLogradouro(LOGRADOURO, PAGINA), LOGRADOURO, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorNomeFantasia(NOME_FANTASIA, PAGINA), NOME_FANTASIA, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorConvenio(1, PAGINA), 1, PAGINA);
    }

    @Test
    void deveDelegarConsultasCombinadas() {
        assertDelegado(resource.consultaCorrespondentesPorUfLocalidadeNomeFantasia(
                UF, LOCALIDADE, NOME_FANTASIA, PAGINA), UF, LOCALIDADE, NOME_FANTASIA, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorUfLocalidadeLogradouro(
                UF, LOCALIDADE, LOGRADOURO, PAGINA), UF, LOCALIDADE, LOGRADOURO, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia(
                UF, LOCALIDADE, LOGRADOURO, NOME_FANTASIA, PAGINA),
                UF, LOCALIDADE, LOGRADOURO, NOME_FANTASIA, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorUfLocalidade(UF, LOCALIDADE, PAGINA),
                UF, LOCALIDADE, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorUfBairro(UF, BAIRRO, PAGINA), UF, BAIRRO, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorUfLocalidadeBairro(UF, LOCALIDADE, BAIRRO, PAGINA),
                UF, LOCALIDADE, BAIRRO, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorUfLocalidadeBairroLogradouro(
                UF, LOCALIDADE, BAIRRO, LOGRADOURO, PAGINA), UF, LOCALIDADE, BAIRRO, LOGRADOURO, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorBairroLogradouro(BAIRRO, LOGRADOURO, PAGINA),
                BAIRRO, LOGRADOURO, PAGINA);
        assertDelegado(resource.consultaCorrespondentesPorLocalidadeBairroLogradouro(
                LOCALIDADE, BAIRRO, LOGRADOURO, PAGINA), LOCALIDADE, BAIRRO, LOGRADOURO, PAGINA);
    }

    private static final class StubCorrespondentesTools extends McpIcoCorrespondentesTools {
        private final JsonNode resposta;
        private List<Object> argumentos;

        private StubCorrespondentesTools(JsonNode resposta) {
            this.resposta = resposta;
        }

        private JsonNode registrar(Object... valores) {
            argumentos = Arrays.asList(valores);
            return resposta;
        }

        @Override
        public JsonNode consultaCorrespondentePorCodigo(String codigo) {
            return registrar(codigo);
        }

        @Override
        public JsonNode consultaCorrespondentesPorRazaoSocial(String razaoSocial) {
            return registrar(razaoSocial);
        }

        @Override
        public JsonNode consultaCorrespondentesPorCnpj(String cnpj) {
            return registrar(cnpj);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUf(String siglaUf, String pagina) {
            return registrar(siglaUf, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorLocalidade(String localidade, String pagina) {
            return registrar(localidade, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorCep(String cep, String pagina) {
            return registrar(cep, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUfLocalidadeNomeFantasia(
                String siglaUf, String localidade, String nomeFantasia, String pagina) {
            return registrar(siglaUf, localidade, nomeFantasia, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUfLocalidadeLogradouro(
                String siglaUf, String localidade, String logradouro, String pagina) {
            return registrar(siglaUf, localidade, logradouro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia(
                String siglaUf, String localidade, String logradouro, String nomeFantasia, String pagina) {
            return registrar(siglaUf, localidade, logradouro, nomeFantasia, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorBairro(String bairro, String pagina) {
            return registrar(bairro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorLogradouro(String logradouro, String pagina) {
            return registrar(logradouro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUfLocalidade(String siglaUf, String localidade, String pagina) {
            return registrar(siglaUf, localidade, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorNomeFantasia(String nomeFantasia, String pagina) {
            return registrar(nomeFantasia, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUfBairro(String siglaUf, String bairro, String pagina) {
            return registrar(siglaUf, bairro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUfLocalidadeBairro(
                String siglaUf, String localidade, String bairro, String pagina) {
            return registrar(siglaUf, localidade, bairro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorUfLocalidadeBairroLogradouro(
                String siglaUf, String localidade, String bairro, String logradouro, String pagina) {
            return registrar(siglaUf, localidade, bairro, logradouro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorBairroLogradouro(String bairro, String logradouro, String pagina) {
            return registrar(bairro, logradouro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorLocalidadeBairroLogradouro(
                String localidade, String bairro, String logradouro, String pagina) {
            return registrar(localidade, bairro, logradouro, pagina);
        }

        @Override
        public JsonNode consultaCorrespondentesPorConvenio(Integer tipoConvenio, String pagina) {
            return registrar(tipoConvenio, pagina);
        }
    }
}
