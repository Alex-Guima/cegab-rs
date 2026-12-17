package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoFeriadosTools;
import br.gov.caixa.siico.mcp.utils.Constantes;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
@Path("/api/feriado")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class IcoMcpFeriadoResource {

    private static final Logger logger =
            LoggerFactory.getLogger(IcoMcpFeriadoResource.class);

    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    private final McpIcoFeriadosTools feriadosTools;

    public IcoMcpFeriadoResource(McpIcoFeriadosTools feriadosTools) {
        this.feriadosTools = feriadosTools;
    }

    @GET
    @Path("/v1/feriados/nacionais/por-data-inicial")
    public Response consultaFeriadosNacionaisPorDataInicial(
            @QueryParam("data-inicial") String dataInicial) {
        registrarChamada("consultaFeriadosNacionaisPorDataInicial");
        return Response.ok(feriadosTools.consultaFeriadosNacionaisPorDataInicial(dataInicial)).build();
    }


    @GET
    @Path("/v1/feriados/nacionais")
    public Response consultaFeriadosNacionais(
            @QueryParam("data-inicial") String dataInicial,
            @QueryParam("data-final") String dataFinal) {
        registrarChamada("consultaFeriadosNacionais");
        return Response.ok(feriadosTools.consultaFeriadosNacionais(dataInicial, dataFinal)).build();
    }

    @GET
    @Path("/v1/feriados/estaduais/por-data-inicial")
    public Response consultaFeriadosEstaduaisPorDataInicial(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("data-inicial") String dataInicial) {
        registrarChamada("consultaFeriadosEstaduaisPorDataInicial");
        return Response.ok(feriadosTools.consultaFeriadosEstaduaisPorDataInicial(siglaUf, dataInicial)).build();
    }


    @GET
    @Path("/v1/feriados/estaduais")
    public Response consultaFeriadosEstaduais(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("data-inicial") String dataInicial,
            @QueryParam("data-final") String dataFinal) {
        registrarChamada("consultaFeriadosEstaduais");
        return Response.ok(feriadosTools.consultaFeriadosEstaduais(siglaUf, dataInicial, dataFinal)).build();
    }

    @GET
    @Path("/v1/feriados/municipais/por-data-inicial")
    public Response consultaFeriadosMunicipaisPorDataInicial(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("codigo-localidade") String codigoLocalidade,
            @QueryParam("data-inicial") String dataInicial) {
        registrarChamada("consultaFeriadosMunicipaisPorDataInicial");
        return Response.ok(feriadosTools.consultaFeriadosMunicipaisPorDataInicial(
                siglaUf, codigoLocalidade, dataInicial)).build();
    }

    @GET
    @Path("/v1/feriados/municipais")
    public Response consultaFeriadosMunicipais(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("codigo-localidade") String codigoLocalidade,
            @QueryParam("data-inicial") String dataInicial,
            @QueryParam("data-final") String dataFinal) {
        registrarChamada("consultaFeriadosMunicipais");
        return Response.ok(feriadosTools.consultaFeriadosMunicipais(
                siglaUf, codigoLocalidade, dataInicial, dataFinal)).build();
    }

    private void registrarChamada(String nomeMetodo) {
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
    }
}