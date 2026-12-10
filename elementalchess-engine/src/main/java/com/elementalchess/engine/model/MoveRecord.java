package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Position.Square;

import java.util.Optional;

public record MoveRecord(Square origin, Optional<Move> movement, Piece piece, Optional<Capture> capture,
                         Optional<CastlingRight> castling, Optional<PieceId> pieceId,
                         Optional<AbilityAction> abilityAction) {
    public MoveRecord(Move move, Piece piece, Optional<Capture> capture, Optional<CastlingRight> castling,
                      Optional<PieceId> pieceId, Optional<AbilityAction> abilityAction) {
        this(move.from(), Optional.of(move), piece, capture, castling, pieceId, abilityAction);
    }

    public MoveRecord(Move move, Piece piece, Optional<Capture> capture, Optional<CastlingRight> castling) {
        this(move, piece, capture, castling, Optional.empty());
    }

    public MoveRecord(Move move, Piece piece, Optional<Capture> capture, Optional<CastlingRight> castling,
                      Optional<PieceId> pieceId) {
        this(move, piece, capture, castling, pieceId, Optional.empty());
    }

    public static MoveRecord stationary(Square origin, Piece piece, AbilityAction ability) {
        return new MoveRecord(origin, Optional.empty(), piece, Optional.empty(), Optional.empty(),
                Optional.of(ability.caster()), Optional.of(ability));
    }

    /** For histories of moving actions. Use movement() when the history can include stationary casts. */
    public Move move() {
        return movement.orElseThrow();
    }

    public Action action() {
        return abilityAction.isPresent() ? abilityAction.orElseThrow() : move();
    }

    public record Capture(Square square, Piece piece, Optional<PieceId> pieceId) {
        public Capture(Square square, Piece piece) {
            this(square, piece, Optional.empty());
        }
    }
}
