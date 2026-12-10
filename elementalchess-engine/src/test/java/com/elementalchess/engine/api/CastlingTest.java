package com.elementalchess.engine.api;

import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.rules.AttackDetector;
import com.elementalchess.engine.rules.OrdinaryMoves;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class CastlingTest {
    @ParameterizedTest
    @CsvSource({
            "w, e1g1, h1, f1, WHITE_SHORT",
            "w, e1c1, a1, d1, WHITE_LONG",
            "b, e8g8, h8, f8, BLACK_SHORT",
            "b, e8c8, a8, d8, BLACK_LONG"
    })
    void legalCastleCommitsBothPiecesAndOneHistoryEntry(String side, String action, String rookHome,
                                                        String rookTo, CastlingRight right) {
        var before = game("r3k2r/8/8/8/8/8/8/R3K2R " + side + " KQkq - 0 1");
        var move = move(action);
        var next = play(before, move);
        var position = next.position();

        assertEquals(new Piece(Type.KING, right.color()), position.pieceAt(move.to()).orElseThrow());
        assertEquals(new Piece(Type.ROOK, right.color()), position.pieceAt(square(rookTo)).orElseThrow());
        assertTrue(position.pieceAt(move.from()).isEmpty());
        assertTrue(position.pieceAt(square(rookHome)).isEmpty());
        assertEquals(right.color().opponent(), position.activeColor());
        assertEquals(1, position.quietHalfTurns());
        assertEquals(2, position.castlingRights().size());
        assertTrue(position.castlingRights().stream().allMatch(remaining -> remaining.color() == right.color().opponent()));

        assertTrue(before.history().isEmpty());
        assertEquals(1, next.history().size());
        var recorded = next.history().getFirst();
        assertEquals(move, recorded.move());
        assertEquals(new Piece(Type.KING, right.color()), recorded.piece());
        assertEquals(right, recorded.castling().orElseThrow());
        assertTrue(recorded.capture().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
            "k3r3/8/8/8/8/8/8/4K2R w K - 0 1, e1g1, e1",
            "k4r2/8/8/8/8/8/8/4K2R w K - 0 1, e1g1, f1",
            "k5r1/8/8/8/8/8/8/4K2R w K - 0 1, e1g1, g1",
            "4r2k/8/8/8/8/8/8/R3K3 w Q - 0 1, e1c1, e1",
            "3r3k/8/8/8/8/8/8/R3K3 w Q - 0 1, e1c1, d1",
            "2r4k/8/8/8/8/8/8/R3K3 w Q - 0 1, e1c1, c1",
            "4k2r/8/8/8/8/8/8/K3R3 b k - 0 1, e8g8, e8",
            "4k2r/8/8/8/8/8/8/K4R2 b k - 0 1, e8g8, f8",
            "4k2r/8/8/8/8/8/8/K5R1 b k - 0 1, e8g8, g8",
            "r3k3/8/8/8/8/8/8/4R2K b q - 0 1, e8c8, e8",
            "r3k3/8/8/8/8/8/8/3R3K b q - 0 1, e8c8, d8",
            "r3k3/8/8/8/8/8/8/2R4K b q - 0 1, e8c8, c8"
    })
    void anyAttackOnTheKingsRoutePreventsCastling(String fen, String castle, String attacked) {
        var state = game(fen);
        assertTrue(AttackDetector.isAttacked(state.position().pieces(), square(attacked),
                state.position().activeColor().opponent()));
        assertCastlingRejected(state, castle);
    }

    @ParameterizedTest
    @CsvSource({
            "k7/8/8/8/8/8/4B3/4K3 w K - 0 1, e1g1",
            "k7/8/8/8/8/8/8/4K2n w K - 0 1, e1g1",
            "k7/8/8/8/8/8/8/4KB1R w K - 0 1, e1g1",
            "k7/8/8/8/8/8/8/4Kb1R w K - 0 1, e1g1",
            "7k/8/8/8/8/8/8/RN2K3 w Q - 0 1, e1c1",
            "7k/8/8/8/8/8/8/Rn2K3 w Q - 0 1, e1c1",
            "rn2k3/8/8/8/8/8/8/7K b q - 0 1, e8c8",
            "rN2k3/8/8/8/8/8/8/7K b q - 0 1, e8c8"
    })
    void requiresTheRightRookAndEveryInterveningSquareToBeEmpty(String fen, String castle) {
        assertCastlingRejected(game(fen), castle);
    }

    @ParameterizedTest
    @CsvSource({
            "k6r/8/8/8/8/8/8/4K2R w K - 0 1, e1g1, h1",
            "4k2r/8/8/8/8/8/8/K6R b k - 0 1, e8g8, h8",
            "1r5k/8/8/8/8/8/8/R3K3 w Q - 0 1, e1c1, b1",
            "r3k3/8/8/8/8/8/8/1R5K b q - 0 1, e8c8, b8"
    })
    void attacksOnTheRookOrItsExclusiveTransitSquareDoNotPreventCastling(
            String fen, String castle, String attacked) {
        var state = game(fen);
        assertTrue(AttackDetector.isAttacked(state.position().pieces(), square(attacked),
                state.position().activeColor().opponent()));
        assertTrue(play(state, castle).history().getFirst().castling().isPresent());
    }

    @Test
    void movingTheKingRevokesBothRightsEvenAfterItsReturn() {
        var state = game("6k1/8/8/8/8/8/8/R3K2R w KQ - 0 1");
        var away = play(state, "e1e2", "g8g7");
        assertTrue(away.position().castlingRights().isEmpty());
        assertCastlingRejected(away, "e2g2");
        var returned = play(away, "e2e1", "g7g8");
        assertCastlingRejected(returned, "e1g1");
        assertCastlingRejected(returned, "e1c1");
    }

    @Test
    void movingOneRookRevokesOnlyItsRightEvenAfterItsReturn() {
        var state = game("6k1/8/8/8/8/8/8/R3K2R w KQ - 0 1");
        var away = play(state, "h1h2", "g8g7");
        assertEquals(Set.of(CastlingRight.WHITE_LONG), away.position().castlingRights());
        assertCastlingRejected(away, "e1g1");

        var returned = play(away, "h2h1", "g7g8");
        assertEquals(Set.of(CastlingRight.WHITE_LONG), returned.position().castlingRights());
        assertCastlingRejected(returned, "e1g1");
        assertEquals(CastlingRight.WHITE_LONG, play(returned, "e1c1").history().getLast().castling().orElseThrow());
    }

    @Test
    void aReplacementRookCannotRestoreTheCapturedOriginalsRight() {
        var state = game("6k1/8/8/8/8/8/Rb6/R3K2R b KQ - 0 1");
        var captured = play(state, "b2a1");
        assertEquals(square("a1"), captured.history().getLast().capture().orElseThrow().square());
        assertEquals(Set.of(CastlingRight.WHITE_SHORT), captured.position().castlingRights());
        assertCastlingRejected(captured, "e1c1");

        var replaced = play(captured, "a2a1", "g8g7");
        assertEquals(new Piece(Type.ROOK, replaced.position().activeColor()),
                replaced.position().pieceAt(square("a1")).orElseThrow());
        assertEquals(Set.of(CastlingRight.WHITE_SHORT), replaced.position().castlingRights());
        assertCastlingRejected(replaced, "e1c1");
        assertEquals(CastlingRight.WHITE_SHORT, play(replaced, "e1g1").history().getLast().castling().orElseThrow());
    }

    @Test
    void cannotCastleOnTheOpponentsTurn() {
        var state = game("4k3/8/8/8/8/8/8/4K2R b K - 0 1");
        assertEquals(Set.of(CastlingRight.WHITE_SHORT), state.position().castlingRights());
        assertCastlingRejected(state, "e1g1");
    }

    @Test
    void engineRejectsCastlingAfterGameOverEvenWhenTheGeometryAllowsIt() {
        var state = game("4k3/8/8/8/8/8/8/4K2R w K - 150 1");
        var castle = move("e1g1");
        assertEquals(Outcome.QUIET_LIMIT, state.outcome());
        assertTrue(OrdinaryMoves.tryMove(state.position(), castle).isPresent());
        assertTrue(ENGINE.legalActions(state).isEmpty());
        var result = ENGINE.submit(state, castle);
        assertEquals(MoveResult.Status.GAME_OVER, result.status());
        assertSame(state, result.state());
        assertSame(state.position(), result.state().position());
        assertSame(state.history(), result.state().history());
    }

    private static void assertCastlingRejected(GameState state, String castle) {
        var move = move(castle);
        assertFalse(ENGINE.legalActions(state).stream().anyMatch(option -> option.move().equals(move)));
        reject(state, move);
    }
}
