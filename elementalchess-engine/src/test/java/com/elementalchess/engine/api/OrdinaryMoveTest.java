package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.rules.AttackDetector;
import com.elementalchess.engine.rules.OrdinaryMoves;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class OrdinaryMoveTest {
    @Test
    void startsWithWhiteAndTwentyLegalMoves() {
        var state = ENGINE.newGame();
        assertEquals(Color.WHITE, state.position().activeColor());
        assertEquals(32, state.position().pieces().size());
        assertEquals(4, state.position().castlingRights().size());
        assertTrue(state.position().enPassant().isEmpty());
        assertEquals(0, state.position().quietHalfTurns());
        assertEquals(1, state.repetitions().get(RepetitionKey.of(state.position())));
        assertTrue(state.history().isEmpty());
        assertTrue(state.checkedKing().isEmpty());
        assertEquals(Outcome.ONGOING, state.outcome());
        assertEquals(20, ENGINE.legalActions(state).size());
        assertEquals(Set.of("d3", "d4"), destinations(state, "d2"));
        assertEquals(Set.of("f3", "h3"), destinations(state, "g1"));
    }

    @Test
    void initialMoveTreeMatchesKnownNodeCounts() {
        var position = ENGINE.initialPosition();
        assertEquals(400, perft(position, 2));
        assertEquals(8_902, perft(position, 3));
        assertEquals(197_281, perft(position, 4));
    }

    private static long perft(Position position, int depth) {
        if (depth == 0) {
            return 1;
        }
        return OrdinaryMoves.legalMoves(position)
                .mapToLong(transition -> perft(transition.position(), depth - 1))
                .sum();
    }

    @ParameterizedTest
    @CsvSource({
            "8/7k/8/8/3R4/8/8/K7, d4d7, d4e5",
            "8/7k/8/8/3B4/8/8/K7, d4g7, d4d6",
            "8/7k/8/8/3Q4/8/8/K7, d4g4, d4e6",
            "8/7k/8/8/3Q4/8/8/K7, d4g7, d4f5",
            "8/7k/8/8/3N4/8/8/K7, d4f5, d4f4",
            "8/7k/8/8/3K4/8/8/R7, d4e5, d4d6"
    })
    void enforcesGeometryForEveryNonPawn(String diagram, String legal, String illegal) {
        var state = game(diagram + " w - - 0 1");
        assertTrue(ENGINE.legalActions(state).stream().anyMatch(option -> option.move().equals(move(legal))));
        assertFalse(ENGINE.legalActions(state).stream().anyMatch(option -> option.move().equals(move(illegal))));
        assertEquals(Color.BLACK, play(state, legal).position().activeColor());
        reject(state, move(illegal));
    }

    @Test
    void pawnsAdvanceAndCaptureDifferentlyAndCannotDoubleFromTheMiddle() {
        var state = game("4k3/8/8/3p1p2/4P3/8/8/4K3 w - - 12 1");
        assertEquals(Set.of("e5", "d5", "f5"), destinations(state, "e4"));
        reject(state, move("e4e6"));
        reject(state, move("e4e3"));
        reject(state, move("e4d4"));
        assertEquals(0, play(state, "e4e5").position().quietHalfTurns());
        var next = play(state, "e4d5");
        assertEquals(new Piece(Type.PAWN, Color.WHITE), next.position().pieceAt(square("d5")).orElseThrow());
        assertEquals(new Piece(Type.PAWN, Color.BLACK), next.history().getLast().capture().orElseThrow().piece());
        assertEquals(0, next.position().quietHalfTurns());
    }

    @Test
    void pawnsCannotCaptureForwardOrJumpAnObstruction() {
        var state = game("4k3/8/8/8/8/4n3/4P3/4K3 w - - 0 1");
        assertTrue(destinations(state, "e2").isEmpty());
        reject(state, move("e2e3"));
        reject(state, move("e2e4"));
    }

    @Test
    void slidersStopAtPiecesAndCannotTakeTheirOwn() {
        var state = game("7k/8/3p4/8/3R1P2/8/8/K7 w - - 8 1");
        reject(state, move("d4d7"));
        reject(state, move("d4f4"));
        reject(state, move("d4g4"));
        var capture = play(state, "d4d6");
        assertEquals(square("d6"), capture.history().getLast().capture().orElseThrow().square());
        assertEquals(0, capture.position().quietHalfTurns());
    }

    @Test
    void turnOrderAndIllegalRequestsLeaveTheWholeStateUnchanged() {
        var initial = ENGINE.newGame();
        reject(initial, move("e7e5"));
        reject(initial, move("e3e4"));
        reject(initial, move("e2e2"));
        reject(initial, move("d1h5"));
        reject(initial, move("a1a2"));
        reject(initial, new Move(square("e2"), square("e4"), Type.QUEEN));
        var after = play(initial, "e2e4");
        reject(after, move("d2d4"));
        assertThrows(UnsupportedOperationException.class, () -> after.history().clear());
        assertThrows(UnsupportedOperationException.class, () -> after.repetitions().clear());
        assertThrows(UnsupportedOperationException.class, () -> initial.position().castlingRights().clear());
        assertEquals(1, after.history().size());
        assertTrue(initial.history().isEmpty());
        assertTrue(initial.position().pieceAt(square("e4")).isEmpty());
    }

    @Test
    void pinnedPieceCannotExposeItsKingButMayStayOnTheLine() {
        var state = game("k3r3/8/8/8/8/8/4R3/4K3 w - - 0 1");
        reject(state, move("e2f2"));
        assertEquals(Set.of("e3", "e4", "e5", "e6", "e7", "e8"), destinations(state, "e2"));
        assertTrue(play(state, "e2e8").history().getLast().capture().isPresent());
    }

    @Test
    void attackGeometryCountsPinnedPiecesAndPawnDiagonals() {
        var state = game("4k3/4n3/8/8/3K4/8/8/4R3 w - - 0 1");
        assertTrue(AttackDetector.isAttacked(state.position().pieces(), square("d5"), Color.BLACK));
        reject(state, move("d4d5"));
        var pawnCheck = game("4k3/8/8/8/8/3p4/4K3/8 w - - 0 1");
        assertEquals(square("e2"), pawnCheck.checkedKing().orElseThrow());
        assertFalse(AttackDetector.isAttacked(pawnCheck.position().pieces(), square("d2"), Color.BLACK));
        play(pawnCheck, "e2d3");
    }

    @Test
    void kingsCannotBecomeAdjacentAndAnEnemyKingCannotBeCaptured() {
        var state = game("8/8/8/4k3/8/4K3/1R6/8 w - - 0 1");
        reject(state, move("e3e4"));
        // A synthetic fixture to exercise the capture guard directly.
        var exposedKing = game("4k3/8/8/8/4R3/8/8/K7 w - - 0 1");
        reject(exposedKing, move("e4e8"));
    }

    @Test
    void aMoveInCheckMustResolveItByMovingCapturingOrInterposing() {
        var state = game("k3r3/8/8/8/8/8/2B5/4K3 w - - 0 1");
        assertEquals(square("e1"), state.checkedKing().orElseThrow());
        reject(state, move("c2d3"));
        var counterCheck = play(state, "c2e4");
        assertEquals(Color.BLACK, counterCheck.position().activeColor());
        assertEquals(square("a8"), counterCheck.checkedKing().orElseThrow());
        play(state, "e1d1");
    }
}
