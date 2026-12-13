package com.elementalchess.engine.api;

import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Outcome;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class DrawClaimTest {
    private static final String[] CYCLE = {"g1f3", "g8f6", "f3g1", "f6g8"};

    @Test
    void currentThreefoldMayBeClaimedWithoutChangingPositionOrCounts() {
        var opening = ENGINE.newGame();
        var state = play(play(opening, CYCLE), CYCLE);
        assertEquals(Outcome.ONGOING, state.outcome());
        assertTrue(ENGINE.canClaimDraw(state));
        var after = ENGINE.claimDraw(state);
        assertEquals(Outcome.CLAIMED_REPETITION, after.outcome());
        assertTrue(after.winner().isEmpty());
        assertSame(state.readyPosition(), after.readyPosition());
        assertEquals(state.history(), after.history());
        assertEquals(state.repetitions(), after.repetitions());
        assertSame(after, ENGINE.claimDraw(after));
        assertEquals(MoveResult.Status.GAME_OVER, ENGINE.submit(after, move("g1f3")).status());
    }

    @Test
    void prospectiveClaimValidatesAnExactLegalMoveAndLeavesItUncommitted() {
        var state = play(play(ENGINE.newGame(), CYCLE), "g1f3", "g8f6", "f3g1");
        assertFalse(ENGINE.canClaimDraw(state));
        assertEquals(List.of(move("f6g8")), ENGINE.prospectiveDrawMoves(state));
        assertSame(state, ENGINE.claimDraw(state));
        assertSame(state, ENGINE.claimDraw(state, move("a7a6")));
        assertSame(state, ENGINE.claimDraw(state, move("f6f5")));
        var awarded = ENGINE.claimDraw(state, move("f6g8"));
        assertEquals(Outcome.CLAIMED_REPETITION, awarded.outcome());
        assertSame(state.readyPosition(), awarded.readyPosition());
        assertEquals(state.history(), awarded.history());
        assertEquals(state.repetitions(), awarded.repetitions());
        assertTrue(ENGINE.prospectiveDrawMoves(awarded).isEmpty());
        assertEquals(Outcome.ONGOING, play(state, "f6g8").outcome());
    }

    @Test
    void invalidClaimsAndRejectedActionsNeverCountAndMagicDoesNotEnableClaiming() {
        var opening = ENGINE.newGame();
        var twice = play(opening, CYCLE);
        assertSame(twice, ENGINE.claimDraw(twice));
        assertSame(twice, ENGINE.submit(twice, move("e2e5")).state());
        assertEquals(2, twice.repetitions().get(RepetitionKey.of(twice.position())));
        var magic = play(play(ENGINE.newGame(GameMode.MAGIC), CYCLE), CYCLE);
        assertFalse(ENGINE.canClaimDraw(magic));
        assertTrue(ENGINE.prospectiveDrawMoves(magic).isEmpty());
        assertSame(magic, ENGINE.claimDraw(magic, move("g1f3")));
    }

    @Test
    void classicCanDeclineClaimAndContinuesUntilAutomaticFivefold() {
        var state = ENGINE.newGame();
        for (int i = 1; i <= 4; i++) {
            state = play(state, CYCLE);
            assertEquals(i < 4 ? Outcome.ONGOING : Outcome.REPETITION, state.outcome());
            assertEquals(i == 2 || i == 3, ENGINE.canClaimDraw(state));
        }
    }
}
