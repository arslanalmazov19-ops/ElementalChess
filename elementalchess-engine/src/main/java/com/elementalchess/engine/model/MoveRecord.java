package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Position.Square;

import java.util.List;
import java.util.Optional;

public record MoveRecord(Square origin, Optional<Move> movement, Piece piece, Optional<Capture> capture,
                         Optional<CastlingRight> castling, Optional<PieceId> pieceId,
                         Optional<AbilityAction> abilityAction, Optional<Impact> impact, List<Square> expiredShields) {
    public MoveRecord {
        expiredShields = List.copyOf(expiredShields);
    }

    public MoveRecord(Square origin, Optional<Move> movement, Piece piece, Optional<Capture> capture,
                      Optional<CastlingRight> castling, Optional<PieceId> pieceId,
                      Optional<AbilityAction> abilityAction, Optional<Impact> impact) {
        this(origin, movement, piece, capture, castling, pieceId, abilityAction, impact, List.of());
    }

    public MoveRecord withExpiredShields(List<Square> squares) {
        return squares.isEmpty() ? this : new MoveRecord(origin, movement, piece, capture, castling, pieceId,
                abilityAction, impact, squares);
    }
    public MoveRecord(Square origin, Optional<Move> movement, Piece piece, Optional<Capture> capture,
                      Optional<CastlingRight> castling, Optional<PieceId> pieceId,
                      Optional<AbilityAction> abilityAction) {
        this(origin, movement, piece, capture, castling, pieceId, abilityAction, Optional.empty());
    }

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
        return abilityAction.<Action>map(cast -> cast)
                .orElseGet(() -> impact.flatMap(Impact::attemptedMove).orElseGet(this::move));
    }

    public record Impact(Kind kind, Square shieldSquare, Optional<Move> attemptedMove) {
        public enum Kind { COLLISION, SHIELD_BROKEN }
    }

    public record Capture(Square square, Piece piece, Optional<PieceId> pieceId) {
        public Capture(Square square, Piece piece) {
            this(square, piece, Optional.empty());
        }
    }
}
