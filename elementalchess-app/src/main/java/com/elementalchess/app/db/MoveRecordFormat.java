package com.elementalchess.app.db;

import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Position.Square;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Version-one record uses named fields of enum values, coordinates and match-local IDs. */
final class MoveRecordFormat {
    private MoveRecordFormat() { }

    static String encode(MoveRecord value) {
        List<String> fields = new ArrayList<>();
        put(fields, "origin", value.origin().notation());
        put(fields, "piece", value.piece().type());
        value.pieceId().ifPresent(id -> put(fields, "piece_id", id.value()));
        value.movement().ifPresent(move -> putMove(fields, "move", move));
        value.castling().ifPresent(right -> put(fields, "castling", right));
        value.capture().ifPresent(capture -> {
            put(fields, "capture_at", capture.square().notation());
            put(fields, "capture_piece", capture.piece().type());
            put(fields, "capture_side", capture.piece().color());
            capture.pieceId().ifPresent(id -> put(fields, "capture_id", id.value()));
        });
        value.abilityAction().ifPresent(ability -> {
            put(fields, "ability", ability.ability());
            put(fields, "caster", ability.caster().value());
            put(fields, "target", ability.target().notation());
            ability.intermediate().ifPresent(square -> put(fields, "intermediate", square.notation()));
            ability.followUp().ifPresent(square -> put(fields, "follow_up", square.notation()));
            ability.promotion().ifPresent(type -> put(fields, "ability_promotion", type));
        });
        value.impact().ifPresent(impact -> {
            put(fields, "impact", impact.kind());
            put(fields, "shield_at", impact.shieldSquare().notation());
            impact.attemptedMove().ifPresent(move -> putMove(fields, "attempted", move));
        });
        if (!value.expiredShields().isEmpty()) {
            put(fields, "expired_shields", value.expiredShields().stream().map(Square::notation).collect(Collectors.joining(",")));
        }
        return String.join("\n", fields);
    }

    private static void putMove(List<String> fields, String name, Move move) {
        put(fields, name, move.from().notation() + "–" + move.to().notation());
        move.promotion().ifPresent(type -> put(fields, name + "_promotion", type));
    }

    private static void put(List<String> fields, String key, Object value) {
        fields.add(key + "=" + value);
    }
}
