package com.elementalchess.app.view;

import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;

import java.util.EnumMap;
import java.util.Map;

record MaterialSummary(Side white, Side black) {
    static MaterialSummary from(GameState state) {
        var whiteCaptures = new EnumMap<Type, Integer>(Type.class);
        var blackCaptures = new EnumMap<Type, Integer>(Type.class);
        for (var move : state.history()) {
            move.capture().ifPresent(capture -> (move.piece().color() == Color.WHITE ? whiteCaptures : blackCaptures)
                    .merge(capture.piece().type(), 1, Integer::sum));
        }
        int balance = state.position().pieces().values().stream().mapToInt(MaterialSummary::signedValue).sum();
        return new MaterialSummary(new Side(whiteCaptures, Math.max(balance, 0)),
                new Side(blackCaptures, Math.max(-balance, 0)));
    }

    private static int signedValue(Piece piece) {
        int value = switch (piece.type()) {
            case PAWN -> 1;
            case KNIGHT, BISHOP -> 3;
            case ROOK -> 5;
            case QUEEN -> 9;
            case KING -> 0;
        };
        return piece.color() == Color.WHITE ? value : -value;
    }

    record Side(Map<Type, Integer> captures, int advantage) {
        Side {
            captures = Map.copyOf(captures);
        }
    }
}
