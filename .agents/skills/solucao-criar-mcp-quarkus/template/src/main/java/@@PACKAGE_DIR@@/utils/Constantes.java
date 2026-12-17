package @@BASE_PACKAGE@@.utils;



public final class Constantes {

    public static final String CPF = "cpf";
    public static final String CNPJ = "cnpj";
    public static final String MATRICULA = "matricula";
    public static final String BEARER = "Bearer ";
    public static final String INFO_APIKEY = "apikey";
    public static final String INFO_APPLICATION_JSON = "application/json";
    public static final String INFO_AUTHORIZATION = "Authorization";
    public static final String INFO_NO_AUTH = "No Auth ";
    public static final Integer INFO_DURATION = 515;
    public static final String INFO_CONTENT_TYPE = "Content-Type";
    public static final String INFO_CLASSE_METODO = "Nome da classe {} - Nome do método {} ";
    public static final String INFO_MENSAGEM_RESPONSE_BODY = "retorno_sso status={} body={} ";
    public static final String INFO_MENSAGEM_SUCESSO= "Operação realizada com sucesso.";
    public static final String INFO_MENSAGEM_INICIALIZADO_SERVICE_BUS = "✅ Service Bus Sender inicializado para fila {}";
    public static final String INFO_MENSAGEM_FINALIZADO_SERVICE_BUS = "✅ Service Bus Sender finalizado";
    public static final String INFO_MENSAGEM_METODO = "Execução com sucesso do metodo.";
    public static final String INFO_MENSAGEM_RESPONSE_SUCESSO = "Arquivo e dados enviado com sucesso.";
    public static final String INFO_MENSAGEM_CONEXAO_SUCESSO = "✅ Conexão realizada com sucesso código da situação {} ";
    public static final String INFO_MENSAGEM_SALVA_SUCESSO = "Erro salvando memória no SQL Server para id=";
    public static final String INFO_MENSAGEM_ENTENSAO_SUCESSO = "Extensão de arquivo não suportada: ";
    public static final String INFO_MENSAGEM_TOKEN_NULO = "JWT Nulo.";
    public static final String INFO_MENSAGEM_INICIALIZACAO = "{} inicializado com sucesso. MCP Client={}, MCP Server={}";
    public static final String INFO_MENSAGEM_CAMPO_VAZIO = "O campo está com o valor vazio.";
    public static final String INFO_MENSAGEM_RESPOSTA_API_SUCESSO = "Retorno com sucesso da execução da API {} ";
    public static final String INFO_MENSAGEM_CLASSE_INSTANCIADA = "Classe utilitária não deve ser instanciada.";
    public static final String ERRO_MENSAGEM_SUCESSO= "Não foi possível realizar a operação.";
    public static final String ERRO_MENSAGEM_CONFIG = "Config %s não definida";
    public static final String ERRO_MENSAGEM_ACCESS_TOKEN = "Error: access_token não encontrado no retorno do SSO.";
    public static final String ERRO_MENSAGEM_FALHA_GERAL = "Mensagem de erro {} ";
    public static final String ERRO_MENSAGEM_FALHA_THREAD = "Thread interrompida no método {} - {} ";
    public static final String ERRO = "Erro: ";
    public static final String SEM_AUTORIZACAO = "Acesso não autorizado.";
    public static final String ERRO_MENSAGEM_EXTRAIR_TOKEN = "FALHA AO EXTRAIR INFORMAÇÕES DO USUÁRIO DO TOKEN";
    public static final String ERRO_MENSAGEM_RECURSO_NAO_ENCONTRADO = "Recurso não encontrado: ";
    public static final String ERRO_MENSAGEM_TIPO_USUARIO = "Tipo de usuário não suportado";
    public static final String ERRO_MENSAGEM_PROBLEMA_JSON = "JSON de origem inválido ou vazio";
    public static final String ERRO_MENSAGEM_PROBLEMA_SERIALIZAR_JSON = "Erro ao serializar JSON";
    public static final String ERRO_MENSAGEM_PROBLEMA_ENVIO = "Erro ao enviar mensagem {}";
    public static final String ERRO_MENSAGEM_CPF = "CPF não encontrado.";
    public static final String ERRO_MENSAGEM_CNPJ = "Cnpj não encontrado.";
    public static final String ERRO_MENSAGEM_MATRICULA = "Matrícula não encontrado";
    public static final String ERRO_MENSAGEM_SERVICE_BUS_PRODUCER_RETRY = "Erro transitório detectado - considerar retry";
    public static final String ERRO_MENSAGEM_SERVICE_BUS_PRODUCER_VALIDA_PAYLOAD = "Payload não pode ser nulo ou vazio";
    public static final String ERRO_MENSAGEM_SERVICE_BUS_PRODUCER_TRATAR_GENERICO = "Erro genérico ao enviar mensagem | payloadSize={} erro={}";

    public static final Long ACAO_BLOQUEIO = 1L;
    public static final Long ACAO_DESBLOQUEIO = 2L;
    public static final Long ACAO_CANCELAMENTO = 3L;


    public static final String MATRICULA_MOCK = "C999999";
    public static final String FALHA_OBTER_USUARIO = "Falha ao obter usuário";
    public static final String FALHA_CARREGAR_PROJETO = "Falha ao carregar projeto";


    private Constantes() {
    }
}


