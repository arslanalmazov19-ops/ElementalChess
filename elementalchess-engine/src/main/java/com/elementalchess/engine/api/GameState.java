package com.elementalchess.engine.api;

import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A complete, immutable snapshot of a local game under the ordinary rules. */
public final class GameState {
    private final Position position;
    private final List<MoveRecord> history;
    private final Map<RepetitionKey, Integer> repetitions;
    private final Outcome outcome;
    private final Optional<Square> checkedKing;

    GameState(Position position, List<MoveRecord> history, Map<RepetitionKey, Integer> repetitions,
              Outcome outcome, Optional<Square> checkedKing) {
        this.position = position;
        this.history = List.copyOf(history);
        this.repetitions = Map.copyOf(repetitions);
        this.outcome = outcome;
        this.checkedKing = checkedKing;
    }

    public Position position() {
        return position;
    }

    public List<MoveRecord> history() {
        return history;
    }

    public Outcome outcome() {
        return outcome;
    }

    public Optional<Square> checkedKing() {
        return checkedKing;
    }

    public Optional<Color> winner() {
        return outcome == Outcome.CHECKMATE ? Optional.of(position.activeColor().opponent()) : Optional.empty();
    }

    Map<RepetitionKey, Integer> repetitions() {
        return repetitions;
    }
}
