package com.elementalchess.engine.api;

import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.rules.AttackDetector;
import com.elementalchess.engine.rules.OrdinaryMoves;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class GameEngine {
    private static final int REPETITION_LIMIT = 5;
    private static final int QUIET_HALF_TURN_LIMIT = 150;
    private static final List<Type> BACK_RANK = List.of(
            Type.ROOK, Type.KNIGHT, Type.BISHOP, Type.QUEEN,
            Type.KING, Type.BISHOP, Type.KNIGHT, Type.ROOK);

    public Position initialPosition() {
        Map<Square, Piece> pieces = new HashMap<>();
        for (int file = 0; file < Position.SIZE; file++) {
            Type type = BACK_RANK.get(file);
            pieces.put(new Square(file, 0), new Piece(type, Color.WHITE));
            pieces.put(new Square(file, 1), new Piece(Type.PAWN, Color.WHITE));
            pieces.put(new Square(file, 6), new Piece(Type.PAWN, Color.BLACK));
            pieces.put(new Square(file, 7), new Piece(type, Color.BLACK));
        }
        return new Position(pieces, Color.WHITE, Set.of(CastlingRight.values()), Optional.empty(), 0);
    }

    public GameState newGame() {
        return newGame(initialPosition());
    }

    GameState newGame(Position position) {
        return evaluate(position, List.of(), Map.of(RepetitionKey.of(position), 1), 1);
    }

    public List<MoveOption> legalActions(GameState state) {
        if (state.outcome() != Outcome.ONGOING) {
            return List.of();
        }
        return OrdinaryMoves.legalMoves(state.position())
                .map(OrdinaryMoves.Transition::playedMove)
                .map(played -> new MoveOption(played.move(), played.capture().isPresent()))
                .toList();
    }

    public MoveResult submit(GameState state, Move move) {
        if (state.outcome() != Outcome.ONGOING) {
            return new MoveResult(state, MoveResult.Status.GAME_OVER);
        }
        if (move == null) {
            return new MoveResult(state, MoveResult.Status.ILLEGAL_MOVE);
        }
        var transition = OrdinaryMoves.tryMove(state.position(), move);
        if (transition.isEmpty()) {
            return new MoveResult(state, MoveResult.Status.ILLEGAL_MOVE);
        }
        var accepted = transition.orElseThrow();
        var history = new ArrayList<>(state.history());
        history.add(accepted.playedMove());
        var repetitions = new HashMap<>(state.repetitions());
        int occurrences = repetitions.merge(RepetitionKey.of(accepted.position()), 1, Integer::sum);
        return new MoveResult(evaluate(accepted.position(), history, repetitions, occurrences), MoveResult.Status.ACCEPTED);
    }

    // Terminal results at this stage use ordinary moves. The variant evaluator must also consider abilities.
    private static GameState evaluate(Position position, List<MoveRecord> history,
                                      Map<RepetitionKey, Integer> repetitions, int occurrences) {
        Color active = position.activeColor();
        Square king = AttackDetector.kingSquare(position.pieces(), active);
        boolean check = AttackDetector.isAttacked(position.pieces(), king, active.opponent());
        Outcome result = Outcome.ONGOING;
        if (OrdinaryMoves.legalMoves(position).findAny().isEmpty()) {
            result = check ? Outcome.CHECKMATE : Outcome.STALEMATE;
        } else if (position.pieces().size() == 2) {
            result = Outcome.BARE_KINGS;
        } else if (occurrences >= REPETITION_LIMIT) {
            result = Outcome.REPETITION;
        } else if (position.quietHalfTurns() >= QUIET_HALF_TURN_LIMIT) {
            result = Outcome.QUIET_LIMIT;
        }
        return new GameState(position, history, repetitions, result, check ? Optional.of(king) : Optional.empty());
    }

    public record MoveOption(Move move, boolean capture) {
    }
}
