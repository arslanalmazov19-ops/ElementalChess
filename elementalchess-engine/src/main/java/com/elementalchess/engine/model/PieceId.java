package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Position.Square;

/** Identity local to one game, allocated once from a piece's starting square. */
public record PieceId(int value) {
    public PieceId {
        if (value < 0) {
            throw new IllegalArgumentException("Negative piece ID");
        }
    }

    public static PieceId startingAt(Square square) {
        return new PieceId(square.rank() * Position.SIZE + square.file());
    }
}
