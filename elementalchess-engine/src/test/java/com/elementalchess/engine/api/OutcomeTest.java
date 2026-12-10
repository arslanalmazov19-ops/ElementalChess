package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class OutcomeTest {
    @Test
    void foolsMateEndsTheGameAndPreservesChronologicalHistory() {
        var state = play(ENGINE.newGame(), "f2f3", "e7e5", "g2g4", "d8h4");
        assertEquals(Outcome.CHECKMATE, state.outcome());
        assertEquals(Color.BLACK, state.winner().orElseThrow());
        assertEquals(square("e1"), state.checkedKing().orElseThrow());
        assertEquals(List.of(move("f2f3"), move("e7e5"), move("g2g4"), move("d8h4")),
                state.history().stream().map(record -> record.move()).toList());
        assertTrue(ENGINE.legalActions(state).isEmpty());
        var rejected = ENGINE.submit(state, move("g4g5"));
        assertEquals(MoveResult.Status.GAME_OVER, rejected.status());
        assertSame(state, rejected.state());
    }

    @Test
    void stalemateAndBareKingsAreDraws() {
        var stalemate = game("k7/8/1QK5/8/8/8/8/8 b - - 0 1");
        assertEquals(Outcome.STALEMATE, stalemate.outcome());
        assertTrue(stalemate.checkedKing().isEmpty());
        assertTrue(stalemate.winner().isEmpty());
        var bareKings = play(game("7k/8/8/8/8/8/1n6/K7 w - - 0 1"), "a1b2");
        assertEquals(Outcome.BARE_KINGS, bareKings.outcome());
        assertEquals(2, bareKings.position().pieces().size());
        assertTrue(ENGINE.legalActions(bareKings).isEmpty());
        assertEquals(Outcome.ONGOING, game("7k/8/8/8/8/8/2N5/K7 w - - 0 1").outcome());
    }

    @Test
    void theInitialStateCountsTowardsAutomaticFivefoldRepetition() {
        var state = ENGINE.newGame();
        for (int cycle = 1; cycle <= 4; cycle++) {
            state = play(state, "g1f3", "g8f6", "f3g1", "f6g8");
            assertEquals(cycle + 1, state.repetitions().get(RepetitionKey.of(state.position())));
            assertEquals(cycle < 4 ? Outcome.ONGOING : Outcome.REPETITION, state.outcome());
        }
        assertEquals(16, state.position().quietHalfTurns());
        assertEquals(16, state.history().size());
    }

    @Test
    void repetitionKeyIncludesTurnRightsAndOnlyLegallyUsableEnPassant() {
        var noCapture = position("4k3/8/8/4p3/8/8/8/4K3 w - e6 0 1");
        var noRight = position("4k3/8/8/4p3/8/8/8/4K3 w - - 12 1");
        assertEquals(RepetitionKey.of(noRight), RepetitionKey.of(noCapture));

        var legal = position("4k3/8/8/3Pp3/8/8/8/4K3 w - e6 0 1");
        var withoutLegal = position("4k3/8/8/3Pp3/8/8/8/4K3 w - - 0 1");
        assertNotEquals(RepetitionKey.of(withoutLegal), RepetitionKey.of(legal));

        var pinned = position("k7/8/8/K4pPr/8/8/8/8 w - f6 0 1");
        var pinnedNoRight = position("k7/8/8/K4pPr/8/8/8/8 w - - 0 1");
        assertEquals(RepetitionKey.of(pinnedNoRight), RepetitionKey.of(pinned));

        var castling = position("4k3/8/8/8/8/8/8/4K2R w K - 0 1");
        var noCastling = position("4k3/8/8/8/8/8/8/4K2R w - - 0 1");
        var blackTurn = position("4k3/8/8/8/8/8/8/4K2R b K - 0 1");
        assertNotEquals(RepetitionKey.of(castling), RepetitionKey.of(noCastling));
        assertNotEquals(RepetitionKey.of(castling), RepetitionKey.of(blackTurn));
    }

    @Test
    void quietLimitIsAutomaticEvenWithCheckIfThereIsALegalEscape() {
        var state = game("4k3/8/8/8/8/8/R7/4K3 w - - 148 1");
        var beforeLimit = play(state, "a2a3");
        assertEquals(149, beforeLimit.position().quietHalfTurns());
        assertEquals(Outcome.ONGOING, beforeLimit.outcome());
        var quietDraw = play(beforeLimit, "e8d8");
        assertEquals(150, quietDraw.position().quietHalfTurns());
        assertEquals(Outcome.QUIET_LIMIT, quietDraw.outcome());

        var checkingDraw = play(game("4k3/8/8/8/8/8/R7/4K3 w - - 149 1"), "a2e2");
        assertEquals(Outcome.QUIET_LIMIT, checkingDraw.outcome());
        assertEquals(square("e8"), checkingDraw.checkedKing().orElseThrow());
        assertTrue(checkingDraw.winner().isEmpty());
    }

    @Test
    void mateAndStalemateTakePrecedenceOverAutomaticQuietDraw() {
        var mate = play(game("7k/8/5KQ1/8/8/8/8/8 w - - 149 1"), "g6g7");
        assertEquals(150, mate.position().quietHalfTurns());
        assertEquals(Outcome.CHECKMATE, mate.outcome());
        var stalemate = play(game("k7/8/2K5/1Q6/8/8/8/8 w - - 149 1"), "b5b6");
        assertEquals(150, stalemate.position().quietHalfTurns());
        assertEquals(Outcome.STALEMATE, stalemate.outcome());
    }

    @Test
    void fivefoldRepetitionTakesPrecedenceWhenBothAutomaticLimitsAreReached() {
        var start = game("4k3/8/8/8/8/8/R7/4K3 w - - 149 1");
        var target = play(start, "a2a3").position();
        // Seed the prior occurrences to exercise the tie without a long game.
        var state = new GameState(start.position(), start.history(), Map.of(RepetitionKey.of(target), 4),
                start.outcome(), start.checkedKing());
        var draw = play(state, "a2a3");
        assertEquals(150, draw.position().quietHalfTurns());
        assertEquals(5, draw.repetitions().get(RepetitionKey.of(draw.position())));
        assertEquals(Outcome.REPETITION, draw.outcome());
    }

    @Test
    void mateAndStalemateAlsoTakePrecedenceWhenBothDrawLimitsAreMet() {
        assertTerminalPriority(game("7k/8/5KQ1/8/8/8/8/8 w - - 149 1"), "g6g7", Outcome.CHECKMATE);
        assertTerminalPriority(game("k7/8/2K5/1Q6/8/8/8/8 w - - 149 1"), "b5b6", Outcome.STALEMATE);
    }

    private static void assertTerminalPriority(GameState start, String action, Outcome expected) {
        var target = play(start, action).position();
        var key = RepetitionKey.of(target);
        var fifthOccurrence = new GameState(start.position(), start.history(), Map.of(key, 4),
                start.outcome(), start.checkedKing());
        var terminal = play(fifthOccurrence, action);
        assertEquals(150, terminal.position().quietHalfTurns());
        assertEquals(5, terminal.repetitions().get(key));
        assertEquals(expected, terminal.outcome());
    }
}
