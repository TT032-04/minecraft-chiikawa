package com.dwinovo.chiikawa.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class BoardChoiceTest {
    private static BoardChoice.Candidate board(int x, int tier, boolean offers, double distance) {
        return new BoardChoice.Candidate(new BlockPos(x, 0, 0), tier, offers, distance);
    }

    @Test
    void aBoardNamingThePetComesBeforeANearerOpenBoard() {
        BoardChoice.Candidate named = board(1, BoardChoice.DESIGNATED, true, 900.0);
        BoardChoice.Candidate open = board(2, BoardChoice.OPEN, true, 4.0);
        assertEquals(named, BoardChoice.best(List.of(open, named)).orElseThrow());
    }

    @Test
    void aBoardNamingOtherPetsIsNeverChosen() {
        assertTrue(BoardChoice.best(List.of(board(1, BoardChoice.EXCLUDED, true, 1.0))).isEmpty());
        BoardChoice.Candidate open = board(2, BoardChoice.OPEN, false, 2000.0);
        assertEquals(open, BoardChoice.best(List.of(board(1, BoardChoice.EXCLUDED, true, 1.0), open)).orElseThrow());
    }

    @Test
    void aNearerBoardWithNothingForThePetDoesNotHideAFartherOneThatHas() {
        BoardChoice.Candidate bare = board(1, BoardChoice.OPEN, false, 4.0);
        BoardChoice.Candidate stocked = board(2, BoardChoice.OPEN, true, 400.0);
        assertEquals(stocked, BoardChoice.best(List.of(bare, stocked)).orElseThrow());
    }

    @Test
    void withNothingToOfferTheNearestOfTheTierIsKeptSoThatTheReasonCanBeSaid() {
        BoardChoice.Candidate near = board(1, BoardChoice.OPEN, false, 4.0);
        BoardChoice.Candidate far = board(2, BoardChoice.OPEN, false, 400.0);
        assertEquals(near, BoardChoice.best(List.of(far, near)).orElseThrow());
    }

    @Test
    void equalBoardsAreToldApartTheSameWayEveryTime() {
        BoardChoice.Candidate a = board(1, BoardChoice.OPEN, true, 9.0);
        BoardChoice.Candidate b = board(2, BoardChoice.OPEN, true, 9.0);
        assertEquals(BoardChoice.best(List.of(a, b)), BoardChoice.best(List.of(b, a)));
    }
}
