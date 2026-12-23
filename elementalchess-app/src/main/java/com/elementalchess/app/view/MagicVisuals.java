package com.elementalchess.app.view;

import com.elementalchess.app.Language;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.Piece;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;

public final class MagicVisuals {
    private static final Color FIRE = Color.web("#F18B49");
    private static final Color JUMP = Color.web("#6ACBA2");
    private static final Color TELEPORT = Color.web("#B38AE8");
    private static final Color ETHER = Color.web("#A6DCE6");
    private static final Color ICE = Color.web("#64C9F5");
    private static final Color SHIELD = Color.web("#E4BA55");

    private MagicVisuals() {
    }

    public static Color color(Ability ability) {
        return switch (ability) {
            case FIRE_DASH, SELF_THAW -> FIRE;
            case DOUBLE_JUMP -> JUMP;
            case TELEPORTATION -> TELEPORT;
            case PIERCING_STRIKE -> ETHER;
            case ICE_FREEZE -> ICE;
            case ROYAL_SHIELD -> SHIELD;
        };
    }

    public static String description(Ability ability, Language language) {
        if (language == Language.EN) {
            return switch (ability) {
                case FIRE_DASH -> "Advance the pawn two empty squares.";
                case SELF_THAW -> "Thaw this pawn. Stay in place or make a legal forward move.";
                case DOUBLE_JUMP -> "Two knight jumps. Capture only on the second landing.";
                case TELEPORTATION -> "Teleport the queen to an empty square within two squares.";
                case PIERCING_STRIKE -> "Pass through one ally in a straight line to capture.";
                case ICE_FREEZE -> "Freeze a target diagonally, then stay or move with the bishop. Against a shield, shatter it and stay.";
                case ROYAL_SHIELD -> "Absorb one strike within two opposing turns. Ends on movement or casting.";
            };
        }
        return switch (ability) {
            case FIRE_DASH -> "Рывок пешки на две свободные клетки вперёд.";
            case SELF_THAW -> "Пешка снимает свою заморозку. Можно остаться или сходить вперёд по обычным правилам.";
            case DOUBLE_JUMP -> "Два прыжка коня. Взятие на второй посадке.";
            case TELEPORTATION -> "Перенос ферзя на свободную клетку в радиусе двух клеток.";
            case PIERCING_STRIKE -> "Прорыв по прямой через одну союзную фигуру со взятием.";
            case ICE_FREEZE -> "Заморозьте цель по диагонали, затем останьтесь или сходите слоном. Разбивает щит на месте.";
            case ROYAL_SHIELD -> "Поглощает один удар за два хода соперника. Спадает при движении или применении магии.";
        };
    }

    public static void drawSymbol(Canvas canvas, Ability ability, Piece.Color side) {
        var graphics = canvas.getGraphicsContext2D();
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        double size = Math.min(width, height);
        graphics.clearRect(0, 0, width, height);
        PieceSprites.draw(graphics, new Piece(ability.pieceType(), side), (width - size) / 2, (height - size) / 2, size);
    }
}
