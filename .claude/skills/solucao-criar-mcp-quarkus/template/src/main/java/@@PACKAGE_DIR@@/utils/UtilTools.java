package @@BASE_PACKAGE@@.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utilitário centralizado para execução das tools MCP: montagem de URL,
 * chamada HTTP, paginação, validações, normalizações e respostas de erro.
 */
public final class UtilTools {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(UtilTools.class);

    public static final String PARAM_PAGINA = "pagina";
    public static final String PAGINA_PADRAO = "1";

    private static final String TERMO_LOCALIDADE = "localidade";
    private static final String TERMO_CEP = "cep";
    private static final Locale LOCALE_PT_BR = Locale.of("pt", "BR");

    private static final Pattern UF_PATTERN =
            Pattern.compile("[A-Za-z]{2}");

    private static final Pattern CEP_PATTERN =
            Pattern.compile("\\d{8}");

    private static final Pattern NUMERO_PATTERN =
            Pattern.compile("\\d+");

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(
                    Duration.ofSeconds(Constantes.INFO_DURATION)
            )
            .build();

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private UtilTools() {
    }

    // -------------------------------------------------------------------------
    // Execução centralizada das tools
    // -------------------------------------------------------------------------

    /**
     * Executa uma tool: monta os parâmetros, constrói a URL, realiza a
     * chamada HTTP e converte falhas em respostas de erro.
     *
     * @param nomeClasse         nome da classe da tool (para log)
     * @param nomeMetodo         nome do método da tool (para log)
     * @param urlBase            URL base do APIM
     * @param apiKey             chave de API enviada no cabeçalho
     * @param endpoint           endpoint completo a ser consultado
     * @param montadorParametros preenche os parâmetros de query
     * @return JSON retornado pela API ou JSON de erro
     */
    public static JsonNode executarTool(
            String nomeClasse,
            String nomeMetodo,
            String urlBase,
            String apiKey,
            String endpoint,
            Consumer<Map<String, String>> montadorParametros
    ) {
        LOGGER.info(
                Constantes.INFO_CLASSE_METODO,
                nomeClasse,
                nomeMetodo
        );

        try {
            Map<String, String> parametros = new LinkedHashMap<>();

            montadorParametros.accept(parametros);

            validarConfiguracao(urlBase, apiKey);

            String urlConsulta = construirUrl(
                    urlBase,
                    endpoint,
                    parametros
            );

            return realizarConsulta(
                    urlConsulta,
                    apiKey,
                    nomeMetodo
            );
        } catch (IllegalArgumentException e) {
            LOGGER.warn(
                    "Parâmetros inválidos na tool {}: {}",
                    nomeMetodo,
                    e.getMessage()
            );

            return criarRespostaErro(e.getMessage());
        } catch (Exception e) {
            LOGGER.error(
                    "Falha ao executar a tool {}.",
                    nomeMetodo,
                    e
            );

            return criarRespostaErro(
                    obterMensagemSegura(e)
            );
        }
    }

    // -------------------------------------------------------------------------
    // Realização da chamada HTTP
    // -------------------------------------------------------------------------

    private static JsonNode realizarConsulta(
            String urlConsulta,
            String apiKey,
            String nomeMetodo
    ) {
        try {
            LOGGER.info(
                    "Executando a tool {} no endpoint {}",
                    nomeMetodo,
                    ocultarParametrosSensiveis(urlConsulta)
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlConsulta))
                    .timeout(
                            Duration.ofSeconds(
                                    Constantes.INFO_DURATION
                            )
                    )
                    .header(
                            Constantes.INFO_AUTHORIZATION,
                            Constantes.INFO_NO_AUTH
                    )
                    .header(
                            Constantes.INFO_APIKEY,
                            apiKey
                    )
                    .header(
                            Constantes.INFO_CONTENT_TYPE,
                            Constantes.INFO_APPLICATION_JSON
                    )
                    .header(
                            "Accept",
                            Constantes.INFO_APPLICATION_JSON
                    )
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(
                            StandardCharsets.UTF_8
                    )
            );

            int statusCode = response.statusCode();

            LOGGER.info(
                    Constantes.INFO_MENSAGEM_CONEXAO_SUCESSO,
                    statusCode
            );

            if (statusCode / 100 != 2) {
                LOGGER.warn(
                        "A API retornou status HTTP {} na tool {}.",
                        statusCode,
                        nomeMetodo
                );

                return criarRespostaErroHttp(
                        statusCode,
                        response.body()
                );
            }

            String corpoResposta = response.body();

            if (corpoResposta.isBlank()) {
                return criarRespostaErro(
                        "A API retornou uma resposta vazia."
                );
            }

            return OBJECT_MAPPER.readTree(corpoResposta);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            LOGGER.error(
                    Constantes.ERRO_MENSAGEM_FALHA_THREAD,
                    nomeMetodo,
                    e
            );

            return criarRespostaErro(
                    "A chamada à API foi interrompida."
            );

        } catch (Exception e) {
            LOGGER.error(
                    Constantes.ERRO_MENSAGEM_FALHA_GERAL,
                    e
            );

            return criarRespostaErro(
                    obterMensagemSegura(e)
            );
        }
    }

    // -------------------------------------------------------------------------
    // Construção da URL
    // -------------------------------------------------------------------------

    private static String construirUrl(
            String urlBase,
            String endpoint,
            Map<String, String> parametros
    ) {
        StringBuilder url = new StringBuilder();

        url.append(removerBarraFinal(urlBase));

        if (endpoint != null && !endpoint.isBlank()) {
            url.append(endpoint);
        }

        if (!parametros.isEmpty()) {
            url.append("?");

            boolean primeiroParametro = true;

            for (Map.Entry<String, String> parametro
                    : parametros.entrySet()) {

                if (!primeiroParametro) {
                    url.append("&");
                }

                url.append(encode(parametro.getKey()));
                url.append("=");
                url.append(encode(parametro.getValue()));

                primeiroParametro = false;
            }
        }

        return url.toString();
    }

    // -------------------------------------------------------------------------
    // Regra centralizada de paginação
    // -------------------------------------------------------------------------

    /**
     * Adiciona o parâmetro pagina à consulta.
     *
     * Quando pagina for null, vazia ou contiver somente espaços,
     * o valor padrão "1" será utilizado.
     */
    public static void adicionarPagina(
            Map<String, String> parametros,
            String pagina
    ) {
        parametros.put(
                PARAM_PAGINA,
                normalizarPagina(pagina)
        );
    }

    /**
     * Normaliza e valida o número da página.
     *
     * Exemplos:
     * null  -> "1"
     * ""    -> "1"
     * "  "  -> "1"
     * "01"  -> "1"
     * "3"   -> "3"
     */
    private static String normalizarPagina(String pagina) {
        if (pagina == null || pagina.isBlank()) {
            return PAGINA_PADRAO;
        }

        String paginaNormalizada = pagina.trim();

        validarPadrao(
                paginaNormalizada,
                NUMERO_PATTERN,
                "A página deve possuir um número inteiro positivo."
        );

        try {
            long numeroPagina = Long.parseLong(
                    paginaNormalizada
            );

            if (numeroPagina < 1) {
                throw new IllegalArgumentException(
                        "A página deve ser maior ou igual a 1."
                );
            }

            return String.valueOf(numeroPagina);

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "O valor informado para a página é inválido.",
                    e
            );
        }
    }

    // -------------------------------------------------------------------------
    // Validações e normalizações
    // -------------------------------------------------------------------------

    private static void validarConfiguracao(
            String urlBase,
            String apiKey
    ) {
        validarObrigatorio(
                urlBase,
                "url.apim"
        );

        validarObrigatorio(
                apiKey,
                "api.key.acx"
        );
    }

    public static void adicionarObrigatorio(
            Map<String, String> parametros,
            String nomeParametroApi,
            Object valor,
            String nomeArgumento
    ) {
        validarObrigatorio(
                valor,
                nomeArgumento
        );

        parametros.put(
                nomeParametroApi,
                valorNormalizado(valor)
        );
    }

    public static void validarObrigatorio(
            Object valor,
            String nomeParametro
    ) {
        if (valor == null
                || String.valueOf(valor).isBlank()) {
            throw new IllegalArgumentException(
                    "O parâmetro '" + nomeParametro
                            + "' é obrigatório."
            );
        }
    }

    public static void validarPadrao(
            String valor,
            Pattern padrao,
            String mensagem
    ) {
        if (valor == null
                || !padrao.matcher(valor).matches()) {
            throw new IllegalArgumentException(mensagem);
        }
    }

    public static String normalizarUf(String siglaUf) {
        validarObrigatorio(
                siglaUf,
                "siglaUf"
        );

        String uf = valorNormalizado(siglaUf)
                .toUpperCase();

        validarPadrao(
                uf,
                UF_PATTERN,
                "A sigla da UF deve possuir exatamente dois caracteres."
        );

        return uf;
    }

    public static String somenteNumeros(
            String valor,
            String nomeParametro
    ) {
        validarObrigatorio(
                valor,
                nomeParametro
        );

        return valor.replaceAll("\\D", "");
    }

    public static String valorNormalizado(Object valor) {
        validarObrigatorio(
                valor,
                "valor"
        );

        return String.valueOf(valor)
                .trim()
                .replaceAll("\\s+", " ");
    }

    // -------------------------------------------------------------------------
    // Normalizações auxiliares
    // -------------------------------------------------------------------------

    public static String obterPaginaOuPadrao(Map<String, ?> filtros) {
        if (filtros == null) {
            return PAGINA_PADRAO;
        }

        Object pagina = filtros.get(PARAM_PAGINA);
        if (pagina == null) {
            return PAGINA_PADRAO;
        }

        String valorPagina = String.valueOf(pagina).trim();
        return valorPagina.isEmpty() ? PAGINA_PADRAO : valorPagina;
    }

    public static String normalizarLocalidadeParaConsulta(Object localidadeBruta) {
        if (localidadeBruta == null) {
            return null;
        }

        String localidade = String.valueOf(localidadeBruta).trim().replaceAll("\\s+", " ");
        if (localidade.isEmpty()) {
            return null;
        }

        String localidadeLower = localidade.toLowerCase(LOCALE_PT_BR);
        int indice = localidadeLower.lastIndexOf(TERMO_LOCALIDADE);
        if (indice >= 0) {
            String extraido = localidade.substring(indice + TERMO_LOCALIDADE.length()).trim();
            if (!extraido.isEmpty()) {
                localidade = extraido;
            }
        }

        return localidade;
    }

    public static String normalizarCepParaConsulta(Object cepBruto) {
        if (cepBruto == null) {
            return null;
        }

        String cep = String.valueOf(cepBruto).trim();
        if (cep.isEmpty()) {
            return null;
        }

        String cepLower = cep.toLowerCase(LOCALE_PT_BR);
        int indiceCep = cepLower.lastIndexOf(TERMO_CEP);
        if (indiceCep >= 0) {
            String extraido = cep.substring(indiceCep + TERMO_CEP.length()).trim();
            if (!extraido.isEmpty()) {
                cep = extraido;
            }
        }

        Matcher matcher = CEP_PATTERN.matcher(cep);
        return matcher.find() ? matcher.group() : null;
    }

    // -------------------------------------------------------------------------
    // Respostas de erro
    // -------------------------------------------------------------------------

    private static JsonNode criarRespostaErro(String mensagem) {
        ObjectNode erro = OBJECT_MAPPER.createObjectNode();

        erro.put("sucesso", false);
        erro.put(Constantes.ERRO, mensagem);

        return erro;
    }

    private static JsonNode criarRespostaErroHttp(
            int statusCode,
            String corpoResposta
    ) {
        ObjectNode erro = OBJECT_MAPPER.createObjectNode();

        erro.put("sucesso", false);
        erro.put(
                Constantes.ERRO,
                "Falha na consulta à API."
        );
        erro.put("statusHttp", statusCode);

        if (!corpoResposta.isBlank()) {
            try {
                erro.set(
                        "detalhes",
                        OBJECT_MAPPER.readTree(corpoResposta)
                );
            } catch (Exception e) {
                erro.put(
                        "detalhes",
                        limitarTexto(corpoResposta, 1_000)
                );
            }
        }

        return erro;
    }

    private static String obterMensagemSegura(Exception e) {
        if (e.getMessage() == null
                || e.getMessage().isBlank()) {
            return "Ocorreu uma falha inesperada durante a consulta.";
        }

        return e.getMessage();
    }

    // -------------------------------------------------------------------------
    // Métodos utilitários
    // -------------------------------------------------------------------------

    public static String encode(String valor) {
        return URLEncoder.encode(
                valor,
                StandardCharsets.UTF_8
        ).replace("+", "%20");
    }

    private static String removerBarraFinal(String valor) {
        String resultado = valor.trim();

        while (resultado.endsWith("/")) {
            resultado = resultado.substring(
                    0,
                    resultado.length() - 1
            );
        }

        return resultado;
    }

    private static String limitarTexto(
            String texto,
            int limite
    ) {
        if (texto.length() <= limite) {
            return texto;
        }

        return texto.substring(0, limite) + "...";
    }

    /**
     * Oculta CNPJ e CEP nos logs para reduzir a exposição
     * de dados na observabilidade da aplicação.
     */
    private static String ocultarParametrosSensiveis(String url) {
        return url.replaceAll(
                "(?i)(cnpj|cep)=([^&]+)",
                "$1=***"
        );
    }
}
