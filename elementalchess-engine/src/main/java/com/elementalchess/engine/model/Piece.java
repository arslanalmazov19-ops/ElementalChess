package com.elementalchess.engine.model;

/** A piece's appearance on the initial board. */
public record Piece(Type type, Color color) {
    public enum Type {
        KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN
    }

    public enum Color {
        WHITE, BLACK
    }
}
