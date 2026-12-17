package br.gov.caixa.siico.mcp.tools;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkiverse.mcp.server.Tool;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Map;
import java.util.regex.Pattern;

import static br.gov.caixa.siico.mcp.utils.UtilTools.adicionarObrigatorio;
import static br.gov.caixa.siico.mcp.utils.UtilTools.adicionarPagina;
import static br.gov.caixa.siico.mcp.utils.UtilTools.encode;
import static br.gov.caixa.siico.mcp.utils.UtilTools.executarTool;
import static br.gov.caixa.siico.mcp.utils.UtilTools.normalizarUf;
import static br.gov.caixa.siico.mcp.utils.UtilTools.somenteNumeros;
import static br.gov.caixa.siico.mcp.utils.UtilTools.validarObrigatorio;
import static br.gov.caixa.siico.mcp.utils.UtilTools.validarPadrao;
import static br.gov.caixa.siico.mcp.utils.UtilTools.valorNormalizado;

@ApplicationScoped
public class McpIcoUnidadesTools {

    private static final String NOME_CLASSE =
            McpIcoUnidadesTools.class.getName();

    static final String ENDPOINT_UNIDADES_V1 =
            "/informacoes-corporativas-publicas/v1/unidades";

    static final String ENDPOINT_UNIDADES_V2 =
            "/informacoes-corporativas-publicas/v2/unidades";

    private static final String ENDPOINT_CORRESPONDENTES = "/correspondentes";
    private static final String ENDPOINT_VINCULOS = "/vinculos/";
    private static final String ENDPOINT_AGENCIAS_CEP = "/agenciascep/";

    private static final String PARAM_SIGLA = "sigla";
    private static final String CAMPO_CODIGO_TIPO_UNIDADE = "codigoTipoUnidade";
    private static final String CAMPO_CODIGO_LOCALIDADE = "codigoLocalidade";
    private static final String PARAM_SIGLA_UF = "sigla-uf";
    private static final String PARAM_NOME = "nome";
    private static final String PARAM_NUMERO_NATURAL = "numero-natural";
    private static final String PARAM_CODIGO_TIPO_UNIDADE = "codigo-tipo-unidade";
    private static final String PARAM_SIGLA_TIPO_UNIDADE = "sigla-tipo-unidade";
    private static final String PARAM_CODIGO_LOCALIDADE = "codigo-localidade";
    private static final String PARAM_CODIGO_BAIRRO = "codigo-bairro";
    private static final String PARAM_LOCALIDADE = "localidade";
    private static final String PARAM_POSSUI_PENHOR = "possui-penhor";
    private static final String PARAM_DDD = "ddd";
    private static final String PARAM_NUMERO_TELEFONE = "numero-telefone";
    private static final String PARAM_LIMITE = "limite";

    private static final String LIMITE_V2 = "150";

    private static final Pattern CODIGO_PATTERN =
            Pattern.compile("[A-Za-z0-9._-]+");

    private static final Pattern NUMERO_PATTERN =
            Pattern.compile("\\d+");

    private static final Pattern CEP_PATTERN =
            Pattern.compile("\\d{8}");

    private static final Pattern DDD_PATTERN =
            Pattern.compile("\\d{2,3}");

    private static final Pattern TELEFONE_PATTERN =
            Pattern.compile("\\d{7,9}");

    private static final Pattern PENHOR_PATTERN =
            Pattern.compile("[SN]");

    @ConfigProperty(name = "url.apim")
    String urlApim;

    @ConfigProperty(name = "api.key.acx")
    String apiKeyAcx;

    // -------------------------------------------------------------------------
    // 1. Correspondentes vinculados à unidade (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-da-unidade",
            title = "Consulta correspondentes vinculados a uma unidade",
            description = """
                    Consulta os correspondentes vinculados a uma unidade CAIXA
                    a partir do código da unidade.

                    Exemplo:
                    - "Quais correspondentes estão vinculados à unidade 1234?"

                    @Args:
                        codigoUnidade: Código da unidade.

                    @Returns:
                        Correspondentes vinculados à unidade informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes vinculados a uma unidade",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesDaUnidade(String codigoUnidade) {
        String codigo = normalizarCodigo(codigoUnidade);

        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesDaUnidade",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1 + "/" + encode(codigo)
                        + ENDPOINT_CORRESPONDENTES,
                parametros -> validarCodigo(codigoUnidade, codigo, "codigoUnidade")
        );
    }

    // -------------------------------------------------------------------------
    // 2. Unidade por sigla (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidade-por-sigla",
            title = "Consulta unidade por sigla",
            description = """
                    Consulta unidades CAIXA pela sigla da unidade.

                    Exemplo:
                    - "Consulte a unidade de sigla GEPES."

                    @Args:
                        sigla: Sigla da unidade.

                    @Returns:
                        Unidades associadas à sigla informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidade por sigla",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadePorSigla(String sigla) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadePorSigla",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> adicionarObrigatorio(
                        parametros,
                        PARAM_SIGLA,
                        sigla,
                        PARAM_SIGLA
                )
        );
    }

    // -------------------------------------------------------------------------
    // 3. Unidades por UF e nome (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-uf-e-nome",
            title = "Consulta unidades por UF e nome",
            description = """
                    Consulta unidades CAIXA pela UF e pelo nome da unidade.

                    Exemplo:
                    - "Consulte a unidade Asa Sul no DF."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        nome: Nome da unidade.

                    @Returns:
                        Unidades da UF que correspondem ao nome informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por UF e nome",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorUfENome(String siglaUf, String nome) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorUfENome",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarObrigatorio(parametros, PARAM_NOME, nome, "nome");
                }
        );
    }

    // -------------------------------------------------------------------------
    // 4. Unidade por número natural (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidade-por-numero-natural",
            title = "Consulta unidade por número natural",
            description = """
                    Consulta unidades CAIXA pelo número natural (versão 1 da API).

                    Exemplo:
                    - "Consulte a unidade de número natural 12345."

                    @Args:
                        numeroNatural: Número natural da unidade.

                    @Returns:
                        Dados da unidade associada ao número natural.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidade por número natural",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadePorNumeroNatural(String numeroNatural) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadePorNumeroNatural",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> adicionarNumerico(
                        parametros,
                        PARAM_NUMERO_NATURAL,
                        numeroNatural,
                        "numeroNatural"
                )
        );
    }

    // -------------------------------------------------------------------------
    // 5. Vínculos da unidade (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-vinculos-da-unidade",
            title = "Consulta vínculos de uma unidade",
            description = """
                    Consulta os vínculos (unidades vinculadas/subordinação)
                    de uma unidade CAIXA a partir do código da unidade.

                    Exemplo:
                    - "Quais são os vínculos da unidade 1234?"

                    @Args:
                        codigoUnidade: Código da unidade.

                    @Returns:
                        Vínculos da unidade informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta vínculos de uma unidade",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaVinculosDaUnidade(String codigoUnidade) {
        String codigo = normalizarCodigo(codigoUnidade);

        return executarTool(
                NOME_CLASSE,
                "consultaVinculosDaUnidade",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1 + "/" + encode(codigo)
                        + ENDPOINT_VINCULOS,
                parametros -> validarCodigo(codigoUnidade, codigo, "codigoUnidade")
        );
    }

    // -------------------------------------------------------------------------
    // 6. Unidades por UF e tipo de unidade (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-uf-e-tipo",
            title = "Consulta unidades por UF e tipo de unidade",
            description = """
                    Consulta unidades CAIXA pela UF e pelo código do tipo de
                    unidade (versão 1 da API).

                    Exemplo:
                    - "Liste as unidades do tipo 1 em SP."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        codigoTipoUnidade: Código do tipo de unidade.

                    @Returns:
                        Unidades da UF do tipo informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por UF e tipo de unidade",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorUfETipo(
            String siglaUf,
            String codigoTipoUnidade
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorUfETipo",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarNumerico(parametros, PARAM_CODIGO_TIPO_UNIDADE,
                            codigoTipoUnidade, CAMPO_CODIGO_TIPO_UNIDADE);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 7. Unidades por UF e localidade (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-uf-e-codigo-localidade",
            title = "Consulta unidades por UF e código de localidade",
            description = """
                    Consulta unidades CAIXA pela UF e pelo código da localidade.

                    Exemplo:
                    - "Liste as unidades da localidade 9701 no DF."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        codigoLocalidade: Código da localidade.

                    @Returns:
                        Unidades da localidade informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por UF e código de localidade",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorUfELocalidade(
            String siglaUf,
            String codigoLocalidade
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorUfELocalidade",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarNumerico(parametros, PARAM_CODIGO_LOCALIDADE,
                            codigoLocalidade, CAMPO_CODIGO_LOCALIDADE);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 8. Unidades por UF, localidade e bairro (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-uf-localidade-e-bairro",
            title = "Consulta unidades por UF, localidade e bairro",
            description = """
                    Consulta unidades CAIXA pela UF, código da localidade e
                    código do bairro.

                    Exemplo:
                    - "Liste as unidades do bairro 10 da localidade 9701 no DF."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        codigoLocalidade: Código da localidade.
                        codigoBairro: Código do bairro.

                    @Returns:
                        Unidades do bairro informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por UF, localidade e bairro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorUfLocalidadeEBairro(
            String siglaUf,
            String codigoLocalidade,
            String codigoBairro
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorUfLocalidadeEBairro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarNumerico(parametros, PARAM_CODIGO_LOCALIDADE,
                            codigoLocalidade, CAMPO_CODIGO_LOCALIDADE);
                    adicionarNumerico(parametros, PARAM_CODIGO_BAIRRO,
                            codigoBairro, "codigoBairro");
                }
        );
    }

    // -------------------------------------------------------------------------
    // 9. Unidades por UF, localidade e tipo (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-uf-localidade-e-tipo",
            title = "Consulta unidades por UF, localidade e tipo",
            description = """
                    Consulta unidades CAIXA pela UF, código da localidade e
                    código do tipo de unidade.

                    Exemplo:
                    - "Liste as agências (tipo 1) da localidade 9701 no DF."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        codigoLocalidade: Código da localidade.
                        codigoTipoUnidade: Código do tipo de unidade.

                    @Returns:
                        Unidades da localidade do tipo informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por UF, localidade e tipo",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorUfLocalidadeETipo(
            String siglaUf,
            String codigoLocalidade,
            String codigoTipoUnidade
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorUfLocalidadeETipo",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarNumerico(parametros, PARAM_CODIGO_LOCALIDADE,
                            codigoLocalidade, CAMPO_CODIGO_LOCALIDADE);
                    adicionarNumerico(parametros, PARAM_CODIGO_TIPO_UNIDADE,
                            codigoTipoUnidade, CAMPO_CODIGO_TIPO_UNIDADE);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 10. Unidades por UF, localidade, bairro e tipo (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-uf-localidade-bairro-e-tipo",
            title = "Consulta unidades por UF, localidade, bairro e tipo",
            description = """
                    Consulta unidades CAIXA pela UF, código da localidade,
                    código do bairro e código do tipo de unidade.

                    Exemplo:
                    - "Liste as agências (tipo 1) do bairro 10 da localidade 9701 no DF."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        codigoLocalidade: Código da localidade.
                        codigoBairro: Código do bairro.
                        codigoTipoUnidade: Código do tipo de unidade.

                    @Returns:
                        Unidades do bairro do tipo informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por UF, localidade, bairro e tipo",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorUfLocalidadeBairroETipo(
            String siglaUf,
            String codigoLocalidade,
            String codigoBairro,
            String codigoTipoUnidade
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorUfLocalidadeBairroETipo",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarNumerico(parametros, PARAM_CODIGO_LOCALIDADE,
                            codigoLocalidade, CAMPO_CODIGO_LOCALIDADE);
                    adicionarNumerico(parametros, PARAM_CODIGO_BAIRRO,
                            codigoBairro, "codigoBairro");
                    adicionarNumerico(parametros, PARAM_CODIGO_TIPO_UNIDADE,
                            codigoTipoUnidade, CAMPO_CODIGO_TIPO_UNIDADE);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 11. Unidades por UF, nome da localidade e penhor (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-com-penhor-por-localidade",
            title = "Consulta unidades por localidade e penhor",
            description = """
                    Consulta unidades CAIXA pela UF e nome da localidade,
                    filtrando se a unidade possui ou não serviço de penhor.

                    Exemplo:
                    - "Quais agências de Brasília/DF possuem penhor?"

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        localidade: Nome da localidade (cidade).
                        possuiPenhor: S para unidades com penhor, N para sem penhor.

                    @Returns:
                        Unidades da localidade conforme o filtro de penhor.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por localidade e penhor",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesComPenhorPorLocalidade(
            String siglaUf,
            String localidade,
            String possuiPenhor
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesComPenhorPorLocalidade",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarObrigatorio(parametros, PARAM_LOCALIDADE,
                            localidade, PARAM_LOCALIDADE);

                    validarObrigatorio(possuiPenhor, "possuiPenhor");
                    String penhor = valorNormalizado(possuiPenhor).toUpperCase();
                    validarPadrao(penhor, PENHOR_PATTERN,
                            "O parâmetro 'possuiPenhor' deve ser S ou N.");
                    parametros.put(PARAM_POSSUI_PENHOR, penhor);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 12. Agências por CEP (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-agencias-por-cep",
            title = "Consulta agências por CEP",
            description = """
                    Consulta agências CAIXA próximas a um CEP.

                    O CEP pode ser informado no formato NNNNN-NNN ou NNNNNNNN.

                    Exemplo:
                    - "Quais agências atendem o CEP 70040-010?"

                    @Args:
                        cep: CEP de referência.

                    @Returns:
                        Agências associadas ao CEP informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta agências por CEP",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaAgenciasPorCep(String cep) {
        String cepNormalizado = cep == null ? "" : cep.replaceAll("\\D", "");

        return executarTool(
                NOME_CLASSE,
                "consultaAgenciasPorCep",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1 + ENDPOINT_AGENCIAS_CEP
                        + encode(cepNormalizado),
                parametros -> {
                    validarObrigatorio(cep, "cep");
                    validarPadrao(cepNormalizado, CEP_PATTERN,
                            "O CEP deve possuir exatamente 8 dígitos.");
                }
        );
    }

    // -------------------------------------------------------------------------
    // 13. Unidades por telefone (v1)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-telefone",
            title = "Consulta unidades por telefone",
            description = """
                    Consulta unidades CAIXA pelo DDD e número de telefone.
                    O DDD pode ter 2 ou 3 dígitos e o telefone pode ser
                    informado com ou sem hífen (NNNNNNN ou NNNN-NNNN).

                    Exemplo:
                    - "Qual unidade possui o telefone (61) 3206-1234?"

                    @Args:
                        ddd: DDD do telefone.
                        numeroTelefone: Número do telefone.

                    @Returns:
                        Unidades associadas ao telefone informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por telefone",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorTelefone(
            String ddd,
            String numeroTelefone
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorTelefone",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V1,
                parametros -> {
                    String dddNormalizado = somenteNumeros(ddd, "ddd");
                    validarPadrao(dddNormalizado, DDD_PATTERN,
                            "O DDD deve possuir 2 ou 3 dígitos.");

                    String telefone = somenteNumeros(numeroTelefone, "numeroTelefone");
                    validarPadrao(telefone, TELEFONE_PATTERN,
                            "O número de telefone deve possuir de 7 a 9 dígitos.");

                    parametros.put(PARAM_DDD, dddNormalizado);
                    parametros.put(PARAM_NUMERO_TELEFONE, telefone);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 14. Unidades por UF e tipo (v2)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-uf-e-tipo-v2",
            title = "Consulta unidades por UF e tipo de unidade (v2)",
            description = """
                    Consulta unidades CAIXA pela UF e pelo código do tipo de
                    unidade utilizando a versão 2 da API.

                    Exemplo:
                    - "Liste as unidades do tipo 1 em MG (v2)."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        codigoTipoUnidade: Código do tipo de unidade.

                    @Returns:
                        Unidades da UF do tipo informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por UF e tipo de unidade (v2)",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorUfETipoV2(
            String siglaUf,
            String codigoTipoUnidade
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorUfETipoV2",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V2,
                parametros -> {
                    parametros.put(PARAM_SIGLA_UF, normalizarUf(siglaUf));
                    adicionarNumerico(parametros, PARAM_CODIGO_TIPO_UNIDADE,
                            codigoTipoUnidade, CAMPO_CODIGO_TIPO_UNIDADE);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 15. Unidades por código do tipo, paginado (v2)
    // limite = 150, pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-codigo-tipo-paginado",
            title = "Consulta unidades por código do tipo (paginado)",
            description = """
                    Consulta unidades CAIXA em âmbito nacional pelo código do
                    tipo de unidade, com paginação de 150 registros por página.

                    Exemplo:
                    - "Liste as unidades do tipo 1."
                    - "Liste as unidades do tipo 1 na página 2."

                    @Args:
                        codigoTipoUnidade: Código do tipo de unidade.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de unidades do tipo informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por código do tipo (paginado)",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorCodigoTipoPaginado(
            String codigoTipoUnidade,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorCodigoTipoPaginado",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V2,
                parametros -> {
                    parametros.put(PARAM_LIMITE, LIMITE_V2);
                    adicionarPagina(parametros, pagina);
                    adicionarNumerico(parametros, PARAM_CODIGO_TIPO_UNIDADE,
                            codigoTipoUnidade, CAMPO_CODIGO_TIPO_UNIDADE);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 16. Unidades por sigla do tipo, paginado (v2)
    // limite = 150, pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidades-por-sigla-tipo-paginado",
            title = "Consulta unidades por sigla do tipo (paginado)",
            description = """
                    Consulta unidades CAIXA em âmbito nacional pela sigla do
                    tipo de unidade (ex.: AG, PA, SR), com paginação de 150
                    registros por página.

                    Exemplo:
                    - "Liste as unidades do tipo AG."
                    - "Liste as unidades do tipo AG na página 3."

                    @Args:
                        siglaTipoUnidade: Sigla do tipo de unidade.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de unidades do tipo informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidades por sigla do tipo (paginado)",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadesPorSiglaTipoPaginado(
            String siglaTipoUnidade,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadesPorSiglaTipoPaginado",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V2,
                parametros -> {
                    parametros.put(PARAM_LIMITE, LIMITE_V2);
                    adicionarPagina(parametros, pagina);

                    validarObrigatorio(siglaTipoUnidade, "siglaTipoUnidade");
                    String sigla = valorNormalizado(siglaTipoUnidade).toUpperCase();
                    validarPadrao(sigla, CODIGO_PATTERN,
                            "A sigla do tipo de unidade contém caracteres inválidos.");
                    parametros.put(PARAM_SIGLA_TIPO_UNIDADE, sigla);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 17. Unidade por número natural (v2)
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-unidade-por-numero-natural-v2",
            title = "Consulta unidade por número natural (v2)",
            description = """
                    Consulta unidades CAIXA pelo número natural utilizando a
                    versão 2 da API.

                    Exemplo:
                    - "Consulte a unidade de número natural 12345 (v2)."

                    @Args:
                        numeroNatural: Número natural da unidade.

                    @Returns:
                        Dados da unidade associada ao número natural.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta unidade por número natural (v2)",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaUnidadePorNumeroNaturalV2(String numeroNatural) {
        return executarTool(
                NOME_CLASSE,
                "consultaUnidadePorNumeroNaturalV2",
                urlApim,
                apiKeyAcx,
                ENDPOINT_UNIDADES_V2,
                parametros -> adicionarNumerico(
                        parametros,
                        PARAM_NUMERO_NATURAL,
                        numeroNatural,
                        "numeroNatural"
                )
        );
    }

    // -------------------------------------------------------------------------
    // Auxiliares
    // -------------------------------------------------------------------------

    private static String normalizarCodigo(String codigo) {
        return codigo == null ? "" : codigo.trim();
    }

    private static void validarCodigo(
            String codigoOriginal,
            String codigoNormalizado,
            String nomeArgumento
    ) {
        validarObrigatorio(codigoOriginal, nomeArgumento);
        validarPadrao(
                codigoNormalizado,
                CODIGO_PATTERN,
                "O parâmetro '" + nomeArgumento + "' contém caracteres inválidos."
        );
    }

    private static void adicionarNumerico(
            Map<String, String> parametros,
            String nomeParametroApi,
            String valor,
            String nomeArgumento
    ) {
        validarObrigatorio(valor, nomeArgumento);
        String valorNormalizado = valorNormalizado(valor);
        validarPadrao(
                valorNormalizado,
                NUMERO_PATTERN,
                "O parâmetro '" + nomeArgumento + "' deve ser numérico."
        );
        parametros.put(nomeParametroApi, valorNormalizado);
    }
}
