package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoBancosTools;
import br.gov.caixa.siico.mcp.utils.Constantes;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
@Path("/api/banco")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class IcoMcpBancoResource {

    private static final Logger logger =
            LoggerFactory.getLogger(IcoMcpBancoResource.class);

    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    private final McpIcoBancosTools bancosTools;

    public IcoMcpBancoResource(McpIcoBancosTools bancosTools) {
        this.bancosTools = bancosTools;
    }

    @GET
    @Path("/v1/banco/nome")
    public Response consultaNomeBanco(@QueryParam("nome") String nome) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        JsonNode resultado = bancosTools.consultaNomeBanco(nome);

        return Response.ok(resultado)
                .build();
    }

    @GET
    @Path("/v1/banco/codigo")
    public Response consultaCodigoBanco(@QueryParam("codigo") String codigo) {

    String nomeMetodo = Thread.currentThread()
            .getStackTrace()[1]
            .getMethodName();
    logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

    JsonNode resultado =
            bancosTools.consultaCodigoBanco(codigo);

    return Response.ok(resultado)
            .build();
}

    @GET
    @Path("/v1/banco/ispb")
    public Response consultaCodigoIspbBanco(@QueryParam("ispb") String ispb) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        JsonNode resultado = bancosTools.consultaCodigoIspbBanco(ispb);

        return Response.ok(resultado)
                .build();
    }

    @GET
    @Path("/v1/banco/situacao")
    public Response consultaSituacaoBanco(@QueryParam("situacao") String situacao) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        JsonNode resultado = bancosTools.consultaSituacaoBanco(situacao);

        return Response.ok(resultado)
                .build();
    }

    @GET
    @Path("/v1/bancos")
    public Response consultaTodosBancos(@Context HttpHeaders headers) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);


        JsonNode resultado =
                bancosTools.consultaTodosBancos(headers);

        return Response.ok(resultado)
                .build();
    }
}