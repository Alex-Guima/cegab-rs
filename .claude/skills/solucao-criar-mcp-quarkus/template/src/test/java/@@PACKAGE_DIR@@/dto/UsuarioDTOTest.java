package @@BASE_PACKAGE@@.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class UsuarioDTOTest {

    @Test
    void deveArmazenarERetornarTodosOsCampos() {
        UsuarioDTO dto = new UsuarioDTO();
        List<String> origens = List.of("o");
        List<String> papeis = List.of("r");

        dto.setNome("nome");
        dto.setName("name");
        dto.setSobrenome("sobrenome");
        dto.setEmail("email");
        dto.setLocale("locale");
        dto.setMatricula("matricula");
        dto.setCpfCnpj("cpfCnpj");
        dto.setEmailVerified("emailVerified");
        dto.setEmailProfile("emailProfile");
        dto.setCli("cli");
        dto.setAcr("acr");
        dto.setSessionState("sessionState");
        dto.setAuthTime("authTime");
        dto.setTyp("typ");
        dto.setNbf("nbf");
        dto.setSub("sub");
        dto.setIss("iss");
        dto.setIat("iat");
        dto.setJti("jti");
        dto.setExpiracao("expiracao");
        dto.setToken("token");
        dto.setAllowedOrigins(origens);
        dto.setRealmAccess(papeis);
        dto.setClientId("clientId");
        dto.setClientHost("clientHost");
        dto.setClientAddress("clientAddress");

        assertEquals("nome", dto.getNome());
        assertEquals("name", dto.getName());
        assertEquals("sobrenome", dto.getSobrenome());
        assertEquals("email", dto.getEmail());
        assertEquals("locale", dto.getLocale());
        assertEquals("matricula", dto.getMatricula());
        assertEquals("cpfCnpj", dto.getCpfCnpj());
        assertEquals("emailVerified", dto.getEmailVerified());
        assertEquals("emailProfile", dto.getEmailProfile());
        assertEquals("cli", dto.getCli());
        assertEquals("acr", dto.getAcr());
        assertEquals("sessionState", dto.getSessionState());
        assertEquals("authTime", dto.getAuthTime());
        assertEquals("typ", dto.getTyp());
        assertEquals("nbf", dto.getNbf());
        assertEquals("sub", dto.getSub());
        assertEquals("iss", dto.getIss());
        assertEquals("iat", dto.getIat());
        assertEquals("jti", dto.getJti());
        assertEquals("expiracao", dto.getExpiracao());
        assertEquals("token", dto.getToken());
        assertEquals(origens, dto.getAllowedOrigins());
        assertEquals(papeis, dto.getRealmAccess());
        assertEquals("clientId", dto.getClientId());
        assertEquals("clientHost", dto.getClientHost());
        assertEquals("clientAddress", dto.getClientAddress());
    }
}
