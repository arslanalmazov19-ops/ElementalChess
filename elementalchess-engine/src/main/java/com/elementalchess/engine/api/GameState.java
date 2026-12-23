package com.elementalchess.engine.api;

import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.model.ReadyPosition;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A complete, immutable snapshot, with separate classical and variant repetition counts. */
public final class GameState {
    private final ReadyPosition ready;
    private final List<MoveRecord> history;
    private final Map<RepetitionKey, Integer> repetitions;
    private final Map<MagicRepetitionKey, Integer> magicRepetitions;
    private final Outcome outcome;
    private final Optional<Square> checkedKing;
    private final GameMode mode;
    private final DrawOffers drawOffers;

    GameState(Position position, List<MoveRecord> history, Map<RepetitionKey, Integer> repetitions,
              Outcome outcome, Optional<Square> checkedKing) {
        this(ReadyPosition.start(position, GameMode.CLASSIC), history, repetitions, outcome, checkedKing);
    }

    private GameState(ReadyPosition ready, List<MoveRecord> history, Map<RepetitionKey, Integer> repetitions,
                      Outcome outcome, Optional<Square> checkedKing) {
        this(ready, history, repetitions, Map.of(MagicRepetitionKey.of(ready), 1), outcome, checkedKing, GameMode.CLASSIC);
    }

    GameState(ReadyPosition ready, List<MoveRecord> history, Map<RepetitionKey, Integer> repetitions,
              Map<MagicRepetitionKey, Integer> magicRepetitions, Outcome outcome, Optional<Square> checkedKing,
              GameMode mode) {
        this(ready, history, repetitions, magicRepetitions, outcome, checkedKing, mode, DrawOffers.INITIAL);
    }

    GameState(ReadyPosition ready, List<MoveRecord> history, Map<RepetitionKey, Integer> repetitions,
              Map<MagicRepetitionKey, Integer> magicRepetitions, Outcome outcome, Optional<Square> checkedKing,
              GameMode mode, DrawOffers drawOffers) {
        this.ready = ready;
        this.history = List.copyOf(history);
        this.repetitions = Map.copyOf(repetitions);
        this.magicRepetitions = Map.copyOf(magicRepetitions);
        this.outcome = outcome;
        this.checkedKing = checkedKing;
        this.mode = mode;
        this.drawOffers = outcome == Outcome.ONGOING ? drawOffers : drawOffers.clearPending();
    }

    public GameMode mode() {
        return mode;
    }

    public DrawOffers drawOffers() {
        return drawOffers;
    }

    GameState withDrawOffers(DrawOffers offers, Outcome outcome) {
        return new GameState(ready, history, repetitions, magicRepetitions, outcome, checkedKing, mode, offers);
    }

    public Position position() {
        return ready.board();
    }

    public ReadyPosition readyPosition() {
        return ready;
    }

    public int mana(Color color) {
        return ready.magic().mana().balance(color);
    }

    public int cooldown(PieceId pieceId) {
        return ready.magic().cooldown(pieceId);
    }

    public int magicRepetitionCount() {
        return magicRepetitions.getOrDefault(MagicRepetitionKey.of(ready), 0);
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
        return switch (outcome) {
            case CHECKMATE, RESIGNATION -> Optional.of(position().activeColor().opponent());
            default -> Optional.empty();
        };
    }

    Map<RepetitionKey, Integer> repetitions() {
        return repetitions;
    }

    Map<MagicRepetitionKey, Integer> magicRepetitions() {
        return magicRepetitions;
    }
}
