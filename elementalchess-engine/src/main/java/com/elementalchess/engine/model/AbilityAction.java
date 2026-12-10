package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position.Square;

import java.util.Objects;
import java.util.Optional;

/** A complete request shape, including the extra landing or promotion when needed. */
public record AbilityAction(PieceId caster, Ability ability, Square target,
                            Optional<Square> intermediate, Optional<Type> promotion) implements Action {
    public AbilityAction {
        Objects.requireNonNull(caster);
        Objects.requireNonNull(ability);
        Objects.requireNonNull(target);
        Objects.requireNonNull(intermediate);
        Objects.requireNonNull(promotion);
    }

    public AbilityAction(PieceId caster, Ability ability, Square target) {
        this(caster, ability, target, Optional.empty(), Optional.empty());
    }
}
