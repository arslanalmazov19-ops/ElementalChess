package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;

import java.util.List;

public record AbilityStatus(Ability ability, int remainingCooldown, List<Reason> reasons) {
    public AbilityStatus {
        reasons = List.copyOf(reasons);
    }

    public boolean available() {
        return reasons.isEmpty();
    }

    public enum Reason {
        NOT_IMPLEMENTED,
        GAME_OVER,
        WRONG_TURN,
        INSUFFICIENT_MANA,
        COOLDOWN,
        FROZEN,
        STUNNED,
        NO_LEGAL_TARGETS
    }
}
