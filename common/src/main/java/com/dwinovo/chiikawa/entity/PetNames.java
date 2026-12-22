package com.dwinovo.chiikawa.entity;

import java.util.Optional;

/**
 * What a pet may be called. A name comes from a player's game and is not trusted: it is trimmed, kept to a length that fits
 * over a pet's head and on a board's list, and cleared of what would be read as formatting or would not print.
 */
public final class PetNames {
    /** The most characters a name has. */
    public static final int MAX_LENGTH = 20;

    private PetNames() {
    }

    /**
     * @param raw what was typed
     * @return the name it makes, or empty when nothing is left of it, which is to say the pet keeps the name it has
     */
    public static Optional<String> clean(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        StringBuilder kept = new StringBuilder();
        raw.codePoints()
            .filter(point -> !Character.isISOControl(point) && point != '\u00A7')
            .forEach(kept::appendCodePoint);
        String trimmed = kept.toString().strip();
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_LENGTH) {
            trimmed = trimmed.substring(0, trimmed.offsetByCodePoints(0, MAX_LENGTH)).strip();
        }
        return trimmed.isEmpty() ? Optional.empty() : Optional.of(trimmed);
    }
}
