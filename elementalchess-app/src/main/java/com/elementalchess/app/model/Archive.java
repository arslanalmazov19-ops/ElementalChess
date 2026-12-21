package com.elementalchess.app.model;

import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class Archive {
    private Archive() { }

    public enum Result { WHITE, BLACK, DRAW }
    public enum ActionType { MOVE, ABILITY }

    public record Fields(String title, String notes, String analysis) {
        public static final int TITLE_LIMIT = 120;
        public static final int PRIVATE_LIMIT = 16_000;

        public Fields {
            title = title.strip();
            if (title.isEmpty() || title.length() > TITLE_LIMIT || title.indexOf(0) >= 0) {
                throw new IllegalArgumentException("Invalid archive title");
            }
            if (notes.length() > PRIVATE_LIMIT || analysis.length() > PRIVATE_LIMIT) {
                throw new IllegalArgumentException("Private field exceeds archive limit");
            }
        }
    }

    public record Filter(String title, GameMode mode, Result result, LocalDate from, LocalDate until) {
        public Filter {
            title = title.strip();
            if (from != null && until != null && from.isAfter(until)) {
                throw new IllegalArgumentException("Start date is after end date");
            }
        }
        public static Filter all() { return new Filter("", null, null, null, null); }
    }

    public record Game(long id, UUID matchId, String title, LocalDate date, GameMode mode,
                       Result result, Outcome outcome, int plies) { }
    public record Ply(int number, Color side, ActionType type, String record) { }
    public record Details(Game game, Fields fields, List<Ply> moves, String drawEvents) {
        public Details { moves = List.copyOf(moves); }
    }
    public record Report(int total, int classic, int elemental, int white, int black, int draws, double averagePlies) { }
    public record Save(long id, boolean inserted) { }
}
