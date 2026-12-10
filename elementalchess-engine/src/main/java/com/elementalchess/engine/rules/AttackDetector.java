package com.elementalchess.engine.rules;

import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position.Square;

import java.util.Map;

public final class AttackDetector {
    private AttackDetector() {
    }

    public static Square kingSquare(Map<Square, Piece> pieces, Color color) {
        return pieces.entrySet().stream()
                .filter(entry -> entry.getValue().type() == Type.KING && entry.getValue().color() == color)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Missing king for " + color));
    }

    public static boolean isAttacked(Map<Square, Piece> pieces, Square target, Color attacker) {
        for (var entry : pieces.entrySet()) {
            if (entry.getValue().color() == attacker && attacks(pieces, entry.getValue(), entry.getKey(), target)) {
                return true;
            }
        }
        return false;
    }

    // Attack geometry also applies to pinned pieces and to defended, occupied squares.
    static boolean attacks(Map<Square, Piece> pieces, Piece piece, Square from, Square to) {
        int fileDelta = to.file() - from.file();
        int rankDelta = to.rank() - from.rank();
        if (fileDelta == 0 && rankDelta == 0) {
            return false;
        }
        int files = Math.abs(fileDelta);
        int ranks = Math.abs(rankDelta);
        return switch (piece.type()) {
            case PAWN -> files == 1 && rankDelta == piece.color().pawnStep();
            case KNIGHT -> files * ranks == 2;
            case KING -> Math.max(files, ranks) == 1;
            case BISHOP -> files == ranks && clearPath(pieces, from, to);
            case ROOK -> (files == 0 || ranks == 0) && clearPath(pieces, from, to);
            case QUEEN -> (files == 0 || ranks == 0 || files == ranks) && clearPath(pieces, from, to);
        };
    }

    private static boolean clearPath(Map<Square, Piece> pieces, Square from, Square to) {
        int fileStep = Integer.compare(to.file(), from.file());
        int rankStep = Integer.compare(to.rank(), from.rank());
        int file = from.file() + fileStep;
        int rank = from.rank() + rankStep;
        while (file != to.file() || rank != to.rank()) {
            if (pieces.containsKey(new Square(file, rank))) {
                return false;
            }
            file += fileStep;
            rank += rankStep;
        }
        return true;
    }
}
