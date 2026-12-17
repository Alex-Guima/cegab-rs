package @@BASE_PACKAGE@@.utils;

import jakarta.ws.rs.core.HttpHeaders;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenUtilsTest {

    @Test
    void deveObterTokenBearerSemPrefixo() {
        Optional<String> token = TokenUtils.obterToken("Bearer token-jwt");

        assertEquals(Optional.of("token-jwt"), token);
    }

    @Test
    void deveAceitarPrefixoBearerSemDiferenciarMaiusculas() {
        Optional<String> token = TokenUtils.obterToken("bearer token-jwt");

        assertEquals(Optional.of("token-jwt"), token);
    }

    @Test
    void deveRetornarVazioQuandoCabecalhoNaoForBearer() {
        assertTrue(TokenUtils.obterToken("Basic credencial").isEmpty());
        assertTrue(TokenUtils.obterToken("Bearer   ").isEmpty());
        assertTrue(TokenUtils.obterToken((String) null).isEmpty());
        assertTrue(TokenUtils.obterToken((jakarta.ws.rs.core.HttpHeaders) null).isEmpty());
    }

    @Test
    void deveObterTokenDosCabecalhosHttp() {
        HttpHeaders headers = (HttpHeaders) Proxy.newProxyInstance(
                HttpHeaders.class.getClassLoader(),
                new Class<?>[]{HttpHeaders.class},
                (proxy, metodo, argumentos) -> HttpHeaders.AUTHORIZATION.equals(argumentos[0])
                        ? "Bearer token-header" : null);

        assertEquals(Optional.of("token-header"), TokenUtils.obterToken(headers));
    }

    @Test
    void deveTerConstrutorPrivado() throws ReflectiveOperationException {
        Constructor<TokenUtils> construtor = TokenUtils.class.getDeclaredConstructor();

        assertTrue(Modifier.isPrivate(construtor.getModifiers()));
    }
}
