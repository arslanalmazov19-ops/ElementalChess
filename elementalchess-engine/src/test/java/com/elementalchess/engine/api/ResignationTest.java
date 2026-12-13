package com.elementalchess.engine.api;

import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Optional;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class ResignationTest {
    @ParameterizedTest
    @EnumSource(GameMode.class)
    void activePlayerLosesAndNoTurnOrRecordIsAdded(GameMode mode) {
        var initial = ENGINE.newGame(mode);
        var whiteResigned = ENGINE.resign(initial);
        assertEquals(Optional.of(Color.BLACK), whiteResigned.winner());
        var before = play(initial, "e2e4");
        var after = ENGINE.resign(before);
        assertEquals(Outcome.RESIGNATION, after.outcome());
        assertEquals(Optional.of(Color.WHITE), after.winner());
        assertEquals(mode, after.mode());
        assertSame(before.readyPosition(), after.readyPosition());
        assertEquals(before.history(), after.history());
        assertEquals(before.repetitions(), after.repetitions());
        assertEquals(before.magicRepetitions(), after.magicRepetitions());
        assertTrue(ENGINE.allLegalActions(after).isEmpty());
        assertEquals(MoveResult.Status.GAME_OVER, ENGINE.submit(after, move("e7e5")).status());
        assertSame(after, ENGINE.resign(after));
    }
}
