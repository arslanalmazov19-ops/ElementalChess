package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.ReadyPosition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class PieceIdentityTest {
    @Test
    void assignsAll32PlayersUniqueIdsInAnImmutableMap() {
        var ready = ENGINE.newGame().readyPosition();
        assertEquals(ready.board().pieces().keySet(), ready.pieceIds().keySet());
        assertEquals(32, new HashSet<>(ready.pieceIds().values()).size());
        assertThrows(UnsupportedOperationException.class, () -> ready.pieceIds().clear());
    }

    @Test
    void movingCarriesTheIdAndRecordsItWithoutChangingThePreviousSnapshot() {
        var before = ENGINE.newGame();
        PieceId pawn = id(before, "e2");
        var next = play(before, "e2e4");
        assertEquals(pawn, id(next, "e4"));
        assertEquals(pawn, next.readyPosition().enPassantPawn().orElseThrow());
        assertEquals(pawn, next.history().getFirst().pieceId().orElseThrow());
        assertTrue(next.readyPosition().pieceIdAt(square("e2")).isEmpty());
        assertEquals(pawn, id(before, "e2"));
    }

    @ParameterizedTest
    @CsvSource({
            "w,e1g1,h1,f1", "w,e1c1,a1,d1", "b,e8g8,h8,f8", "b,e8c8,a8,d8"
    })
    void castlingPreservesBothIds(String side, String castle, String rookFrom, String rookTo) {
        var state = game("r3k2r/8/8/8/8/8/8/R3K2R " + side + " KQkq - 0 1");
        Move move = move(castle);
        PieceId king = state.readyPosition().pieceIdAt(move.from()).orElseThrow();
        PieceId rook = id(state, rookFrom);
        var next = play(state, move);
        assertEquals(king, next.readyPosition().pieceIdAt(move.to()).orElseThrow());
        assertEquals(rook, id(next, rookTo));
        assertTrue(next.readyPosition().pieceIdAt(move.from()).isEmpty());
        assertTrue(next.readyPosition().pieceIdAt(square(rookFrom)).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Type.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void promotionIncludingCaptureRetainsThePawnIdAndUsesTheNewType(Type type) {
        var before = game("1r5k/P7/8/8/8/8/8/7K w - - 0 1");
        PieceId pawn = id(before, "a7");
        PieceId rook = id(before, "b8");
        for (String destination : new String[]{"a8", "b8"}) {
            var next = play(before, new Move(square("a7"), square(destination), type));
            assertEquals(pawn, id(next, destination));
            assertEquals(Ability.forPiece(type), ENGINE.inspectAbility(next, pawn).orElseThrow().ability());
            if (destination.equals("b8")) {
                assertEquals(rook, next.history().getLast().capture().orElseThrow().pieceId().orElseThrow());
                assertTrue(next.readyPosition().squareOf(rook).isEmpty());
                assertTrue(ENGINE.inspectAbility(next, rook).isEmpty());
                var request = new AbilityAction(rook, Ability.PIERCING_STRIKE, square("b7"));
                assertEquals(MoveResult.Status.ILLEGAL_MOVE, ENGINE.submit(next, request).status());
            }
        }
    }

    @Test
    void promotedRookCannotUseTheOriginalRooksRightEvenInASeedWithAStaleRight() {
        var start = game("7k/P7/8/8/8/8/8/4K3 w - - 0 1");
        PieceId pawn = id(start, "a7");
        var promoted = play(start, new Move(square("a7"), square("a8"), Type.ROOK));
        var returned = play(promoted, "h8h7", "a8a1", "h7h8");
        assertEquals(pawn, id(returned, "a1"));
        assertTrue(returned.position().castlingRights().isEmpty());
        reject(returned, move("e1c1"));

        var ready = returned.readyPosition();
        var board = new Position(ready.board().pieces(), ready.board().activeColor(),
                Set.of(CastlingRight.WHITE_LONG), ready.board().enPassant(), ready.board().quietHalfTurns());
        var stale = new ReadyPosition(board, ready.pieceIds(), ready.enPassantPawn(), ready.magic(), ready.halfTurn());
        assertFalse(stale.hasOriginalCastlingPieces(CastlingRight.WHITE_LONG));
        reject(ENGINE.newGame(stale), move("e1c1"));
    }

    @Test
    void enPassantRemovesTheIdOfThePawnThatActuallyAdvanced() {
        var before = play(ENGINE.newGame(), "e2e4", "a7a6", "e4e5", "d7d5");
        PieceId target = id(before, "d5");
        PieceId mover = id(before, "e5");
        assertEquals(target, before.readyPosition().enPassantPawn().orElseThrow());
        var next = play(before, "e5d6");
        assertEquals(mover, id(next, "d6"));
        assertEquals(target, next.history().getLast().capture().orElseThrow().pieceId().orElseThrow());
        assertTrue(next.readyPosition().squareOf(target).isEmpty());
        assertTrue(next.readyPosition().enPassantPawn().isEmpty());
    }
}
