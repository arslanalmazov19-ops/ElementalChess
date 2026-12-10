package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.rules.AttackDetector;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class CheckRegressionTest {
    private static final String BLOCKED_FILE = "3bk3/8/8/8/4N3/8/8/4R2K w - - 0 1";

    @Test
    void theKnightUncoversARookCheckWithoutCheckingByItself() {
        var state = game(BLOCKED_FILE);
        assertFalse(AttackDetector.isAttacked(state.position().pieces(), square("e8"), Color.WHITE));
        var checked = play(state, "e4g5");
        assertEquals(square("e8"), checked.checkedKing().orElseThrow());

        var withoutRook = new HashMap<>(checked.position().pieces());
        withoutRook.remove(square("e1"));
        assertFalse(AttackDetector.isAttacked(withoutRook, square("e8"), Color.WHITE));
        play(checked, "d8e7");
    }

    @Test
    void doubleCheckRequiresAKingMoveAndOneAttackerCannotBeBlockedOrCapturedAlone() {
        var checked = play(game(BLOCKED_FILE), "e4f6");
        assertEquals(square("e8"), checked.checkedKing().orElseThrow());
        for (String removed : new String[]{"e1", "f6"}) {
            var pieces = new HashMap<>(checked.position().pieces());
            pieces.remove(square(removed));
            assertTrue(AttackDetector.isAttacked(pieces, square("e8"), Color.WHITE));
        }
        assertFalse(ENGINE.legalActions(checked).isEmpty());
        assertTrue(ENGINE.legalActions(checked).stream().allMatch(option -> option.move().from().equals(square("e8"))));
        reject(checked, move("d8e7"));
        reject(checked, move("d8f6"));
    }
}
