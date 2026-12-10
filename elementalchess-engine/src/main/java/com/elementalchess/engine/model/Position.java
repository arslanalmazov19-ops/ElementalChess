package com.elementalchess.engine.model;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable board snapshot. Only occupied squares are stored. */
public record Position(Map<Square, Piece> pieces) {
    public static final int SIZE = 8;

    public Position {
        pieces = Map.copyOf(pieces);
    }

    public Optional<Piece> pieceAt(Square square) {
        return Optional.ofNullable(pieces.get(Objects.requireNonNull(square)));
    }

    /** File 0 is a and rank 0 is 1. */
    public record Square(int file, int rank) {
        public Square {
            Objects.checkIndex(file, SIZE);
            Objects.checkIndex(rank, SIZE);
        }
    }
}
