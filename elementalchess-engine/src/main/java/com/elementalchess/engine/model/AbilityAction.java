package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position.Square;

import java.util.Objects;
import java.util.Optional;

/** A complete request shape, including the extra landing or promotion when needed. */
public record AbilityAction(PieceId caster, Ability ability, Square target,
                            Optional<Square> intermediate, Optional<Type> promotion,
                            Optional<Square> followUp) implements Action {
    public AbilityAction {
        Objects.requireNonNull(caster);
        Objects.requireNonNull(ability);
        Objects.requireNonNull(target);
        Objects.requireNonNull(intermediate);
        Objects.requireNonNull(promotion);
        Objects.requireNonNull(followUp);
    }

    public AbilityAction(PieceId caster, Ability ability, Square target, Optional<Square> intermediate,
                         Optional<Type> promotion) {
        this(caster, ability, target, intermediate, promotion, Optional.empty());
    }

    public AbilityAction(PieceId caster, Ability ability, Square target) {
        this(caster, ability, target, Optional.empty(), Optional.empty());
    }

    public Optional<Square> firstSelection() {
        return followUp.isPresent() ? Optional.of(target) : intermediate;
    }

    public Square finalSelection() {
        return followUp.orElse(target);
    }
}
