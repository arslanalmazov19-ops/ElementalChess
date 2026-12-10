package com.elementalchess.app.session;

import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.api.GameEngine.MoveOption;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.api.MoveResult;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Position.Square;

import java.util.List;

public final class GameSession {
    private final GameEngine engine = new GameEngine();
    private GameState state = engine.newGame();
    private List<MoveOption> legalMoves = engine.legalActions(state);
    private Square selected;

    public GameState state() {
        return state;
    }

    public Square selected() {
        return selected;
    }

    public List<MoveOption> selectedMoves() {
        if (selected == null) {
            return List.of();
        }
        return legalMoves.stream().filter(option -> option.move().from().equals(selected)).toList();
    }

    public void select(Square square) {
        if (square.equals(selected)) {
            selected = null;
        } else if (canSelect(square)) {
            selected = square;
        }
    }

    public boolean selectForDrag(Square square) {
        if (!canSelect(square)) {
            return false;
        }
        selected = square;
        return true;
    }

    private boolean canSelect(Square square) {
        return state.outcome() == Outcome.ONGOING && state.position().pieceAt(square)
                .filter(piece -> piece.color() == state.position().activeColor()).isPresent();
    }

    public MoveResult submit(Move move) {
        MoveResult result = engine.submit(state, move);
        if (result.accepted()) {
            publish(result.state());
        }
        return result;
    }

    public void restart() {
        publish(engine.newGame());
    }

    private void publish(GameState snapshot) {
        legalMoves = engine.legalActions(snapshot);
        state = snapshot;
        selected = null;
    }
}
