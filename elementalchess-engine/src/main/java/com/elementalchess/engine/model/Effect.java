package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position.Square;

import java.util.Objects;

/** The creation half-turn is the caster's ready state, before its action is committed. */
public record Effect(Kind kind, Color owner, Target target, long createdAt) {
    public Effect {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(owner);
        Objects.requireNonNull(target);
        if ((kind == Kind.STONE_WALL) != (target instanceof CellTarget)) {
            throw new IllegalArgumentException("Invalid target type for " + kind);
        }
        if (createdAt < 0 || createdAt > Long.MAX_VALUE - 2) {
            throw new IllegalArgumentException("Invalid creation half-turn");
        }
    }

    public long expiresAt() {
        return createdAt + 2;
    }

    public enum Kind {
        SHIELD, FREEZE, STONE_WALL
    }

    public sealed interface Target permits PieceTarget, CellTarget {
    }

    public record PieceTarget(PieceId id) implements Target {
        public PieceTarget {
            Objects.requireNonNull(id);
        }
    }

    public record CellTarget(Square square) implements Target {
        public CellTarget {
            Objects.requireNonNull(square);
        }
    }
}
