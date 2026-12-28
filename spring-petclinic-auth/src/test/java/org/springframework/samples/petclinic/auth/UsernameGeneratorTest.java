package org.springframework.samples.petclinic.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UsernameGeneratorTest {

    @Test
    void transliteratesCyrillicNames() {
        assertEquals("ivansidorov", UsernameGenerator.generate("Иван", "Сидоров"));
        assertEquals("annamariyapetrova", UsernameGenerator.generate("Анна-Мария", "Петрова"));
        assertEquals("petrnechiporenko", UsernameGenerator.generate("Пётр", "Нечипоренко"));
        assertEquals("yuriyzhukov", UsernameGenerator.generate("Юрий", "Жуков"));
    }

    @Test
    void keepsLatinNames() {
        assertEquals("jamescarter", UsernameGenerator.generate("James", "Carter"));
        assertEquals("helenleary", UsernameGenerator.generate(" Helen ", "Leary"));
        assertEquals("maryjane", UsernameGenerator.generate("Mary", "Jane"));
    }

    @Test
    void removesNonAlphanumericCharacters() {
        assertEquals("annamariaoneil", UsernameGenerator.generate("Anna-Maria", "O'Neil"));
        assertEquals("vet2", UsernameGenerator.generate("Vet 2", ""));
    }

    @Test
    void fallsBackForEmptyNames() {
        assertEquals("vet", UsernameGenerator.generate("", ""));
        assertEquals("vet", UsernameGenerator.generate(null, null));
        assertEquals("vet", UsernameGenerator.generate("!!!", "???"));
    }

    @Test
    void truncatesLongUsernames() {
        String username = UsernameGenerator.generate("a".repeat(40), "b".repeat(40));

        assertEquals(60, username.length());
    }

    @Test
    void slugHandlesNullAndDigits() {
        assertEquals("", UsernameGenerator.slug(null));
        assertEquals("vet123", UsernameGenerator.slug("Vet 123"));
    }
}
