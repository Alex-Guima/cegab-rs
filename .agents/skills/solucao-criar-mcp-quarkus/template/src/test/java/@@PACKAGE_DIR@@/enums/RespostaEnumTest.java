package @@BASE_PACKAGE@@.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RespostaEnumTest {

    @Test
    void deveExporCodigoEMensagemDeTodosOsValores() {
        for (RespostaEnum resposta : RespostaEnum.values()) {
            assertTrue(resposta.getCodigoRetorno() >= 200);
            assertNotNull(resposta.getMensagem());
            assertFalse(resposta.getMensagem().isBlank());
            assertEquals(resposta, RespostaEnum.valueOf(resposta.name()));
        }
    }

    @Test
    void deveRetornarValoresEsperadosParaSucesso() {
        assertEquals(200, RespostaEnum.SUCESSO_OPERACAO.getCodigoRetorno());
        assertEquals("Operação realizada com sucesso.", RespostaEnum.SUCESSO_OPERACAO.getMensagem());
    }
}
