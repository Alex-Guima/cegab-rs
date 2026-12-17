package @@BASE_PACKAGE@@.dto;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtributosRequestTest {

    @Test
    void deveInstanciarComAtributosPrivados() {
        AtributosRequest request = new AtributosRequest();

        assertNotNull(request);
        Field[] campos = Arrays.stream(AtributosRequest.class.getDeclaredFields())
                .filter(campo -> !campo.isSynthetic())
                .toArray(Field[]::new);
        assertEquals(4, campos.length);
        assertTrue(Arrays.stream(campos).allMatch(campo -> Modifier.isPrivate(campo.getModifiers())));
    }
}
