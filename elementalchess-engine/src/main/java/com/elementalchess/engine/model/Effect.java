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
        if (createdAt < 0 || createdAt > Long.MAX_VALUE - kind.duration) {
            throw new IllegalArgumentException("Invalid creation half-turn");
        }
    }

    public long expiresAt() {
        return createdAt + kind.duration;
    }

    public long remainingHalfTurns(long halfTurn) {
        return Math.max(0, expiresAt() - halfTurn);
    }

    /** Remaining turns of the side that can hit the shield or is affected by Freeze/Stun. */
    public int remainingOpponentTurns(long halfTurn, Color activeColor) {
        long remaining = remainingHalfTurns(halfTurn);
        return (int) (remaining / 2 + (activeColor != owner ? remaining % 2 : 0));
    }

    public enum Kind {
        SHIELD(4),
        FREEZE(2),
        // The collision ends the current turn, then the attacker misses its next turn.
        STUN(3),
        // Explicit terrain in synthetic positions. No ability creates it in v3.
        STONE_WALL(2);

        private final int duration;

        Kind(int duration) {
            this.duration = duration;
        }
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
