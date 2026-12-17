package @@BASE_PACKAGE@@.utils;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ConstantesTest {

    @Test
    void deveSerClasseFinalComConstrutorPrivado() throws ReflectiveOperationException {
        Constructor<Constantes> construtor = Constantes.class.getDeclaredConstructor();

        assertTrue(Modifier.isFinal(Constantes.class.getModifiers()));
        assertTrue(Modifier.isPrivate(construtor.getModifiers()));
    }
}
