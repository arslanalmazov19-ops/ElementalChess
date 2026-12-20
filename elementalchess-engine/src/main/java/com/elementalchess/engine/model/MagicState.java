package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Effect.CellTarget;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.Effect.PieceTarget;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position.Square;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public record MagicState(Mana mana, Map<PieceId, Integer> cooldowns, Set<Effect> effects) {
    public static final MagicState CLASSIC = new MagicState(new Mana(0, 0), Map.of(), Set.of());
    public MagicState {
        Objects.requireNonNull(mana);
        cooldowns = Map.copyOf(cooldowns);
        if (cooldowns.values().stream().anyMatch(turns -> turns <= 0)) {
            throw new IllegalArgumentException("Store only positive cooldowns");
        }
        effects = Set.copyOf(effects);
        if (effects.stream().map(effect -> Map.entry(effect.kind(), effect.target())).distinct().count() != effects.size()) {
            throw new IllegalArgumentException("Duplicate effect on the same target");
        }
    }

    public static MagicState opening() {
        return new MagicState(Mana.initial(), Map.of(), Set.of());
    }

    public int cooldown(PieceId id) {
        return cooldowns.getOrDefault(id, 0);
    }

    public MagicState afterPromotion(PieceId id) {
        if (cooldown(id) >= 1) return this;
        var updated = new HashMap<>(cooldowns);
        updated.put(id, 1);
        return new MagicState(mana, updated, effects);
    }

    public boolean affects(Kind kind, PieceId id) {
        return effects.stream().anyMatch(effect -> effect.kind() == kind
                && effect.target() instanceof PieceTarget target && target.id().equals(id));
    }

    public boolean immobilized(PieceId id) {
        return affects(Kind.FREEZE, id) || affects(Kind.STUN, id);
    }

    public MagicState removeEffect(Kind kind, PieceId id) {
        if (!affects(kind, id)) {
            return this;
        }
        var target = new PieceTarget(id);
        return new MagicState(mana, cooldowns, retaining(effect -> effect.kind() != kind || !effect.target().equals(target)));
    }

    public Set<Square> walls() {
        if (effects.isEmpty()) {
            return Set.of();
        }
        return effects.stream()
                .filter(effect -> effect.target() instanceof CellTarget)
                .map(effect -> ((CellTarget) effect.target()).square())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Prepares resource changes for a candidate, independently of ability geometry or effects. */
    public Optional<MagicState> reserveCast(Color owner, PieceId caster, Ability ability) {
        if (cooldown(caster) > 0) {
            return Optional.empty();
        }
        return mana.spend(owner, ability.manaCost()).map(remaining -> {
            var updated = new HashMap<>(cooldowns);
            updated.put(caster, ability.cooldown());
            return new MagicState(remaining, updated, effects);
        });
    }

    public Optional<MagicState> addEffect(Effect effect) {
        if (effects.stream().anyMatch(active -> active.kind() == effect.kind() && active.target().equals(effect.target()))) {
            return Optional.empty();
        }
        var updated = new HashSet<>(effects);
        updated.add(effect);
        return Optional.of(new MagicState(mana, cooldowns, updated));
    }

    public MagicState removeCaptured(PieceId captured) {
        var target = new PieceTarget(captured);
        var updated = new HashMap<>(cooldowns);
        updated.remove(captured);
        return new MagicState(mana, updated, retaining(effect -> !effect.target().equals(target)));
    }

    public MagicState tickOutgoing(MagicState before, Collection<PieceId> survivingOutgoing) {
        if (before.cooldowns().isEmpty()) {
            return this;
        }
        var updated = new HashMap<>(cooldowns);
        for (PieceId id : survivingOutgoing) {
            if (before.cooldown(id) > 0) {
                updated.computeIfPresent(id, (ignored, turns) -> turns > 1 ? turns - 1 : null);
            }
        }
        return new MagicState(mana, updated, effects);
    }

    public MagicState expireAt(long halfTurn) {
        if (effects.isEmpty()) {
            return this;
        }
        return new MagicState(mana, cooldowns, retaining(effect -> effect.expiresAt() > halfTurn));
    }

    public MagicState regenerate(Color incoming) {
        return new MagicState(mana.regenerate(incoming), cooldowns, effects);
    }

    private Set<Effect> retaining(Predicate<Effect> keep) {
        return effects.stream().filter(keep).collect(Collectors.toUnmodifiableSet());
    }
}
