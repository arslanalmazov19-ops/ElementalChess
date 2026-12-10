package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class GameEngine {
    private static final List<Type> BACK_RANK = List.of(
            Type.ROOK, Type.KNIGHT, Type.BISHOP, Type.QUEEN,
            Type.KING, Type.BISHOP, Type.KNIGHT, Type.ROOK);

    public Position initialPosition() {
        Map<Square, Piece> pieces = new HashMap<>();
        for (int file = 0; file < Position.SIZE; file++) {
            Type type = BACK_RANK.get(file);
            pieces.put(new Square(file, 0), new Piece(type, Color.WHITE));
            pieces.put(new Square(file, 1), new Piece(Type.PAWN, Color.WHITE));
            pieces.put(new Square(file, 6), new Piece(Type.PAWN, Color.BLACK));
            pieces.put(new Square(file, 7), new Piece(type, Color.BLACK));
        }
        return new Position(pieces);
    }
}
