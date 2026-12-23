package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Type;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum Ability {
    ROYAL_SHIELD(Type.KING, "Royal Shield", 3, 4),
    TELEPORTATION(Type.QUEEN, "Teleportation", 5, 5),
    PIERCING_STRIKE(Type.ROOK, "Piercing Strike", 3, 4),
    ICE_FREEZE(Type.BISHOP, "Ice Freeze", 4, 4),
    DOUBLE_JUMP(Type.KNIGHT, "Double Jump", 4, 4),
    FIRE_DASH(Type.PAWN, "Fire Dash", 2, 3),
    SELF_THAW(Type.PAWN, "Self Thaw", 2, 3);

    private static final Map<Type, Ability> BY_PIECE = Arrays.stream(values())
            .filter(ability -> ability != SELF_THAW)
            .collect(Collectors.toUnmodifiableMap(Ability::pieceType, Function.identity()));

    private final Type pieceType;
    private final String displayName;
    private final int manaCost;
    private final int cooldown;

    Ability(Type pieceType, String displayName, int manaCost, int cooldown) {
        this.pieceType = pieceType;
        this.displayName = displayName;
        this.manaCost = manaCost;
        this.cooldown = cooldown;
    }

    public static Ability forPiece(Type pieceType) {
        return BY_PIECE.get(pieceType);
    }

    public Type pieceType() {
        return pieceType;
    }

    public String displayName() {
        return displayName;
    }

    public int manaCost() {
        return manaCost;
    }

    public int cooldown() {
        return cooldown;
    }
}
