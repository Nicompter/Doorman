package io.github.nicompter.doorman.core;

import java.time.Duration;
import java.util.Objects;

/**
 * Rules for issuing codes and granting access.
 *
 * @param codeLength            number of characters in a code (4 to 12)
 * @param codeValidity          how long a code can be used to apply
 * @param maxAccountsPerDiscord how many Minecraft accounts one Discord user may link, 0 for no limit
 */
public record AccessSettings(int codeLength, Duration codeValidity, int maxAccountsPerDiscord) {
    public AccessSettings {
        if (codeLength < 4 || codeLength > 12) {
            throw new IllegalArgumentException("code length must be between 4 and 12, was " + codeLength);
        }
        Objects.requireNonNull(codeValidity, "codeValidity");
        if (codeValidity.isNegative() || codeValidity.isZero()) {
            throw new IllegalArgumentException("code validity must be positive");
        }
        if (maxAccountsPerDiscord < 0) {
            throw new IllegalArgumentException("max accounts per Discord user must be 0 or more");
        }
    }

    public static AccessSettings defaults() {
        return new AccessSettings(6, Duration.ofMinutes(30), 1);
    }
}
