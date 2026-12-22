package com.dwinovo.chiikawa.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BoardRosterTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);

    @Test
    void aBoardNamingNoPetIsOpenToAny() {
        assertFalse(BoardRoster.EMPTY.isDesignated());
        assertTrue(BoardRoster.EMPTY.allows(A));
        assertTrue(BoardRoster.EMPTY.allows(B));
    }

    @Test
    void aBoardNamingPetsIsOpenToThemAlone() {
        BoardRoster roster = BoardRoster.EMPTY.with(A, "Chiikawa").orElseThrow();
        assertTrue(roster.isDesignated());
        assertTrue(roster.allows(A));
        assertFalse(roster.allows(B));
    }

    @Test
    void aRosterHoldsFourPetsAndNoneTwice() {
        BoardRoster roster = BoardRoster.EMPTY;
        for (int i = 0; i < BoardRoster.MAX; i++) {
            roster = roster.with(new UUID(1, i), "pet" + i).orElseThrow();
        }
        assertTrue(roster.isFull());
        assertTrue(roster.with(A, "one too many").isEmpty(), "a fifth is not named");
        assertTrue(roster.with(new UUID(1, 0), "again").isEmpty(), "nor is one named twice");
        assertEquals(BoardRoster.MAX, roster.entries().size());
    }

    @Test
    void takingTheLastPetOffOpensTheBoardAgain() {
        BoardRoster roster = BoardRoster.EMPTY.with(A, "Chiikawa").orElseThrow();
        assertTrue(roster.without(A).allows(B), "with none named it is open to any");
        assertEquals(roster, roster.without(B), "taking off one that was never on changes nothing");
    }

    @Test
    void whatIsSavedIsReadBackWithinTheLimits() {
        List<BoardRoster.Entry> many = List.of(new BoardRoster.Entry(A, "a"), new BoardRoster.Entry(A, "again"),
            new BoardRoster.Entry(B, "b"), new BoardRoster.Entry(new UUID(2, 0), "c"),
            new BoardRoster.Entry(new UUID(2, 1), "d"), new BoardRoster.Entry(new UUID(2, 2), "e"));
        assertEquals(BoardRoster.MAX, new BoardRoster(many).entries().size());
        assertEquals("a", new BoardRoster(many).entries().get(0).name(), "the first of a pet's entries is the one kept");
    }
}
