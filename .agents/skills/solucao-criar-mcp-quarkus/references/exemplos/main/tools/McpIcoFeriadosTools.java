package br.gov.caixa.siico.mcp.tools;

import br.gov.caixa.siico.mcp.utils.Constantes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.Map;

@ApplicationScoped
public class McpIcoFeriadosTools {

    private static final Logger logger =
            LoggerFactory.getLogger(McpIcoFeriadosTools.class);
    static final String NOMECLASSE = McpIcoFeriadosTools.class.getName();

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    static final String ENDPOINT_FERIADOS_V1 = "/informacoes-corporativas-publicas/v1/feriados";
    private static final DateTimeFormatter FORMATO_DATA_ENTRADA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter FORMATO_DATA_API = DateTimeFormatter.ISO_LOCAL_DATE;

    @ConfigProperty(name = "url.apim")
    String urlApim;

    @ConfigProperty(name = "api.key.acx")
    String apiKeyAcx;

        @Tool(name = "consulta-feriados-nacionais-por-data-inicial",
            title = "Consulta Feriados Nacionais por Data Inicial",
            description = "Consulta feriados nacionais a partir de uma data, sem informar data final. "
                + "Informe a data no formato DD/MM/AAAA.",
            annotations = @Tool.Annotations(
                title = "Consulta Feriados Nacionais por Data Inicial",
                readOnlyHint = true,
                destructiveHint = false
            )
        )
        public JsonNode consultaFeriadosNacionaisPorDataInicial(
            @ToolArg(description = "Data inicial no formato DD/MM/AAAA.") String dataInicial) {
        return consultarFeriados("N", null, null, dataInicial, null);
        }

    @Tool(name = "consulta-feriados-nacionais",
            title = "Consulta Feriados Nacionais",
            description = "Consulta feriados de abrangência nacional a partir de uma data. "
                    + "Informe a data no formato DD/MM/AAAA e, opcionalmente, uma data final.",
            annotations = @Tool.Annotations(
                    title = "Consulta Feriados Nacionais",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaFeriadosNacionais(
            @ToolArg(description = "Data inicial no formato DD/MM/AAAA.") String dataInicial,
            @ToolArg(description = "Data final opcional no formato DD/MM/AAAA.", required = false) String dataFinal) {
        return consultarFeriados("N", null, null, dataInicial, dataFinal);
    }

        @Tool(name = "consulta-feriados-estaduais-por-data-inicial",
            title = "Consulta Feriados Estaduais por Data Inicial",
            description = "Consulta feriados estaduais pela UF a partir de uma data, sem data final. "
                + "Informe a data no formato DD/MM/AAAA.",
            annotations = @Tool.Annotations(
                title = "Consulta Feriados Estaduais por Data Inicial",
                readOnlyHint = true,
                destructiveHint = false
            )
        )
        public JsonNode consultaFeriadosEstaduaisPorDataInicial(
            @ToolArg(description = "Sigla da Unidade Federativa, por exemplo SP.") String siglaUf,
            @ToolArg(description = "Data inicial no formato DD/MM/AAAA.") String dataInicial) {
        return consultarFeriados("E", siglaUf, null, dataInicial, null);
        }

    @Tool(name = "consulta-feriados-estaduais",
            title = "Consulta Feriados Estaduais",
            description = "Consulta feriados de abrangência estadual pela UF. "
                    + "Informe as datas no formato DD/MM/AAAA; a data final é opcional.",
            annotations = @Tool.Annotations(
                    title = "Consulta Feriados Estaduais",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaFeriadosEstaduais(
            @ToolArg(description = "Sigla da Unidade Federativa, por exemplo SP.") String siglaUf,
            @ToolArg(description = "Data inicial no formato DD/MM/AAAA.") String dataInicial,
            @ToolArg(description = "Data final opcional no formato DD/MM/AAAA.", required = false) String dataFinal) {
        return consultarFeriados("E", siglaUf, null, dataInicial, dataFinal);
    }

        @Tool(name = "consulta-feriados-municipais-por-data-inicial",
            title = "Consulta Feriados Municipais por Data Inicial",
            description = "Consulta feriados municipais pela UF e código da localidade a partir de uma data, "
                + "sem informar data final. Informe a data no formato DD/MM/AAAA.",
            annotations = @Tool.Annotations(
                title = "Consulta Feriados Municipais por Data Inicial",
                readOnlyHint = true,
                destructiveHint = false
            )
        )
        public JsonNode consultaFeriadosMunicipaisPorDataInicial(
            @ToolArg(description = "Sigla da Unidade Federativa, por exemplo SP.") String siglaUf,
            @ToolArg(description = "Código da localidade.") String codigoLocalidade,
            @ToolArg(description = "Data inicial no formato DD/MM/AAAA.") String dataInicial) {
        return consultarFeriados("M", siglaUf, codigoLocalidade, dataInicial, null);
        }

    @Tool(name = "consulta-feriados-municipais",
            title = "Consulta Feriados Municipais",
            description = "Consulta feriados de abrangência municipal pela UF e código da localidade. "
                    + "Informe as datas no formato DD/MM/AAAA; a data final é opcional.",
            annotations = @Tool.Annotations(
                    title = "Consulta Feriados Municipais",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaFeriadosMunicipais(
            @ToolArg(description = "Sigla da Unidade Federativa, por exemplo SP.") String siglaUf,
            @ToolArg(description = "Código da localidade.") String codigoLocalidade,
            @ToolArg(description = "Data inicial no formato DD/MM/AAAA.") String dataInicial,
            @ToolArg(description = "Data final opcional no formato DD/MM/AAAA.", required = false) String dataFinal) {
        return consultarFeriados("M", siglaUf, codigoLocalidade, dataInicial, dataFinal);
    }

    private JsonNode consultarFeriados(String abrangencia, String siglaUf,
                                       String codigoLocalidade, String dataInicial,
                                       String dataFinal) {
        String nomeMetodo = Thread.currentThread().getStackTrace()[1].getMethodName();
        logger.info(Constantes.INFO_CLASSE_METODO, NOMECLASSE, nomeMetodo);
        ObjectMapper objectMapper = new ObjectMapper();

        try {
            Map<String, String> filtros = new LinkedHashMap<>();
            filtros.put("abrangencia", abrangencia);
            if (siglaUf != null) {
                validarObrigatorio(siglaUf, "sigla-uf");
                filtros.put("sigla-uf", siglaUf.trim());
            }
            if (codigoLocalidade != null) {
                validarObrigatorio(codigoLocalidade, "codigo-localidade");
                filtros.put("codigo-localidade", codigoLocalidade.trim());
            }
            filtros.put("data-inicial", formatarDataParaApi(dataInicial));
            if (dataFinal != null && !dataFinal.isBlank()) {
                filtros.put("data-final", formatarDataParaApi(dataFinal));
            }

            String query = filtros.entrySet().stream()
                    .map(filtro -> encode(filtro.getKey()) + "=" + encode(filtro.getValue()))
                    .reduce((primeiro, segundo) -> primeiro + "&" + segundo)
                    .orElse("");
            String urlIco = urlApim + ENDPOINT_FERIADOS_V1 + "?" + query;
            logger.info("URL de consulta de feriados: {}", urlIco);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlIco))
                    .timeout(Duration.ofSeconds(Constantes.INFO_DURATION))
                    .header(Constantes.INFO_AUTHORIZATION, Constantes.INFO_NO_AUTH)
                    .header(Constantes.INFO_APIKEY, apiKeyAcx)
                    .header(Constantes.INFO_CONTENT_TYPE, Constantes.INFO_APPLICATION_JSON)
                    .GET()
                    .build();

            HttpResponse<String> response =
                    HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            logger.info(Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO, response.statusCode());
            if (response.statusCode() >= 300) {
                return erro(objectMapper, "API de feriados retornou HTTP "
                        + response.statusCode() + ": " + response.body());
            }
            JsonNode resposta = objectMapper.readTree(response.body());
            JsonNode noProcurador = resposta.findValue("NO_PROCURADOR");
            if (noProcurador != null && !noProcurador.isNull()) {
                logger.info("NO_PROCURADOR={}", noProcurador.asText());
            }
            return resposta;
        } catch (DateTimeParseException | IllegalArgumentException e) {
            return erro(objectMapper, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_THREAD, nomeMetodo, e);
            return erro(objectMapper, Constantes.ERRO_MENSAGEM_SUCESSO);
        } catch (Exception e) {
            logger.error(Constantes.ERRO_MENSAGEM_FALHA_GERAL, e);
            return erro(objectMapper, e.getMessage());
        }
    }

    static String formatarDataParaApi(String data) {
        if (data == null || data.isBlank()) {
            throw new IllegalArgumentException("A data inicial é obrigatória (formato DD/MM/AAAA).");
        }
        try {
            return LocalDate.parse(data.trim(), FORMATO_DATA_ENTRADA).format(FORMATO_DATA_API);
        } catch (DateTimeParseException e) {
            throw new DateTimeParseException(
                    "Data inválida: informe no formato DD/MM/AAAA.", data, e.getErrorIndex(), e);
        }
    }

    private static void validarObrigatorio(String valor, String nomeParametro) {
        if (valor.isBlank()) {
            throw new IllegalArgumentException("O parâmetro " + nomeParametro + " é obrigatório.");
        }
    }

    static JsonNode erro(ObjectMapper objectMapper, String mensagem) {
        ObjectNode resposta = objectMapper.createObjectNode();
        resposta.put(Constantes.ERRO, mensagem == null ? Constantes.ERRO_MENSAGEM_SUCESSO : mensagem);
        return resposta;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
