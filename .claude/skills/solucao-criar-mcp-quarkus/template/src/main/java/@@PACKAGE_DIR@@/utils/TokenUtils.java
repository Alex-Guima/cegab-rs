package @@BASE_PACKAGE@@.utils;

import jakarta.ws.rs.core.HttpHeaders;

import java.util.Optional;

/**
 * Utilitário centralizado para obter o token Bearer de requisições HTTP.
 */
public final class TokenUtils {

    private TokenUtils() {
    }

    /**
     * Obtém o token Bearer do cabeçalho Authorization da requisição.
     *
     * @param headers cabeçalhos da requisição HTTP
     * @return token sem o prefixo {@code Bearer}, ou vazio quando não informado/inválido
     */
    public static Optional<String> obterToken(HttpHeaders headers) {
        if (headers == null) {
            return Optional.empty();
        }

        return obterToken(headers.getHeaderString(HttpHeaders.AUTHORIZATION));
    }

    /**
     * Obtém o token Bearer a partir do valor bruto do cabeçalho Authorization.
     *
     * @param authorization valor do cabeçalho Authorization
     * @return token sem o prefixo {@code Bearer}, ou vazio quando não informado/inválido
     */
    public static Optional<String> obterToken(String authorization) {
        if (authorization == null
                || !authorization.regionMatches(true, 0, Constantes.BEARER, 0,
                Constantes.BEARER.length())) {
            return Optional.empty();
        }

        String token = authorization.substring(Constantes.BEARER.length()).trim();
        return token.isEmpty() ? Optional.empty() : Optional.of(token);
    }
}
