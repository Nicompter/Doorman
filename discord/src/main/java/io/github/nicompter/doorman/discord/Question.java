package io.github.nicompter.doorman.discord;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A question shown in the Discord application form.
 *
 * @param id          key the answer is stored under, letters, digits, - and _
 * @param label       question text (max 45 characters, a Discord limit)
 * @param placeholder grey hint in the empty field, may be empty
 * @param paragraph   multi-line field instead of a single line
 * @param required    the form cannot be sent without an answer
 * @param maxLength   maximum answer length (1 to 1000)
 */
public record Question(String id, String label, String placeholder, boolean paragraph, boolean required, int maxLength) {

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,40}");

    public Question {
        Objects.requireNonNull(id, "id");
        if (!ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Question id may only use letters, digits, - and _ (max 40): " + id);
        }
        Objects.requireNonNull(label, "label");
        if (label.isBlank() || label.length() > 45) {
            throw new IllegalArgumentException("Question label must be 1 to 45 characters: " + label);
        }
        placeholder = placeholder == null ? "" : placeholder;
        if (placeholder.length() > 100) {
            throw new IllegalArgumentException("Question placeholder must be at most 100 characters: " + id);
        }
        maxLength = Math.clamp(maxLength, 1, 1000);
    }
}
