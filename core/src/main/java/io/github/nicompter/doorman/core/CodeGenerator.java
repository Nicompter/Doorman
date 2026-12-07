package io.github.nicompter.doorman.core;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.random.RandomGenerator;

/** Creates short codes that are easy to read and type: no 0/O, 1/I/L. */
public final class CodeGenerator {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private final RandomGenerator random;

    public CodeGenerator() {
        this(new SecureRandom());
    }

    public CodeGenerator(RandomGenerator random) {
        this.random = random;
    }

    public String next(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** Normalizes what a player typed: trims, upper-cases and drops spaces and dashes. */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        return input.strip().toUpperCase(Locale.ROOT).replace(" ", "").replace("-", "");
    }
}
