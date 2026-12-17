package br.gov.caixa.siico.mcp.tools;



import br.gov.caixa.siico.mcp.utils.Constantes;
import br.gov.caixa.siico.mcp.utils.TokenUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;


@ApplicationScoped
public class McpIcoBancosTools {

    private static final Logger logger =
            LoggerFactory.getLogger(McpIcoBancosTools.class);
    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    private static final String FORMATO_URL = "%s%s%s%s";
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    static final String ENDPOINTBANCO = "/informacoes-corporativas-publicas/v1/bancos";

    @ConfigProperty(name = "url.apim")
    String urlApim;

    @ConfigProperty(name = "api.key.acx")
    String apiKeyAcx;

    @Tool(name="consulta-nome-banco",
            title="Consulta Nome Banco.",
            description = """
                   Realiza a consulta de uma instituição financeira com base no nome informado,
                   retornando todas as informações associadas ao banco localizado.
                   @param:
                        banco (String): O parâmetro de entrada corresponde ao nome
                        da instituição financeira a ser consultada.
                   @return:
                        _type_: Retorna todas as informações associadas ao banco localizado na consulta.
                   """,
            annotations = @Tool.Annotations(
                    title = "Consulta Nome Banco.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaNomeBanco(
            @ToolArg(description = "A entrada será o nome do banco.") String banco) {
        //Consulta o nome do banco, então a entrada será o nome do banco e será retornado os dados do banco.
        // Args:
        // banco (String): A entrada será o banco.
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String urlico = String.format(FORMATO_URL,
                    urlApim, ENDPOINTBANCO, "?nome-banco=", encode(banco));

            HttpRequest request1 = HttpRequest.newBuilder()
                    .uri(URI.create(urlico))
                    .timeout(Duration.ofSeconds(Constantes.INFO_DURATION))
                    .header(Constantes.INFO_AUTHORIZATION, Constantes.INFO_NO_AUTH)
                    .header(Constantes.INFO_APIKEY, apiKeyAcx)
                    .header(Constantes.INFO_CONTENT_TYPE, Constantes.INFO_APPLICATION_JSON)
                    .GET()
                    .build();
            HttpResponse<String> response =
                    HTTP_CLIENT.send(request1, HttpResponse.BodyHandlers.ofString());
            logger.info(Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO, response.statusCode());
            JsonNode json = objectMapper.readTree(response.body());
            if (json.has(Constantes.ERRO)) {
                return objectMapper.createObjectNode()
                        .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);
            }

            return json;
        } catch (InterruptedException e) {
            // ✅ obrigatório para Sonar / boas práticas
            Thread.currentThread().interrupt();
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_THREAD, nomeMetodo, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);

        } catch (Exception e) {
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_GERAL, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, e.getMessage());
        }

    }

    //@Authenticated
    @Tool(name="consulta-codigo-banco",
            title="Consulta Código Banco",
            description = """
                    Consulta uma instituição financeira por meio do seu código do banco.
                    Recebe o código do banco como parâmetro de entrada e retorna
                    os dados completos da instituição consultada.
                   @param:
                        codigo (String): O parâmetro de entrada corresponde ao código
                        da instituição financeira a ser consultada.
                   @return:
                        _type_: Retorna todas as informações associadas ao banco localizado na consulta.
                   """,
            annotations = @Tool.Annotations(
                    title = "Consulta Código Banco.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCodigoBanco(
            @ToolArg(description = "A entrada será o nome do banco.") String codigo) {
        // Consulte o código do banco, então a entrada será o código do banco e
        // o retorno será todos os dados do banco.
        // Args:
        // banco (String): A entrada será o código do banco.
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String urlico = String.format(FORMATO_URL,
                    urlApim, ENDPOINTBANCO, "/", encode(codigo));


            HttpRequest request1 = HttpRequest.newBuilder()
                    .uri(URI.create(urlico))
                    .timeout(Duration.ofSeconds(Constantes.INFO_DURATION))
                    .header(Constantes.INFO_AUTHORIZATION, Constantes.INFO_NO_AUTH)
                    .header(Constantes.INFO_APIKEY, apiKeyAcx)
                    .header(Constantes.INFO_CONTENT_TYPE, Constantes.INFO_APPLICATION_JSON)
                    .GET()
                    .build();
            HttpResponse<String> response =
                    HTTP_CLIENT.send(request1, HttpResponse.BodyHandlers.ofString());
            logger.info(Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO, response.statusCode());
            JsonNode json = objectMapper.readTree(response.body());
            if (json.has(Constantes.ERRO)) {
                return objectMapper.createObjectNode()
                        .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);
            }

            return json;
        } catch (InterruptedException e) {
            // ✅ obrigatório para Sonar / boas práticas
            Thread.currentThread().interrupt();
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_THREAD, nomeMetodo, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);

        } catch (Exception e) {
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_GERAL, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, e.getMessage());
        }

    }

    @Tool(name="consulta-codigo-ispb-banco",
            title="Consulta Código Banco",
            description = """
                    Consulta o código do ISPB Identificador do Sistema de Pagamentos Brasileiro.
                    É um código numérico de 8 dígitos atribuído pelo Banco Central
                    a cada instituição financeira participante do
                    Sistema de Pagamentos Brasileiro (SPB) e será retornado os dados do banco.
                   @param:
                        codigo (String): O parâmetro de entrada corresponde ao código ISPB 
                        (Identificador do Sistema de Pagamentos Brasileiro) 
                        da instituição financeira a ser consultada.
                   @return:
                        _type_: Retorna todas as informações associadas ao banco localizado na consulta.
                   """,
            annotations = @Tool.Annotations(
                    title = "Consulta Código do ispb do Banco.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCodigoIspbBanco(
            @ToolArg(description = "A entrada será o código do ispb do banco.") String codigo) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        logger.info(" {} ", codigo);

        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String urlico = String.format(FORMATO_URL,
                    urlApim, ENDPOINTBANCO, "?ispb=", encode(codigo));

            HttpRequest request1 = HttpRequest.newBuilder()
                    .uri(URI.create(urlico))
                    .timeout(Duration.ofSeconds(Constantes.INFO_DURATION))
                    .header(Constantes.INFO_AUTHORIZATION, Constantes.INFO_NO_AUTH)
                    .header(Constantes.INFO_APIKEY, apiKeyAcx)
                    .header(Constantes.INFO_CONTENT_TYPE, Constantes.INFO_APPLICATION_JSON)
                    .GET()
                    .build();
            HttpResponse<String> response =
                    HTTP_CLIENT.send(request1, HttpResponse.BodyHandlers.ofString());
            logger.info(Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO, response.statusCode());
            JsonNode json = objectMapper.readTree(response.body());
            if (json.has(Constantes.ERRO)) {
                return objectMapper.createObjectNode()
                        .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);
            }

            return json;
        } catch (InterruptedException e) {
            // ✅ obrigatório para Sonar / boas práticas
            Thread.currentThread().interrupt();
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_THREAD, nomeMetodo, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);

        } catch (Exception e) {
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_GERAL, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, e.getMessage());
        }

    }

    @Tool(name="consulta-situacao-banco",
            title="Consulta Situação Banco",
            description = """
                    Indica a situação cadastral da instituição financeira no Sistema de
                    Pagamentos Brasileiro (SPB), permitindo identificar se o banco está
                    Ativo ou Inativo para consulta e utilização dos seus dados.
                   @param:
                        situacao (String): A entrada indica a situação do banco,
                        permitindo os valores de 'Ativo' ou de 'Inativo'..
                   @return:
                        _type_: Retorna todas as informações associadas ao banco localizado na consulta.
                   """,
            annotations = @Tool.Annotations(
                    title = "Consulta Código do ispb do Banco.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaSituacaoBanco(
            @ToolArg(description = "A entrada será o código do ispb do banco.") String situacao) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String urlico = String.format(FORMATO_URL,
                    urlApim, ENDPOINTBANCO, "?situacao=", encode(situacao));

            HttpRequest request1 = HttpRequest.newBuilder()
                    .uri(URI.create(urlico))
                    .timeout(Duration.ofSeconds(Constantes.INFO_DURATION))
                    .header(Constantes.INFO_AUTHORIZATION, Constantes.INFO_NO_AUTH)
                    .header(Constantes.INFO_APIKEY, apiKeyAcx)
                    .header(Constantes.INFO_CONTENT_TYPE, Constantes.INFO_APPLICATION_JSON)
                    .GET()
                    .build();
            HttpResponse<String> response =
                    HTTP_CLIENT.send(request1, HttpResponse.BodyHandlers.ofString());
            logger.info(Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO, response.statusCode());
            JsonNode json = objectMapper.readTree(response.body());
            if (json.has(Constantes.ERRO)) {
                return objectMapper.createObjectNode()
                        .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);
            }

            return json;
        } catch (InterruptedException e) {
            // ✅ obrigatório para Sonar / boas práticas
            Thread.currentThread().interrupt();
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_THREAD, nomeMetodo, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);

        } catch (Exception e) {
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_GERAL, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, e.getMessage());
        }

    }

    //@Authenticated
    @Tool(name="consulta-todos-bancos",
            title="Consulta Todos os Bancos",
            description = """
                    Consulta todos os bancos, então a entrada será vazia e
                    será retornado todos os dados dos bancos.
                   @return:
                        _type_: Retorna todas as informações associadas ao banco localizado na consulta.
                   """,
            annotations = @Tool.Annotations(
                    title = "Consulta Todos os Bancos.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    //@RolesAllowed({"ANA_ADMIN", "ANA_AUDITOR", "ANA_GESTOR", "ANA_USR"})
    public JsonNode consultaTodosBancos(@Context HttpHeaders headers) {
//        Consulta todos os bancos, então a entrada será vazia e
//        será retornado todos os dados dos bancos.
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        logger.info("Token recebido: {}", TokenUtils.obterToken(headers).orElse("não informado"));
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String urlico = String.format("%s%s",
                    urlApim, ENDPOINTBANCO);

            HttpRequest request1 = HttpRequest.newBuilder()
                    .uri(URI.create(urlico))
                    .timeout(Duration.ofSeconds(Constantes.INFO_DURATION))
                    .header(Constantes.INFO_AUTHORIZATION, Constantes.INFO_NO_AUTH)
                    .header(Constantes.INFO_APIKEY, apiKeyAcx)
                    .header(Constantes.INFO_CONTENT_TYPE, Constantes.INFO_APPLICATION_JSON)
                    .GET()
                    .build();
            HttpResponse<String> response =
                    HTTP_CLIENT.send(request1, HttpResponse.BodyHandlers.ofString());

            logger.info(Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO, response.statusCode());
            JsonNode json = objectMapper.readTree(response.body());
            if (json.has(Constantes.ERRO)) {
                return objectMapper.createObjectNode()
                        .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);
            }

            return json;
        } catch (InterruptedException e) {
            // ✅ obrigatório para Sonar / boas práticas
            Thread.currentThread().interrupt();
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_THREAD, nomeMetodo, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, Constantes.ERRO_MENSAGEM_SUCESSO);

        } catch (Exception e) {
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_GERAL, e);
            return objectMapper.createObjectNode()
                    .put(Constantes.ERRO, e.getMessage());
        }

    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

}

