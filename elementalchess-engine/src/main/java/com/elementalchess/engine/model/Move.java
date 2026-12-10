package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position.Square;

import java.util.Objects;
import java.util.Optional;

public record Move(Square from, Square to, Optional<Type> promotion) implements Action {
    public Move {
        Objects.requireNonNull(from);
        Objects.requireNonNull(to);
        Objects.requireNonNull(promotion);
    }

    public Move(Square from, Square to) {
        this(from, to, Optional.empty());
    }

    public Move(Square from, Square to, Type promotion) {
        this(from, to, Optional.of(promotion));
    }
}
