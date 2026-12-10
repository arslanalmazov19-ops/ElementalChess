package com.elementalchess.engine;

import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InitialPositionTest {
    @Test
    void placesBothSidesOnTheirHomeRanks() {
        Position position = new GameEngine().initialPosition();

        assertEquals(32, position.pieces().size());
        assertBackRank(position, Color.WHITE, 0);
        assertBackRank(position, Color.BLACK, 7);
        for (int file = 0; file < Position.SIZE; file++) {
            assertEquals(new Piece(Type.PAWN, Color.WHITE),
                    position.pieceAt(new Square(file, 1)).orElseThrow());
            assertEquals(new Piece(Type.PAWN, Color.BLACK),
                    position.pieceAt(new Square(file, 6)).orElseThrow());
        }
    }

    @Test
    void positionCopiesItsInputAndExposesAnImmutableMap() {
        Square square = new Square(0, 0);
        Piece rook = new Piece(Type.ROOK, Color.WHITE);
        Map<Square, Piece> pieces = new HashMap<>();
        pieces.put(square, rook);

        Position position = new Position(pieces);
        pieces.clear();

        assertEquals(rook, position.pieceAt(square).orElseThrow());
        assertTrue(position.pieceAt(new Square(1, 0)).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> position.pieces().clear());
    }

    private static void assertBackRank(Position position, Color color, int rank) {
        Type[] expected = {Type.ROOK, Type.KNIGHT, Type.BISHOP, Type.QUEEN,
                Type.KING, Type.BISHOP, Type.KNIGHT, Type.ROOK};
        for (int file = 0; file < expected.length; file++) {
            assertEquals(new Piece(expected[file], color),
                    position.pieceAt(new Square(file, rank)).orElseThrow());
        }
    }
}
