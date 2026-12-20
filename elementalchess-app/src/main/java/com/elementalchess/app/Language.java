package com.elementalchess.app;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.Piece;

public enum Language {
    RU, EN;

    public String text(String russian, String english) {
        return this == EN ? english : russian;
    }

    public String side(Piece.Color color) {
        return color == Piece.Color.WHITE ? text("Белые", "White") : text("Чёрные", "Black");
    }

    public String piece(Piece.Type type) {
        return switch (type) {
            case KING -> text("Король", "King");
            case QUEEN -> text("Ферзь", "Queen");
            case ROOK -> text("Ладья", "Rook");
            case BISHOP -> text("Слон", "Bishop");
            case KNIGHT -> text("Конь", "Knight");
            case PAWN -> text("Пешка", "Pawn");
        };
    }

    public String ability(Ability ability) {
        return text(switch (ability) {
            case ROYAL_SHIELD -> "Королевский щит";
            case TELEPORTATION -> "Телепортация";
            case PIERCING_STRIKE -> "Пронзающий удар";
            case ICE_FREEZE -> "Ледяная заморозка";
            case DOUBLE_JUMP -> "Двойной прыжок";
            case FIRE_DASH -> "Огненный рывок";
            case SELF_THAW -> "Самооттаивание";
        }, ability.displayName());
    }
}
