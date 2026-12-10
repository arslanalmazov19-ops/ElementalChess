package com.elementalchess.engine.api;

import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class SpecialMoveTest {
    @ParameterizedTest
    @CsvSource({
            "w, e1g1, f1, h1, WHITE_SHORT",
            "w, e1c1, d1, a1, WHITE_LONG",
            "b, e8g8, f8, h8, BLACK_SHORT",
            "b, e8c8, d8, a8, BLACK_LONG"
    })
    void bothSidesCanCastleInEitherDirection(String side, String action, String rookTo, String rookFrom,
                                             CastlingRight expected) {
        var state = game("r3k2r/8/8/8/8/8/8/R3K2R " + side + " KQkq - 0 1");
        var next = play(state, action);
        assertEquals(new Piece(Type.KING, expected.color()), next.position().pieceAt(move(action).to()).orElseThrow());
        assertEquals(new Piece(Type.ROOK, expected.color()), next.position().pieceAt(square(rookTo)).orElseThrow());
        assertTrue(next.position().pieceAt(square(rookFrom)).isEmpty());
        assertTrue(next.position().pieceAt(move(action).from()).isEmpty());
        assertEquals(expected, next.history().getLast().castling().orElseThrow());
        assertEquals(2, next.position().castlingRights().size());
        assertTrue(next.position().castlingRights().stream().noneMatch(right -> right.color() == expected.color()));
        assertEquals(1, next.position().quietHalfTurns());
    }

    @ParameterizedTest
    @CsvSource({"k3r3, e1g1", "k4r2, e1g1", "k5r1, e1g1", "k2r4, e1c1", "k1r5, e1c1"})
    void castlingRejectsCheckAtOriginTransitAndDestination(String backRank, String castle) {
        var state = game(backRank + "/8/8/8/8/8/8/R3K2R w KQ - 0 1");
        reject(state, move(castle));
        assertFalse(destinations(state, "e1").contains(move(castle).to().notation()));
    }

    @Test
    void castlingRequiresAFullClearPathAndTheCorrespondingRook() {
        var blocked = game("7k/8/8/8/8/8/8/RN2K3 w Q - 0 1");
        reject(blocked, move("e1c1"));
        var noRook = game("7k/8/8/8/8/8/4B3/4K3 w K - 0 1");
        reject(noRook, move("e1g1"));
        var rookUnderAttack = game("r6k/8/8/8/8/8/8/R3K3 w Q - 0 1");
        play(rookUnderAttack, "e1c1");
    }

    @Test
    void castlingRightsDoNotReturnAfterMovingKingOrRook() {
        var state = game("6k1/8/8/8/8/8/8/R3K2R w KQ - 0 1");
        var rookReturned = play(state, "h1h2", "g8g7", "h2h1", "g7g8");
        assertEquals(Set.of(CastlingRight.WHITE_LONG), rookReturned.position().castlingRights());
        reject(rookReturned, move("e1g1"));
        play(rookReturned, "e1c1");

        var kingReturned = play(state, "e1e2", "g8g7", "e2e1", "g7g8");
        assertTrue(kingReturned.position().castlingRights().isEmpty());
        reject(kingReturned, move("e1g1"));
        reject(kingReturned, move("e1c1"));
    }

    @Test
    void captureOfTheHomeRookRevokesOnlyItsCastlingRight() {
        var state = game("6k1/8/8/8/8/8/1b6/R3K2R b KQ - 0 1");
        var next = play(state, "b2a1");
        assertEquals(Set.of(CastlingRight.WHITE_SHORT), next.position().castlingRights());
        reject(next, move("e1c1"));
    }

    @Test
    void enPassantIsARealCaptureRecordedAtThePawnLandingSquare() {
        var before = play(ENGINE.newGame(), "e2e4", "a7a6", "e4e5", "d7d5");
        var option = ENGINE.legalActions(before).stream()
                .filter(candidate -> candidate.move().equals(move("e5d6")))
                .findFirst().orElseThrow();
        assertTrue(option.capture());
        var next = play(before, "e5d6");
        assertEquals(new Piece(Type.PAWN, Color.WHITE), next.position().pieceAt(square("d6")).orElseThrow());
        assertTrue(next.position().pieceAt(square("d5")).isEmpty());
        var capture = next.history().getLast().capture().orElseThrow();
        assertEquals(square("d5"), capture.square());
        assertEquals(new Piece(Type.PAWN, Color.BLACK), capture.piece());
        assertEquals(0, next.position().quietHalfTurns());
        assertTrue(next.position().enPassant().isEmpty());
        assertTrue(before.position().pieceAt(square("d5")).isPresent());
    }

    @Test
    void blackCanCaptureEnPassantAndTheRightExpiresAfterAnInterveningMove() {
        var state = game("4k3/8/8/8/3p4/8/4P3/4K3 w - - 0 1");
        var before = play(state, "e2e4");
        var next = play(before, "d4e3");
        assertEquals(square("e4"), next.history().getLast().capture().orElseThrow().square());

        var expired = play(before, "e8d8", "e1d1");
        assertTrue(expired.position().enPassant().isEmpty());
        reject(expired, move("d4e3"));
    }

    @Test
    void enPassantCannotOpenARookLineToTheCapturingKing() {
        var state = game("k7/8/8/K4pPr/8/8/8/8 w - f6 0 1");
        assertTrue(state.checkedKing().isEmpty());
        reject(state, move("g5f6"));
        assertFalse(destinations(state, "g5").contains("f6"));
        play(state, "g5g6");
    }

    @ParameterizedTest
    @EnumSource(value = Type.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void allFourPromotionsAreGeneratedAndCommittedAsOneMove(Type type) {
        var state = game("1r5k/P7/8/8/8/8/8/7K w - - 17 1");
        for (String target : new String[]{"a8", "b8"}) {
            Move move = new Move(square("a7"), square(target), type);
            assertTrue(ENGINE.legalActions(state).stream().anyMatch(option -> option.move().equals(move)));
            var next = play(state, move);
            assertEquals(new Piece(type, Color.WHITE), next.position().pieceAt(square(target)).orElseThrow());
            assertEquals(type, next.history().getFirst().move().promotion().orElseThrow());
            assertEquals(Type.PAWN, next.history().getFirst().piece().type());
            assertEquals(target.equals("b8"), next.history().getFirst().capture().isPresent());
            assertEquals(Color.BLACK, next.position().activeColor());
            assertEquals(0, next.position().quietHalfTurns());
            assertTrue(next.position().enPassant().isEmpty());
        }
    }

    @Test
    void promotionRequiresAnExplicitAllowedPieceAndWorksForBlack() {
        var state = game("k7/8/8/8/8/8/7p/K7 b - - 0 1");
        reject(state, move("h2h1"));
        reject(state, new Move(square("h2"), square("h1"), Type.KING));
        reject(state, new Move(square("h2"), square("h1"), Type.PAWN));
        var next = play(state, new Move(square("h2"), square("h1"), Type.ROOK));
        assertEquals(new Piece(Type.ROOK, Color.BLACK), next.position().pieceAt(square("h1")).orElseThrow());
        assertEquals(square("a1"), next.checkedKing().orElseThrow());
    }
}
