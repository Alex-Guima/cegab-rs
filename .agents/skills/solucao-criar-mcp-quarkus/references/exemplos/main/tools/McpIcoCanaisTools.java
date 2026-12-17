package br.gov.caixa.siico.mcp.tools;



import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkiverse.mcp.server.Tool;
import jakarta.enterprise.context.ApplicationScoped;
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
import java.util.Locale;

@ApplicationScoped
public class McpIcoCanaisTools {

    private static final Logger logger =
            LoggerFactory.getLogger(McpIcoCanaisTools.class);
    static final String NOMECLASSE = Thread.currentThread()
            .getStackTrace()[1]
            .getClassName();

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    static final String ENDPOINTBANCO = "/informacoes-corporativas-publicas/v1/canais";

    @ConfigProperty(name = "url.apim")
    String urlApim;

    @ConfigProperty(name = "api.key.acx")
    String apiKeyAcx;


    @Tool(name="consulta-codigo-canal",
            title="Consulta Código Canal",
            description = """
                   Consulte todos os canais de atendimentos, quando não for solicitado por extenso
                   o nome do canal ou do código do canal, então será retornado todos os canais.
                    @Args:
                        codigoCanal (str): A entrada será o código do canal de atendimento.
        
                    @Returns:
                        _type_: Retorna todos os dados do canal de atendimento.
                """,
            annotations = @Tool.Annotations(
                    title = "Consulta Código Canal.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCodigoCanal(String codigoCanal) {
//        Consulte todos os canais de atendimentos, quando não for solicitado por extenso
//        o nome do canal ou do código do canal, então será retornado todos os canais.
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String urlico = String.format("%s%s%s%s",
                    urlApim, ENDPOINTBANCO, "?codigo-canal=", encode(codigoCanal));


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


    @Tool(name="consulta-descricao-canal",
            title="Consulta Descrição Canal",
            description = """
                    Obtém os dados completos de um canal de atendimento com base em sua descrição.
                    Entrada:
                        - descricaoCanal (string): descrição, nome ou termo de identificação do canal de atendimento.
                    Processamento:
                        - Realiza a busca do canal correspondente nas bases de dados corporativas.
                        - Identifica o canal mais aderente à descrição informada.
                        - Recupera todas as informações disponíveis relacionadas ao canal.
                    @Args:
                        descricaoCanal (str): A entrada será a descrição do canal de atendimento.
                    @Returns:
                        _type_: Retorna todos os dados do canal de atendimento.
                """,
            annotations = @Tool.Annotations(
                    title = "Consulta Descrição Canal.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaDescricaoCanal(String descricaoCanal) {
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);

        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String urlico = String.format("%s%s%s%s",
                    urlApim, ENDPOINTBANCO, "?descricao-canal=", encode(descricaoCanal.toUpperCase(new Locale("pt", "BR"))));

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

    @Tool(name="consulta-todos-canais",
            title="Consulta Todos os Canais",
            description = """
                    Consulte todos os canais de atendimentos, quando não for solicitado por extenso
                    o nome do canal ou do código do canal, então será retornado todos os canais.
                   @return:
                        _type_: Retorna todos os canais de atendimento.
                   """,
            annotations = @Tool.Annotations(
                    title = "Consulta Todos os Canais.",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaTodosCanais() {
//        Consulte todos os canais de atendimentos, quando não for solicitado por extenso
//        o nome do canal ou do código do canal, então será retornado todos os canais.
        String nomeMetodo = Thread.currentThread()
                .getStackTrace()[1]
                .getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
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

