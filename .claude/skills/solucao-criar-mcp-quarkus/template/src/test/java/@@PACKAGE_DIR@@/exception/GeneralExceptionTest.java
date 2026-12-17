package @@BASE_PACKAGE@@.exception;

import @@BASE_PACKAGE@@.enums.RespostaEnum;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class GeneralExceptionTest {

    private static final String CAMPO_MENSAGEM = "mensagem";
    private static final String CAMPO_CODIGO = "codigoRetorno";
    private static final String CAMPO_STATUS = "codigoStatus";
    private static final String CAMPO_ERRO = "erro";
    private static final String MENSAGEM = "falha";
    private static final int CODIGO = 999;

    private static Object valor(GeneralException excecao, String campo) {
        return switch (campo) {
            case CAMPO_MENSAGEM -> excecao.getMensagem();
            case CAMPO_CODIGO -> excecao.getCodigoRetorno();
            case CAMPO_STATUS -> excecao.getCodigoStatus();
            default -> excecao.getErro();
        };
    }

    @Test
    void deveCriarComCodigoEMensagem() throws ReflectiveOperationException {
        GeneralException excecao = new GeneralException(CODIGO, MENSAGEM);

        assertEquals(MENSAGEM, valor(excecao, CAMPO_MENSAGEM));
        assertEquals(CODIGO, valor(excecao, CAMPO_CODIGO));
        assertNull(valor(excecao, CAMPO_STATUS));
        assertNull(valor(excecao, CAMPO_ERRO));
    }

    @Test
    void deveCriarComCodigoMensagemEErro() throws ReflectiveOperationException {
        IllegalStateException erro = new IllegalStateException();
        GeneralException excecao = new GeneralException(CODIGO, MENSAGEM, erro);

        assertEquals(MENSAGEM, valor(excecao, CAMPO_MENSAGEM));
        assertSame(erro, valor(excecao, CAMPO_ERRO));
    }

    @Test
    void deveCriarComRespostaEStatus() throws ReflectiveOperationException {
        GeneralException excecao = new GeneralException(RespostaEnum.FALHA_GERAL, Response.Status.BAD_REQUEST);

        assertEquals(RespostaEnum.FALHA_GERAL.getMensagem(), valor(excecao, CAMPO_MENSAGEM));
        assertEquals(RespostaEnum.FALHA_GERAL.getCodigoRetorno(), valor(excecao, CAMPO_CODIGO));
        assertEquals(Response.Status.BAD_REQUEST, valor(excecao, CAMPO_STATUS));
        assertNull(valor(excecao, CAMPO_ERRO));
    }

    @Test
    void deveCriarComRespostaStatusEErro() throws ReflectiveOperationException {
        IllegalStateException erro = new IllegalStateException();
        GeneralException excecao = new GeneralException(RespostaEnum.FALHA_BD, Response.Status.OK, erro);

        assertEquals(Response.Status.OK, valor(excecao, CAMPO_STATUS));
        assertSame(erro, valor(excecao, CAMPO_ERRO));
    }

    @Test
    void deveCopiarOutraExcecao() throws ReflectiveOperationException {
        GeneralException copia = new GeneralException(GeneralException.RESPONSE_CODE_NO_ENTITY_FOUND);

        assertEquals(RespostaEnum.ENTIDADE_NAO_ENCONTRADA.getMensagem(), valor(copia, CAMPO_MENSAGEM));
        assertEquals(Response.Status.NOT_FOUND, valor(copia, CAMPO_STATUS));
        assertNull(valor(copia, CAMPO_ERRO));
    }

    @Test
    void deveCopiarOutraExcecaoComErro() throws ReflectiveOperationException {
        IllegalStateException erro = new IllegalStateException();
        GeneralException copia = new GeneralException(GeneralException.RESPONSE_CODE_ERROR_FAIL, erro);

        assertEquals(Response.Status.INTERNAL_SERVER_ERROR, valor(copia, CAMPO_STATUS));
        assertSame(erro, valor(copia, CAMPO_ERRO));
        assertNotNull(GeneralException.RESPONSE_CODE_ERROR_USER_PROCESS_FAIL);
    }
}
