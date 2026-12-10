package com.elementalchess.engine.model;

/** The type and color of an occupied square. ReadyPosition tracks its identity in a game. */
public record Piece(Type type, Color color) {
    public enum Type {
        KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN
    }

    public enum Color {
        WHITE, BLACK;

        public Color opponent() {
            return this == WHITE ? BLACK : WHITE;
        }

        public int homeRank() {
            return this == WHITE ? 0 : Position.SIZE - 1;
        }

        public int pawnStep() {
            return this == WHITE ? 1 : -1;
        }
    }
}
