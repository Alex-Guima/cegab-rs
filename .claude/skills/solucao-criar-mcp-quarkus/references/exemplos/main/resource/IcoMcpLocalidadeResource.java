package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoLocalidadeTools;
import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

@ApplicationScoped
@Path("/api/localidade")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class IcoMcpLocalidadeResource {

    private static final Logger logger =
            LoggerFactory.getLogger(IcoMcpLocalidadeResource.class);

    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    private final McpIcoLocalidadeTools unidadesTools;

    public IcoMcpLocalidadeResource(McpIcoLocalidadeTools unidadesTools) {
        this.unidadesTools = unidadesTools;
    }

    @GET
    @Path("/v1/localidades/bairros")
    public Response consultaBairrosPorLocalidade(
            @QueryParam("codigo-localidade") String codigoLocalidade) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado = unidadesTools.consultaBairrosPorLocalidade(codigoLocalidade);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v1/localidades/bairros/{codigo-bairro}")
    public Response consultaBairroPorCodigo(
            @PathParam("codigo-bairro") String codigoBairro) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado = unidadesTools.consultaBairroPorCodigo(codigoBairro);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v1/localidades/ceps/{cep}")
    public Response consultaCep(@PathParam("cep") String cep) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado = unidadesTools.consultaCep(cep);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v1/localidades/logradouros")
    public Response consultaLogradourosBairro(
            @QueryParam("codigo-bairro") String codigoBairro,
            @QueryParam("tipo") String tipo) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado = unidadesTools.consultaLogradourosBairro(codigoBairro, tipo);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v1/localidades/municipios")
        public Response consultaMunicipioUf(
            @QueryParam("sigla-uf") String siglaUf,
                        @QueryParam("municipio") String municipio) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

                JsonNode resultado = unidadesTools.consultaMunicipioUf(siglaUf, municipio);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v1/localidades/municipios/{codigo}")
    public Response consultaMunicipioPorCodigo(
            @PathParam("codigo") String codigo) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado = unidadesTools.consultaMunicipioPorCodigo(codigo);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v1/localidades/pais")
    public Response consultaPais(
            @QueryParam("codigo-pais") String codigoPais,
            @QueryParam("nome") String nome,
            @QueryParam("codigo-instituicao") String codigoInstituicao,
            @QueryParam("codigo-pais-externo") String codigoPaisExterno) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put("codigo-pais", codigoPais);
        filtros.put("nome", nome);
        filtros.put("codigo-instituicao", codigoInstituicao);
        filtros.put("codigo-pais-externo", codigoPaisExterno);

        JsonNode resultado = unidadesTools.consultaPais(filtros);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v1/localidades/ufs")
    public Response consultaUfPorSigla(@QueryParam("sigla-uf") String siglaUf) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado = siglaUf == null || siglaUf.isBlank()
                ? unidadesTools.consultaUfs()
                : unidadesTools.consultaUfPorSigla(siglaUf);
        return Response.ok(resultado).build();
    }

    @GET
    @Path("/v2/localidades/municipios")
    public Response consultaMunicipiosV2PorCodigoIbge(
            @QueryParam("codigo-ibge") String codigoIbge) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado = unidadesTools.consultaMunicipiosV2PorCodigoIbge(codigoIbge);
        return Response.ok(resultado).build();
    }
}
