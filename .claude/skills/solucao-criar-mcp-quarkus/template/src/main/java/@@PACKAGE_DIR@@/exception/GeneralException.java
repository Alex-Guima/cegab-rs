package @@BASE_PACKAGE@@.exception;

import @@BASE_PACKAGE@@.enums.RespostaEnum;
import jakarta.ws.rs.core.Response;

@lombok.Getter
@lombok.Setter
public class GeneralException extends RuntimeException {

    private static final long serialVersionUID = -717552789195978113L;

    public static final GeneralException RESPONSE_CODE_NO_ENTITY_FOUND = new GeneralException(RespostaEnum.ENTIDADE_NAO_ENCONTRADA, Response.Status.NOT_FOUND);
    public static final GeneralException RESPONSE_CODE_ERROR_FAIL = new GeneralException(RespostaEnum.FALHA_GERAL, Response.Status.INTERNAL_SERVER_ERROR);
    public static final GeneralException RESPONSE_CODE_ERROR_FILEIO_FAIL = new GeneralException(RespostaEnum.FALHA_BD, Response.Status.INTERNAL_SERVER_ERROR);
    public static final GeneralException RESPONSE_CODE_ERROR_DATABASE_FAIL = new GeneralException(RespostaEnum.FALHA_ACESSAR_BD, Response.Status.INTERNAL_SERVER_ERROR);

    public static final GeneralException RESPONSE_CODE_ERROR_TOKEN_USUARIO = new GeneralException(RespostaEnum.FALHA_TOKEN_USUARIO, Response.Status.INTERNAL_SERVER_ERROR);
    public static final GeneralException RESPONSE_CODE_ERROR_PARCELA_SEM_HISTORICO = new GeneralException(RespostaEnum.FALHA_PARCELA_SEM_HISTORICO, Response.Status.ACCEPTED);
    public static final GeneralException RESPONSE_CODE_ALREADY_EXISTS = new GeneralException(RespostaEnum.REGISTRO_EXISTENTE, Response.Status.ACCEPTED);
    public static final GeneralException RESPONSE_CODE_ERROR_ID_FOUND = new GeneralException(RespostaEnum.ID_INFORMADO, Response.Status.ACCEPTED);
    public static final GeneralException RESPONSE_CODE_ERROR_NAME_NOT_FOUND = new GeneralException(RespostaEnum.NOME_NAO_INFORMADO, Response.Status.ACCEPTED);
    public static final GeneralException RESPONSE_CODE_ERROR_CONSTRAINT_PBS2IB13 = new GeneralException(RespostaEnum.FALHA_BD_CONSTRAINT_PBS2IB13, Response.Status.OK);
    public static final GeneralException RESPONSE_CODE_ERROR_CONSTRAINT_PBS2IB21 = new GeneralException(RespostaEnum.FALHA_BD_CONSTRAINT_PBS2IB21, Response.Status.OK);
    public static final GeneralException RESPONSE_CODE_ERROR_ERRO_FILA = new GeneralException(RespostaEnum.FALHA_ERRO_FILA, Response.Status.INTERNAL_SERVER_ERROR);

    public static final GeneralException RESPONSE_CODE_RELATORIO = new GeneralException(RespostaEnum.FALHA_ERRO_RELATORIO, Response.Status.OK);
    public static final GeneralException RESPONSE_CODE_PARSE = new GeneralException(RespostaEnum.FALHA_ERRO_PARSE, Response.Status.INTERNAL_SERVER_ERROR);

    public static final GeneralException RESPONSE_CODE_GRUPO_ARQUIVO = new GeneralException(RespostaEnum.FALHA_ERRO_GRUPO_ARQUIVO, Response.Status.OK);
    public static final GeneralException RESPONSE_CODE_TIPO_ARQUIVO = new GeneralException(RespostaEnum.FALHA_ERRO_TIPO_ARQUIVO, Response.Status.OK);
    public static final GeneralException RESPONSE_CODE_COMPETENCIA_ARQUIVO = new GeneralException(RespostaEnum.FALHA_ERRO_COMPETENCIA_ARQUIVO, Response.Status.OK);

    public static final GeneralException RESPONSE_CODE_EXCLUIR_ARQUIVO = new GeneralException(RespostaEnum.FALHA_ERRO_EXCLUIR_ARQUIVO, Response.Status.OK);
    public static final GeneralException  RESPONSE_CODE_ERROR_USER_PROCESS_FAIL = new GeneralException(RespostaEnum.FALHA_ERRO_USER_PROCESS_FAIL, Response.Status.OK);


    private final transient String mensagem;
    private final transient int codigoRetorno;
    private final transient Response.Status codigoStatus;
    private final transient Exception erro;

    /**
     * @param code: Código de erro.
     * @param message: Mensagem do erro.
     */
    public GeneralException(int code, String message) {
        super();
        this.mensagem = message;
        this.codigoRetorno = code;
        this.erro = null;
        this.codigoStatus = Response.Status.fromStatusCode(0);
    }

    /**
     * @param code: Código de erro.
     * @param message: Mensagem do erro.
     * @param error: Erro da execpetion.
     */
    public GeneralException(int code, String message, Exception error) {
        super();
        this.mensagem = message;
        this.codigoRetorno = code;
        this.erro = error;
        this.codigoStatus = Response.Status.fromStatusCode(0);
    }

    /**
     *
     * @param resposta: Mensagem de resposta.
     * @param status: status: Situação do Http.
     */
    public GeneralException(RespostaEnum resposta, Response.Status status) {
        super();
        this.codigoRetorno = resposta.getCodigoRetorno();
        this.codigoStatus = status;
        this.mensagem = resposta.getMensagem();
        this.erro = null;
    }

    /**
     *
     * @param resposta: Mensagem de resposta.
     * @param status: Situação do Http.
     * @param erro: Erro da execpetion.
     */
    public GeneralException(RespostaEnum resposta, Response.Status status, Exception erro) {
        super();
        this.codigoRetorno = resposta.getCodigoRetorno();
        this.codigoStatus = status;
        this.mensagem = resposta.getMensagem();
        this.erro = erro;
    }

    /**
     *
     * @param general: Informação da GeneralException.
     */
    public GeneralException(GeneralException general) {
        super();
        this.codigoRetorno = general.codigoRetorno;
        this.codigoStatus = general.codigoStatus;
        this.mensagem = general.mensagem;
        this.erro = null;
    }

    /**
     *
     * @param general: Informação da GeneralException.
     * @param erro: Erro da execpetion.
     */
    public GeneralException(GeneralException general, Exception erro) {
        super();
        this.codigoRetorno = general.codigoRetorno;
        this.codigoStatus = general.codigoStatus;
        this.mensagem = general.mensagem;
        this.erro = erro;
    }

    public String getMensagem() {
        return mensagem;
    }

    public int getCodigoRetorno() {
        return codigoRetorno;
    }

    public Response.Status getCodigoStatus() {
        return codigoStatus;
    }

    public Exception getErro() {
        return erro;
    }
}

