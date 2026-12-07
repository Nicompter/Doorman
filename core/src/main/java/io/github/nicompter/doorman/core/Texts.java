package io.github.nicompter.doorman.core;

import java.util.Map;

/** Configurable, translated texts. Placeholders are written as {name}. */
@FunctionalInterface
public interface Texts {

    /** Returns the raw text for a key, or {@code null} if it is missing. */
    String raw(String key);

    default String get(String key, Map<String, String> placeholders) {
        String text = raw(key);
        if (text == null) {
            return key;
        }
        for (Map.Entry<String, String> e : placeholders.entrySet()) {
            text = text.replace("{" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
        }
        return text;
    }

    default String get(String key) {
        return get(key, Map.of());
    }
}
