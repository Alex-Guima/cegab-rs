package @@BASE_PACKAGE@@.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ServiceExceptionTest {

    private static final String MENSAGEM = "falha de serviço";

    @Test
    void deveCriarSemMensagemECausa() {
        ServiceException excecao = new ServiceException();

        assertNull(excecao.getMessage());
        assertNull(excecao.getCause());
    }

    @Test
    void deveCriarComMensagem() {
        assertEquals(MENSAGEM, new ServiceException(MENSAGEM).getMessage());
    }

    @Test
    void deveCriarComCausa() {
        IllegalStateException causa = new IllegalStateException();

        assertSame(causa, new ServiceException(causa).getCause());
    }

    @Test
    void deveCriarComMensagemECausa() {
        IllegalStateException causa = new IllegalStateException();
        ServiceException excecao = new ServiceException(MENSAGEM, causa);

        assertEquals(MENSAGEM, excecao.getMessage());
        assertSame(causa, excecao.getCause());
    }

    @Test
    void deveCriarSemSupressaoENemStackTrace() {
        IllegalStateException causa = new IllegalStateException();
        ServiceException excecao = new ServiceException(MENSAGEM, causa, false, false);
        excecao.addSuppressed(new IllegalArgumentException());

        assertEquals(0, excecao.getSuppressed().length);
        assertEquals(0, excecao.getStackTrace().length);
        assertSame(causa, excecao.getCause());
    }
}
