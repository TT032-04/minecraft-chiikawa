package com.dwinovo.chiikawa.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class PetNamesTest {
    @Test
    void aNameIsTrimmed() {
        assertEquals(Optional.of("Momo"), PetNames.clean("  Momo \t"));
    }

    @Test
    void nothingButSpacesIsNoNameAtAll() {
        assertTrue(PetNames.clean("   ").isEmpty());
        assertTrue(PetNames.clean("").isEmpty());
        assertTrue(PetNames.clean(null).isEmpty());
    }

    @Test
    void aLongNameIsCutToTheLimit() {
        String cut = PetNames.clean("a".repeat(PetNames.MAX_LENGTH + 15)).orElseThrow();
        assertEquals(PetNames.MAX_LENGTH, cut.length());
    }

    @Test
    void theLimitCountsCharactersNotUnits() {
        String emoji = "\uD83D\uDC31".repeat(PetNames.MAX_LENGTH + 3);
        String cut = PetNames.clean(emoji).orElseThrow();
        assertEquals(PetNames.MAX_LENGTH, cut.codePointCount(0, cut.length()), "a character is never cut in half");
    }

    @Test
    void formattingCodesAndControlCharactersAreDropped() {
        assertEquals(Optional.of("ab"), PetNames.clean("a\u00A7b"), "the sign that starts a formatting code is not kept");
        assertEquals(Optional.of("ab"), PetNames.clean("a\u0000b"));
        assertTrue(PetNames.clean("\u00A7\u00A7").isEmpty());
    }

    @Test
    void koreanAndJapaneseNamesPassThrough() {
        assertEquals(Optional.of("치이카와"), PetNames.clean(" 치이카와 "));
        assertEquals(Optional.of("ハチワレ"), PetNames.clean("ハチワレ"));
    }
}
