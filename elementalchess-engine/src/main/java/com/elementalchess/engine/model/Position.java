package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Color;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Immutable ordinary board and turn data, also used by classical move generation. */
public record Position(Map<Square, Piece> pieces, Color activeColor, Set<CastlingRight> castlingRights,
                       Optional<EnPassantRight> enPassant, int quietHalfTurns) {
    public static final int SIZE = 8;

    public Position {
        pieces = Map.copyOf(pieces);
        Objects.requireNonNull(activeColor);
        castlingRights = Set.copyOf(castlingRights);
        Objects.requireNonNull(enPassant);
        if (quietHalfTurns < 0) {
            throw new IllegalArgumentException("Negative quiet half-turn count");
        }
    }

    public Position(Map<Square, Piece> pieces) {
        this(pieces, Color.WHITE, Set.of(), Optional.empty(), 0);
    }

    public Optional<Piece> pieceAt(Square square) {
        return Optional.ofNullable(pieces.get(Objects.requireNonNull(square)));
    }

    public record EnPassantRight(Square landing, Square crossed) {
        public EnPassantRight {
            Objects.requireNonNull(landing);
            Objects.requireNonNull(crossed);
        }
    }

    /** File 0 is a and rank 0 is 1. */
    public record Square(int file, int rank) {
        public Square {
            Objects.checkIndex(file, SIZE);
            Objects.checkIndex(rank, SIZE);
        }

        public String notation() {
            return Character.toString('a' + file) + (rank + 1);
        }
    }
}
