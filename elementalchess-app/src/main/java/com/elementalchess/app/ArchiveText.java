package com.elementalchess.app;

import com.elementalchess.app.model.Archive;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece;

import java.util.Locale;

final class ArchiveText {
    private final Language language;

    ArchiveText(Language language) { this.language = language; }

    String text(String ru, String en) { return language.text(ru, en); }

    String mode(GameMode mode) {
        return mode == GameMode.CLASSIC ? text("Классические", "Classic") : text("Стихийные", "Elemental");
    }

    String result(Archive.Result result) {
        return switch (result) {
            case WHITE -> text("Победа белых", "White wins");
            case BLACK -> text("Победа чёрных", "Black wins");
            case DRAW -> text("Ничья", "Draw");
        };
    }

    String reason(Outcome outcome) {
        return switch (outcome) {
            case ONGOING -> text("В процессе", "In progress");
            case CHECKMATE -> text("Мат", "Checkmate");
            case STALEMATE -> text("Пат", "Stalemate");
            case BARE_KINGS -> text("Два короля", "Bare kings");
            case REPETITION -> text("Пятикратное повторение", "Fivefold repetition");
            case THREEFOLD_REPETITION -> text("Троекратное повторение", "Threefold repetition");
            case CLAIMED_REPETITION -> text("Заявление о повторении", "Repetition claim");
            case MUTUAL_AGREEMENT -> text("Соглашение", "Mutual agreement");
            case QUIET_LIMIT -> text("Лимит полуходов", "Half-move limit");
            case RESIGNATION -> text("Сдача", "Resignation");
        };
    }

    String history(Archive.Details details) {
        var output = new StringBuilder();
        for (var ply : details.moves()) {
            var side = language.side(ply.side());
            var action = ply.type() == Archive.ActionType.ABILITY ? text("Способность", "Ability") : text("Ход", "Move");
            output.append(ply.number()).append(". ").append(side).append(" · ").append(action).append('\n');
            ply.record().lines().forEach(line -> {
                var pair = line.split("=", 2);
                output.append("  ").append(attribute(pair[0])).append(": ").append(value(pair[1])).append('\n');
            });
        }
        if (details.moves().isEmpty()) output.append(text("Партию завершили без ходов.", "The match ended with no moves.")).append('\n');
        if (!details.drawEvents().isEmpty()) {
            output.append('\n').append(text("Предложения ничьей", "Draw offers")).append('\n');
            details.drawEvents().lines().forEach(line -> {
                var pair = line.split(":", 2);
                output.append("  ").append(value(pair[1])).append(" · ").append(value(pair[0])).append('\n');
            });
        }
        return output.toString();
    }

    private String attribute(String key) {
        return switch (key) {
            case "origin" -> text("Откуда", "Origin");
            case "piece" -> text("Фигура", "Piece");
            case "piece_id" -> text("Номер фигуры", "Piece ID");
            case "move" -> text("Перемещение", "Movement");
            case "move_promotion", "ability_promotion", "attempted_promotion" -> text("Превращение", "Promotion");
            case "castling" -> text("Рокировка", "Castling");
            case "capture_at" -> text("Клетка взятия", "Capture square");
            case "capture_piece" -> text("Взятая фигура", "Captured piece");
            case "capture_side" -> text("Цвет взятой фигуры", "Captured color");
            case "capture_id" -> text("Номер взятой фигуры", "Captured piece ID");
            case "ability" -> text("Способность", "Ability");
            case "caster" -> text("Номер применившей фигуры", "Caster ID");
            case "target" -> text("Цель", "Target");
            case "intermediate" -> text("Промежуточная клетка", "Intermediate square");
            case "follow_up" -> text("Продолжение", "Follow-up square");
            case "impact" -> text("Столкновение", "Impact");
            case "shield_at" -> text("Клетка щита", "Shield square");
            case "attempted" -> text("Предпринятый ход", "Attempted move");
            case "expired_shields" -> text("Истёкшие щиты", "Expired shields");
            default -> key;
        };
    }

    private String value(String value) {
        return switch (value) {
            case "WHITE", "BLACK" -> language.side(Piece.Color.valueOf(value));
            case "KING", "QUEEN", "ROOK", "BISHOP", "KNIGHT", "PAWN" -> language.piece(Piece.Type.valueOf(value));
            case "ROYAL_SHIELD", "TELEPORTATION", "PIERCING_STRIKE", "ICE_FREEZE", "DOUBLE_JUMP", "FIRE_DASH", "SELF_THAW" ->
                    language.ability(Ability.valueOf(value));
            case "COLLISION" -> text("Удар в щит", "Shield collision");
            case "SHIELD_BROKEN" -> text("Щит пробит", "Shield broken");
            case "OFFERED" -> text("Предложено", "Offered");
            case "DECLINED" -> text("Отклонено", "Declined");
            case "DECLINED_BY_MOVE" -> text("Отклонено ходом", "Declined by move");
            case "ACCEPTED" -> text("Принято", "Accepted");
            case "WHITE_SHORT" -> text("Короткая, белые", "White kingside");
            case "WHITE_LONG" -> text("Длинная, белые", "White queenside");
            case "BLACK_SHORT" -> text("Короткая, чёрные", "Black kingside");
            case "BLACK_LONG" -> text("Длинная, чёрные", "Black queenside");
            default -> value.equals(value.toUpperCase(Locale.ROOT)) ? value.replace('_', ' ') : value;
        };
    }
}
