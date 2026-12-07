package io.github.nicompter.doorman.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodeGeneratorTest {

    @Test
    void codesUseOnlyUnambiguousCharacters() {
        CodeGenerator generator = new CodeGenerator();
        for (int i = 0; i < 1000; i++) {
            String code = generator.next(8);
            assertEquals(8, code.length());
            for (char c : code.toCharArray()) {
                assertTrue(CodeGenerator.ALPHABET.indexOf(c) >= 0, "unexpected " + c);
            }
        }
    }

    @Test
    void normalizeIsForgiving() {
        assertEquals("AB3K9Q", CodeGenerator.normalize("  ab3-k9 q "));
        assertEquals("", CodeGenerator.normalize(null));
    }
}
