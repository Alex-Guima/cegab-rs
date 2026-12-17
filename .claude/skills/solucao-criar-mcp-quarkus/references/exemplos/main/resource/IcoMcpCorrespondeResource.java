package br.gov.caixa.siico.mcp.resource;

import br.gov.caixa.siico.mcp.tools.McpIcoCorrespondentesTools;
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

@ApplicationScoped
@Path("/api/correspondente")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class IcoMcpCorrespondeResource {

    private static final Logger logger =
            LoggerFactory.getLogger(IcoMcpCorrespondeResource.class);

    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    /** Aceita tanto "correspondente" quanto "correspondentes" (padrão da API do ICO). */
    private static final String BASE = "/v1/{recurso:correspondentes?}";

    private final McpIcoCorrespondentesTools correspondenteTools;

    public IcoMcpCorrespondeResource(McpIcoCorrespondentesTools correspondenteTools) {

        this.correspondenteTools = correspondenteTools;
    }

    @GET
    @Path(BASE)
    public Response consultaCorrespondentePorCodigo(
            @QueryParam("codigo") String codigo) {
        registrarChamada("consultaCorrespondentePorCodigo");
        return ok(correspondenteTools.consultaCorrespondentePorCodigo(codigo));
    }

    @GET
    @Path(BASE + "/{codigo}")
    public Response consultaCorrespondentePorCodigoNoPath(
            @PathParam("codigo") String codigo) {
        return consultaCorrespondentePorCodigo(codigo);
    }

    @GET
    @Path(BASE + "/por-razao-social")
    public Response consultaCorrespondentesPorRazaoSocial(
            @QueryParam("razao-social") String razaoSocial) {
        registrarChamada("consultaCorrespondentesPorRazaoSocial");
        return ok(correspondenteTools.consultaCorrespondentesPorRazaoSocial(razaoSocial));
    }

    @GET
    @Path(BASE + "/por-cnpj")
    public Response consultaCorrespondentesPorCnpj(
            @QueryParam("cnpj") String cnpj) {
        registrarChamada("consultaCorrespondentesPorCnpj");
        return ok(correspondenteTools.consultaCorrespondentesPorCnpj(cnpj));
    }

    @GET
    @Path(BASE + "/por-uf")
    public Response consultaCorrespondentesPorUf(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUf");
        return ok(correspondenteTools.consultaCorrespondentesPorUf(siglaUf, pagina));
    }

    @GET
    @Path(BASE + "/por-localidade")
    public Response consultaCorrespondentesPorLocalidade(
            @QueryParam("localidade") String localidade,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorLocalidade");
        return ok(correspondenteTools.consultaCorrespondentesPorLocalidade(localidade, pagina));
    }

    @GET
    @Path(BASE + "/por-cep")
    public Response consultaCorrespondentesPorCep(
            @QueryParam("cep") String cep,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorCep");
        return ok(correspondenteTools.consultaCorrespondentesPorCep(cep, pagina));
    }

    @GET
    @Path(BASE + "/por-uf-localidade-nome-fantasia")
    public Response consultaCorrespondentesPorUfLocalidadeNomeFantasia(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("localidade") String localidade,
            @QueryParam("nome-fantasia") String nomeFantasia,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUfLocalidadeNomeFantasia");
        return ok(correspondenteTools.consultaCorrespondentesPorUfLocalidadeNomeFantasia(
                siglaUf, localidade, nomeFantasia, pagina));
    }

    @GET
    @Path(BASE + "/por-uf-localidade-logradouro")
    public Response consultaCorrespondentesPorUfLocalidadeLogradouro(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("localidade") String localidade,
            @QueryParam("logradouro") String logradouro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUfLocalidadeLogradouro");
        return ok(correspondenteTools.consultaCorrespondentesPorUfLocalidadeLogradouro(
                siglaUf, localidade, logradouro, pagina));
    }

    @GET
    @Path(BASE + "/por-uf-localidade-logradouro-nome-fantasia")
    public Response consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("localidade") String localidade,
            @QueryParam("logradouro") String logradouro,
            @QueryParam("nome-fantasia") String nomeFantasia,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia");
        return ok(correspondenteTools.consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia(
                siglaUf, localidade, logradouro, nomeFantasia, pagina));
    }

    @GET
    @Path(BASE + "/por-bairro")
    public Response consultaCorrespondentesPorBairro(
            @QueryParam("bairro") String bairro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorBairro");
        return ok(correspondenteTools.consultaCorrespondentesPorBairro(bairro, pagina));
    }

    @GET
    @Path(BASE + "/por-logradouro")
    public Response consultaCorrespondentesPorLogradouro(
            @QueryParam("logradouro") String logradouro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorLogradouro");
        return ok(correspondenteTools.consultaCorrespondentesPorLogradouro(logradouro, pagina));
    }

    @GET
    @Path(BASE + "/por-uf-localidade")
    public Response consultaCorrespondentesPorUfLocalidade(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("localidade") String localidade,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUfLocalidade");
        return ok(correspondenteTools.consultaCorrespondentesPorUfLocalidade(siglaUf, localidade, pagina));
    }

    @GET
    @Path(BASE + "/por-nome-fantasia")
    public Response consultaCorrespondentesPorNomeFantasia(
            @QueryParam("nome-fantasia") String nomeFantasia,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorNomeFantasia");
        return ok(correspondenteTools.consultaCorrespondentesPorNomeFantasia(nomeFantasia, pagina));
    }

    @GET
    @Path(BASE + "/por-uf-bairro")
    public Response consultaCorrespondentesPorUfBairro(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("bairro") String bairro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUfBairro");
        return ok(correspondenteTools.consultaCorrespondentesPorUfBairro(siglaUf, bairro, pagina));
    }

    @GET
    @Path(BASE + "/por-uf-localidade-bairro")
    public Response consultaCorrespondentesPorUfLocalidadeBairro(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("localidade") String localidade,
            @QueryParam("bairro") String bairro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUfLocalidadeBairro");
        return ok(correspondenteTools.consultaCorrespondentesPorUfLocalidadeBairro(
                siglaUf, localidade, bairro, pagina));
    }

    @GET
    @Path(BASE + "/por-uf-localidade-bairro-logradouro")
    public Response consultaCorrespondentesPorUfLocalidadeBairroLogradouro(
            @QueryParam("sigla-uf") String siglaUf,
            @QueryParam("localidade") String localidade,
            @QueryParam("bairro") String bairro,
            @QueryParam("logradouro") String logradouro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorUfLocalidadeBairroLogradouro");
        return ok(correspondenteTools.consultaCorrespondentesPorUfLocalidadeBairroLogradouro(
                siglaUf, localidade, bairro, logradouro, pagina));
    }

    @GET
    @Path(BASE + "/por-bairro-logradouro")
    public Response consultaCorrespondentesPorBairroLogradouro(
            @QueryParam("bairro") String bairro,
            @QueryParam("logradouro") String logradouro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorBairroLogradouro");
        return ok(correspondenteTools.consultaCorrespondentesPorBairroLogradouro(bairro, logradouro, pagina));
    }

    @GET
    @Path(BASE + "/por-localidade-bairro-logradouro")
    public Response consultaCorrespondentesPorLocalidadeBairroLogradouro(
            @QueryParam("localidade") String localidade,
            @QueryParam("bairro") String bairro,
            @QueryParam("logradouro") String logradouro,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorLocalidadeBairroLogradouro");
        return ok(correspondenteTools.consultaCorrespondentesPorLocalidadeBairroLogradouro(
                localidade, bairro, logradouro, pagina));
    }

    @GET
    @Path(BASE + "/convenio")
    public Response consultaCorrespondentesPorConvenio(
            @QueryParam("tipo-convenio") Integer tipoConvenio,
            @QueryParam("pagina") String pagina) {
        registrarChamada("consultaCorrespondentesPorConvenio");
        return ok(correspondenteTools.consultaCorrespondentesPorConvenio(tipoConvenio, pagina));
    }

    private static Response ok(JsonNode resultado) {
        return Response.ok(resultado).build();
    }

    private void registrarChamada(String nomeMetodo) {
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
    }
}