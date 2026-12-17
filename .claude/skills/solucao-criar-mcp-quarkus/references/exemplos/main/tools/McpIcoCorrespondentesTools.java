package br.gov.caixa.siico.mcp.tools;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkiverse.mcp.server.Tool;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.regex.Pattern;

import static br.gov.caixa.siico.mcp.utils.UtilTools.adicionarObrigatorio;
import static br.gov.caixa.siico.mcp.utils.UtilTools.adicionarPagina;
import static br.gov.caixa.siico.mcp.utils.UtilTools.encode;
import static br.gov.caixa.siico.mcp.utils.UtilTools.executarTool;
import static br.gov.caixa.siico.mcp.utils.UtilTools.normalizarUf;
import static br.gov.caixa.siico.mcp.utils.UtilTools.somenteNumeros;
import static br.gov.caixa.siico.mcp.utils.UtilTools.validarObrigatorio;
import static br.gov.caixa.siico.mcp.utils.UtilTools.validarPadrao;

@ApplicationScoped
public class McpIcoCorrespondentesTools {

    private static final String NOME_CLASSE =
            McpIcoCorrespondentesTools.class.getName();

    private static final String ENDPOINT_CORRESPONDENTES =
            "/informacoes-corporativas-publicas/v1/correspondentes";

    private static final String ENDPOINT_CONVENIO = "/convenio";

    private static final String PARAM_RAZAO_SOCIAL = "razao-social";
    private static final String PARAM_CNPJ = "cnpj";
    private static final String PARAM_SIGLA_UF = "sigla-uf";
    private static final String PARAM_LOCALIDADE = "localidade";
    private static final String PARAM_CEP = "cep";
    private static final String PARAM_NOME_FANTASIA = "nome-fantasia";
    private static final String PARAM_BAIRRO = "bairro";
    private static final String PARAM_LOGRADOURO = "logradouro";
    private static final String PARAM_TIPO_CONVENIO = "tipo-convenio";
    private static final String PARAM_LIMITE = "limite";

    private static final String CAMPO_NOME_FANTASIA = "nomeFantasia";

    private static final String LIMITE_CONVENIO = "100";

    private static final Pattern CNPJ_PATTERN =
            Pattern.compile("\\d{14}");

    private static final Pattern CEP_PATTERN =
            Pattern.compile("\\d{8}");

    private static final Pattern CODIGO_PATTERN =
            Pattern.compile("[A-Za-z0-9._-]+");

    @ConfigProperty(name = "url.apim")
    String urlApim;

    @ConfigProperty(name = "api.key.acx")
    String apiKeyAcx;

    // -------------------------------------------------------------------------
    // 1. Consulta por código
    // Não utiliza paginação
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondente-por-codigo",
            title = "Consulta correspondente por código",
            description = """
                    Consulta um correspondente pelo código identificador.

                    Utilize esta ferramenta quando a solicitação mencionar
                    explicitamente CORRESPONDENTE ou CORRESPONDENTES e informar
                    o código do correspondente.

                    Exemplo:
                    - "Consulte o correspondente de código 123456."

                    @Args:
                        codigo: Código identificador do correspondente.

                    @Returns:
                        Dados do correspondente associado ao código informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondente por código",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentePorCodigo(String codigo) {
        String codigoNormalizado = codigo == null ? "" : codigo.trim();

        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentePorCodigo",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES + "/" + encode(codigoNormalizado),
                parametros -> {
                    validarObrigatorio(codigo, "codigo");

                    validarPadrao(
                            codigoNormalizado,
                            CODIGO_PATTERN,
                            "O código contém caracteres inválidos."
                    );
                }
        );
    }

    // -------------------------------------------------------------------------
    // 2. Consulta por razão social
    // Não utiliza paginação
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-razao-social",
            title = "Consulta correspondentes por razão social",
            description = """
                    Consulta correspondentes pela razão social.

                    Utilize esta ferramenta quando a solicitação mencionar
                    explicitamente CORRESPONDENTE ou CORRESPONDENTES e informar
                    a razão social.

                    Exemplo:
                    - "Consulte o correspondente com razão social Empresa Exemplo Ltda."

                    @Args:
                        razaoSocial: Razão social do correspondente.

                    @Returns:
                        Correspondentes associados à razão social informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por razão social",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorRazaoSocial(
            String razaoSocial
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorRazaoSocial",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> adicionarObrigatorio(
                        parametros,
                        PARAM_RAZAO_SOCIAL,
                        razaoSocial,
                        "razaoSocial"
                )
        );
    }

    // -------------------------------------------------------------------------
    // 3. Consulta por CNPJ
    // Não utiliza paginação
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-cnpj",
            title = "Consulta correspondentes por CNPJ",
            description = """
                    Consulta correspondentes pelo CNPJ.

                    O CNPJ deve possuir exatamente 14 dígitos, podendo ser
                    informado com ou sem formatação.

                    Exemplo:
                    - "Consulte o correspondente com CNPJ 12345678000190."

                    @Args:
                        cnpj: CNPJ do correspondente.

                    @Returns:
                        Correspondentes associados ao CNPJ informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por CNPJ",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorCnpj(String cnpj) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorCnpj",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    String cnpjNormalizado = somenteNumeros(
                            cnpj,
                            "cnpj"
                    );

                    validarPadrao(
                            cnpjNormalizado,
                            CNPJ_PATTERN,
                            "O CNPJ deve possuir exatamente 14 dígitos."
                    );

                    parametros.put(
                            PARAM_CNPJ,
                            cnpjNormalizado
                    );
                }
        );
    }

    // -------------------------------------------------------------------------
    // 4. Consulta por UF
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf",
            title = "Consulta correspondentes por UF",
            description = """
                    Consulta correspondentes por Unidade da Federação.

                    Exemplo:
                    - "Liste os correspondentes no DF."
                    - "Liste os correspondentes no DF na página 3."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes da UF informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por UF",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUf(
            String siglaUf,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUf",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 5. Consulta por localidade
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-localidade",
            title = "Consulta correspondentes por localidade",
            description = """
                    Consulta correspondentes por localidade ou município.

                    Exemplo:
                    - "Liste os correspondentes em Brasília."

                    @Args:
                        localidade: Nome da cidade ou localidade.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes da localidade informada.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por localidade",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorLocalidade(
            String localidade,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorLocalidade",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 6. Consulta por CEP
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-cep",
            title = "Consulta correspondentes por CEP",
            description = """
                    Consulta correspondentes pelo CEP.

                    O CEP deve possuir exatamente oito dígitos, podendo ser
                    informado com ou sem formatação.

                    Exemplo:
                    - "Consulte os correspondentes do CEP 70040902."

                    @Args:
                        cep: CEP com oito dígitos.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes associados ao CEP.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por CEP",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorCep(
            String cep,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorCep",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    String cepNormalizado = somenteNumeros(
                            cep,
                            "cep"
                    );

                    validarPadrao(
                            cepNormalizado,
                            CEP_PATTERN,
                            "O CEP deve possuir exatamente 8 dígitos."
                    );

                    parametros.put(
                            PARAM_CEP,
                            cepNormalizado
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 7. Consulta por UF, localidade e nome fantasia
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf-localidade-nome-fantasia",
            title = "Consulta por UF, localidade e nome fantasia",
            description = """
                    Consulta correspondentes combinando UF, localidade
                    e nome fantasia.

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        localidade: Nome da cidade ou localidade.
                        nomeFantasia: Nome fantasia do correspondente.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes compatíveis com os filtros.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por UF, localidade e nome fantasia",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUfLocalidadeNomeFantasia(
            String siglaUf,
            String localidade,
            String nomeFantasia,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUfLocalidadeNomeFantasia",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_NOME_FANTASIA,
                            nomeFantasia,
                            CAMPO_NOME_FANTASIA
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 8. Consulta por UF, localidade e logradouro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf-localidade-logradouro",
            title = "Consulta por UF, localidade e logradouro",
            description = """
                    Consulta correspondentes combinando UF, localidade
                    e logradouro.

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        localidade: Nome da cidade ou localidade.
                        logradouro: Nome do logradouro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes compatíveis com os filtros.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por UF, localidade e logradouro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUfLocalidadeLogradouro(
            String siglaUf,
            String localidade,
            String logradouro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUfLocalidadeLogradouro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOGRADOURO,
                            logradouro,
                            PARAM_LOGRADOURO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 9. Consulta por UF, localidade, logradouro e nome fantasia
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf-localidade-logradouro-nome-fantasia",
            title = "Consulta por UF, localidade, logradouro e nome fantasia",
            description = """
                    Consulta correspondentes combinando UF, localidade,
                    logradouro e nome fantasia.

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        localidade: Nome da cidade ou localidade.
                        logradouro: Nome do logradouro.
                        nomeFantasia: Nome fantasia do correspondente.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes compatíveis com os filtros.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por endereço e nome fantasia",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia(
            String siglaUf,
            String localidade,
            String logradouro,
            String nomeFantasia,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUfLocalidadeLogradouroNomeFantasia",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOGRADOURO,
                            logradouro,
                            PARAM_LOGRADOURO
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_NOME_FANTASIA,
                            nomeFantasia,
                            CAMPO_NOME_FANTASIA
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 10. Consulta por bairro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-bairro",
            title = "Consulta correspondentes por bairro",
            description = """
                    Consulta correspondentes por bairro.

                    Exemplo:
                    - "Liste os correspondentes do bairro Copacabana."

                    @Args:
                        bairro: Nome do bairro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes do bairro informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por bairro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorBairro(
            String bairro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorBairro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    adicionarObrigatorio(
                            parametros,
                            PARAM_BAIRRO,
                            bairro,
                            PARAM_BAIRRO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 11. Consulta por logradouro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-logradouro",
            title = "Consulta correspondentes por logradouro",
            description = """
                    Consulta correspondentes por logradouro.

                    Exemplo:
                    - "Liste os correspondentes da Avenida Paulista."

                    @Args:
                        logradouro: Nome do logradouro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes do logradouro informado.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por logradouro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorLogradouro(
            String logradouro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorLogradouro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOGRADOURO,
                            logradouro,
                            PARAM_LOGRADOURO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 12. Consulta por UF e localidade
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf-localidade",
            title = "Consulta correspondentes por UF e localidade",
            description = """
                    Consulta correspondentes combinando UF e localidade.

                    Exemplo:
                    - "Liste os correspondentes no DF, em Brasília."

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        localidade: Nome da cidade ou localidade.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes da UF e localidade informadas.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por UF e localidade",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUfLocalidade(
            String siglaUf,
            String localidade,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUfLocalidade",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 13. Consulta por nome fantasia
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-nome-fantasia",
            title = "Consulta correspondentes por nome fantasia",
            description = """
                    Consulta correspondentes pelo nome fantasia.

                    Exemplo:
                    - "Localize correspondentes com nome fantasia Caixa Aqui."

                    @Args:
                        nomeFantasia: Nome fantasia do correspondente.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes associados ao nome fantasia.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por nome fantasia",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorNomeFantasia(
            String nomeFantasia,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorNomeFantasia",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    adicionarObrigatorio(
                            parametros,
                            PARAM_NOME_FANTASIA,
                            nomeFantasia,
                            CAMPO_NOME_FANTASIA
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 14. Consulta por UF e bairro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf-bairro",
            title = "Consulta correspondentes por UF e bairro",
            description = """
                    Consulta correspondentes combinando UF e bairro.

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        bairro: Nome do bairro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes da UF e bairro informados.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por UF e bairro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUfBairro(
            String siglaUf,
            String bairro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUfBairro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_BAIRRO,
                            bairro,
                            PARAM_BAIRRO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 15. Consulta por UF, localidade e bairro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf-localidade-bairro",
            title = "Consulta correspondentes por UF, localidade e bairro",
            description = """
                    Consulta correspondentes combinando UF, localidade
                    e bairro.

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        localidade: Nome da cidade ou localidade.
                        bairro: Nome do bairro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes compatíveis com os filtros.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por UF, localidade e bairro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUfLocalidadeBairro(
            String siglaUf,
            String localidade,
            String bairro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUfLocalidadeBairro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_BAIRRO,
                            bairro,
                            PARAM_BAIRRO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 16. Consulta por UF, localidade, bairro e logradouro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-uf-localidade-bairro-logradouro",
            title = "Consulta por UF, localidade, bairro e logradouro",
            description = """
                    Consulta correspondentes combinando UF, localidade,
                    bairro e logradouro.

                    @Args:
                        siglaUf: Sigla da Unidade da Federação.
                        localidade: Nome da cidade ou localidade.
                        bairro: Nome do bairro.
                        logradouro: Nome do logradouro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes compatíveis com os filtros.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta detalhada por endereço",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorUfLocalidadeBairroLogradouro(
            String siglaUf,
            String localidade,
            String bairro,
            String logradouro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorUfLocalidadeBairroLogradouro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    parametros.put(
                            PARAM_SIGLA_UF,
                            normalizarUf(siglaUf)
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_BAIRRO,
                            bairro,
                            PARAM_BAIRRO
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOGRADOURO,
                            logradouro,
                            PARAM_LOGRADOURO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 17. Consulta por bairro e logradouro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-bairro-logradouro",
            title = "Consulta correspondentes por bairro e logradouro",
            description = """
                    Consulta correspondentes combinando bairro e logradouro.

                    @Args:
                        bairro: Nome do bairro.
                        logradouro: Nome do logradouro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes compatíveis com os filtros.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por bairro e logradouro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorBairroLogradouro(
            String bairro,
            String logradouro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorBairroLogradouro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    adicionarObrigatorio(
                            parametros,
                            PARAM_BAIRRO,
                            bairro,
                            PARAM_BAIRRO
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOGRADOURO,
                            logradouro,
                            PARAM_LOGRADOURO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 18. Consulta por localidade, bairro e logradouro
    // pagina padrão = 1
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-localidade-bairro-logradouro",
            title = "Consulta por localidade, bairro e logradouro",
            description = """
                    Consulta correspondentes combinando localidade, bairro
                    e logradouro.

                    @Args:
                        localidade: Nome da cidade ou localidade.
                        bairro: Nome do bairro.
                        logradouro: Nome do logradouro.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes compatíveis com os filtros.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta por localidade, bairro e logradouro",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorLocalidadeBairroLogradouro(
            String localidade,
            String bairro,
            String logradouro,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorLocalidadeBairroLogradouro",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES,
                parametros -> {
                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOCALIDADE,
                            localidade,
                            PARAM_LOCALIDADE
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_BAIRRO,
                            bairro,
                            PARAM_BAIRRO
                    );

                    adicionarObrigatorio(
                            parametros,
                            PARAM_LOGRADOURO,
                            logradouro,
                            PARAM_LOGRADOURO
                    );

                    adicionarPagina(parametros, pagina);
                }
        );
    }

    // -------------------------------------------------------------------------
    // 19. Consulta por tipo de convênio
    // pagina padrão = 1
    // limite fixo = 100
    // -------------------------------------------------------------------------

    @Tool(
            name = "consulta-correspondentes-por-convenio",
            title = "Consulta correspondentes por tipo de convênio",
            description = """
                    Consulta correspondentes pelo tipo de convênio.

                    O tipo do convênio deve possuir o valor 1 ou 2.
                    O limite é fixado em 100 registros por página.

                    @Args:
                        tipoConvenio: Tipo do convênio. Valores permitidos: 1 ou 2.
                        pagina: Número da página. Parâmetro opcional.
                                Quando não informado, será utilizada a página 1.

                    @Returns:
                        Página de correspondentes associados ao tipo de convênio.
                    """,
            annotations = @Tool.Annotations(
                    title = "Consulta correspondentes por convênio",
                    readOnlyHint = true,
                    destructiveHint = false
            )
    )
    public JsonNode consultaCorrespondentesPorConvenio(
            Integer tipoConvenio,
            String pagina
    ) {
        return executarTool(
                NOME_CLASSE,
                "consultaCorrespondentesPorConvenio",
                urlApim,
                apiKeyAcx,
                ENDPOINT_CORRESPONDENTES + ENDPOINT_CONVENIO,
                parametros -> {
                    if (tipoConvenio == null) {
                        throw new IllegalArgumentException(
                                "O parâmetro 'tipoConvenio' é obrigatório."
                        );
                    }

                    if (tipoConvenio != 1 && tipoConvenio != 2) {
                        throw new IllegalArgumentException(
                                "O tipoConvenio deve possuir o valor 1 ou 2."
                        );
                    }

                    parametros.put(
                            PARAM_TIPO_CONVENIO,
                            String.valueOf(tipoConvenio)
                    );

                    adicionarPagina(parametros, pagina);

                    parametros.put(
                            PARAM_LIMITE,
                            LIMITE_CONVENIO
                    );
                }
        );
    }
}