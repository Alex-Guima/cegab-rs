package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoCanaisTools;
import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
@Path("/api/canal")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class IcoMcpCanalResource {

    private static final Logger logger =
            LoggerFactory.getLogger(IcoMcpCanalResource.class);

    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    private final McpIcoCanaisTools canaisTools;

    public IcoMcpCanalResource(McpIcoCanaisTools canaisTools) {

        this.canaisTools = canaisTools;
    }

    @GET
    @Path("/v1/canal/descricao")
    public Response consultaDescricaoCanal(@QueryParam("descricao") String descricao) {
    String nomeMetodo = Thread.currentThread()
            .getStackTrace()[1]
            .getMethodName();
    logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
    JsonNode resultado = canaisTools.consultaDescricaoCanal(descricao);

    return Response.ok(resultado)
            .build();
}

    @GET
    @Path("/v1/canal/codigo")
        public Response consultaCodigoCanal(@QueryParam("codigo") String codigo) {

        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        JsonNode resultado =
                canaisTools.consultaCodigoCanal(codigo);

        return Response.ok(resultado)
                .build();
    }


    @GET
    @Path("/v1/canais")
    public Response consultaTodosCanais() {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        JsonNode resultado =
                canaisTools.consultaTodosCanais();

        return Response.ok(resultado)
                .build();
    }
}