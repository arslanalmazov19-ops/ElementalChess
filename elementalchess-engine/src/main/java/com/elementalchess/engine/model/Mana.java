package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Color;

import java.util.Objects;
import java.util.Optional;

public record Mana(int white, int black) {
    public static final int INITIAL = 5;
    public static final int MAXIMUM = 10;
    public static final int REGENERATION = 1;

    public Mana {
        if (white < 0 || white > MAXIMUM || black < 0 || black > MAXIMUM) {
            throw new IllegalArgumentException("Mana must be between 0 and " + MAXIMUM);
        }
    }

    public static Mana initial() {
        return new Mana(INITIAL, INITIAL);
    }

    public int balance(Color color) {
        return switch (color) {
            case WHITE -> white;
            case BLACK -> black;
        };
    }

    public Mana regenerate(Color incoming) {
        return withBalance(incoming, Math.min(MAXIMUM, balance(incoming) + REGENERATION));
    }

    public Optional<Mana> spend(Color owner, int amount) {
        Objects.requireNonNull(owner);
        if (amount < 0) {
            throw new IllegalArgumentException("Negative mana cost");
        }
        int available = balance(owner);
        return amount <= available ? Optional.of(withBalance(owner, available - amount)) : Optional.empty();
    }

    private Mana withBalance(Color color, int amount) {
        return switch (color) {
            case WHITE -> new Mana(amount, black);
            case BLACK -> new Mana(white, amount);
        };
    }
}
