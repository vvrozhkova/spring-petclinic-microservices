package org.springframework.samples.petclinic.auth;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Builds usernames from first and last names, transliterating Cyrillic to Latin.
 */
public final class UsernameGenerator {

    private static final String[][] CYRILLIC = {
        {"а", "a"}, {"б", "b"}, {"в", "v"}, {"г", "g"}, {"д", "d"}, {"е", "e"}, {"ё", "e"},
        {"ж", "zh"}, {"з", "z"}, {"и", "i"}, {"й", "y"}, {"к", "k"}, {"л", "l"}, {"м", "m"},
        {"н", "n"}, {"о", "o"}, {"п", "p"}, {"р", "r"}, {"с", "s"}, {"т", "t"}, {"у", "u"},
        {"ф", "f"}, {"х", "kh"}, {"ц", "ts"}, {"ч", "ch"}, {"ш", "sh"}, {"щ", "shch"},
        {"ъ", ""}, {"ы", "y"}, {"ь", ""}, {"э", "e"}, {"ю", "yu"}, {"я", "ya"},
        {"і", "i"}, {"ї", "yi"}, {"є", "ye"}, {"ґ", "g"}, {"ў", "u"}
    };

    private UsernameGenerator() {
    }

    public static String generate(String firstName, String lastName) {
        String username = slug(firstName) + slug(lastName);
        if (username.isEmpty()) {
            return "vet";
        }
        return username.length() > 60 ? username.substring(0, 60) : username;
    }

    public static String slug(String value) {
        if (value == null) {
            return "";
        }
        String lowered = value.trim().toLowerCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(lowered.length());
        for (int index = 0; index < lowered.length(); index++) {
            String remaining = lowered.substring(index);
            String mapped = null;
            for (String[] pair : CYRILLIC) {
                if (remaining.startsWith(pair[0])) {
                    mapped = pair[1];
                    index += pair[0].length() - 1;
                    break;
                }
            }
            if (mapped != null) {
                result.append(mapped);
                continue;
            }
            char character = lowered.charAt(index);
            if ((character >= 'a' && character <= 'z') || (character >= '0' && character <= '9')) {
                result.append(character);
            } else if (character >= 128 && Character.isLetter(character)) {
                String decomposed = Normalizer.normalize(String.valueOf(character), Normalizer.Form.NFD);
                for (int i = 0; i < decomposed.length(); i++) {
                    char base = decomposed.charAt(i);
                    if (base >= 'a' && base <= 'z') {
                        result.append(base);
                    }
                }
            }
        }
        return result.toString();
    }
}
