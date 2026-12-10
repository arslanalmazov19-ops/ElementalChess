package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.model.ReadyPosition;
import com.elementalchess.engine.rules.AbilityRules;
import com.elementalchess.engine.rules.AttackDetector;
import com.elementalchess.engine.transition.TurnTransition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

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
        return newGame(GameMode.CLASSIC);
    }

    public GameState newGame(GameMode mode) {
        return newGame(ReadyPosition.start(initialPosition()), mode);
    }

    GameState newGame(Position position) {
        return newGame(ReadyPosition.start(position));
    }

    GameState newGame(ReadyPosition ready) {
        return newGame(ready, GameMode.CLASSIC);
    }

    GameState newGame(ReadyPosition ready, GameMode mode) {
        Objects.requireNonNull(mode);
        return evaluate(ready, List.of(), Map.of(RepetitionKey.of(ready.board()), 1),
                Map.of(MagicRepetitionKey.of(ready), 1), 1, mode);
    }

    /** Ordinary move options, used by the classical JavaFX game. */
    public List<MoveOption> legalActions(GameState state) {
        if (state.outcome() != Outcome.ONGOING) {
            return List.of();
        }
        return TurnTransition.legalMoves(state.readyPosition())
                .map(TurnTransition.Result::playedMove)
                .map(played -> new MoveOption(played.move(), played.capture().isPresent()))
                .toList();
    }

    public List<Action> allLegalActions(GameState state) {
        return Stream.<Action>concat(legalActions(state).stream().map(MoveOption::move),
                legalAbilityActions(state).stream()).toList();
    }

    public List<AbilityAction> legalAbilityActions(GameState state) {
        return canPlayAbilities(state) ? abilityActions(TurnTransition.legalAbilities(state.readyPosition())) : List.of();
    }

    public List<AbilityAction> legalAbilityActions(GameState state, PieceId caster) {
        return canPlayAbilities(state)
                ? abilityActions(TurnTransition.legalAbilities(state.readyPosition(), caster)) : List.of();
    }

    public List<Square> abilityIntermediates(GameState state, PieceId caster) {
        return legalAbilityActions(state, caster).stream()
                .flatMap(action -> action.intermediate().stream()).distinct().toList();
    }

    /** Supply the selected first landing for Double Jump, or empty for a single-target ability. */
    public List<Square> abilityTargets(GameState state, PieceId caster, Optional<Square> intermediate) {
        return legalAbilityActions(state, caster).stream().filter(action -> action.intermediate().equals(intermediate))
                .map(AbilityAction::target).distinct().toList();
    }

    private static boolean canPlayAbilities(GameState state) {
        return state.mode() == GameMode.MAGIC && state.outcome() == Outcome.ONGOING;
    }

    private static List<AbilityAction> abilityActions(Stream<TurnTransition.Result> results) {
        return results.map(result -> result.playedMove().abilityAction().orElseThrow()).toList();
    }

    public MoveResult submit(GameState state, Move move) {
        return submit(state, (Action) move);
    }

    public MoveResult submit(GameState state, Action action) {
        if (state.outcome() != Outcome.ONGOING) {
            return new MoveResult(state, MoveResult.Status.GAME_OVER);
        }
        if (action == null) {
            return new MoveResult(state, MoveResult.Status.ILLEGAL_MOVE);
        }
        if (action instanceof AbilityAction cast) {
            var caster = state.readyPosition().squareOf(cast.caster()).map(state.position().pieces()::get);
            if (caster.isEmpty() || caster.orElseThrow().type() != cast.ability().pieceType()) {
                return new MoveResult(state, MoveResult.Status.ILLEGAL_MOVE);
            }
            if (!canPlayAbilities(state)
                    || !AbilityRules.restrictions(state.readyPosition(), cast.caster(),
                            caster.orElseThrow().color(), cast.ability()).isEmpty()) {
                return new MoveResult(state, MoveResult.Status.ABILITY_UNAVAILABLE);
            }
        }
        var transition = TurnTransition.tryAction(state.readyPosition(), action);
        if (transition.isEmpty()) {
            return new MoveResult(state, MoveResult.Status.ILLEGAL_MOVE);
        }
        var accepted = transition.orElseThrow();
        var history = new ArrayList<>(state.history());
        history.add(accepted.playedMove());
        ReadyPosition ready = accepted.position();
        var repetitions = new HashMap<>(state.repetitions());
        int classicalOccurrences = repetitions.merge(RepetitionKey.of(ready.board()), 1, Integer::sum);
        var magicRepetitions = new HashMap<>(state.magicRepetitions());
        int magicOccurrences = magicRepetitions.merge(MagicRepetitionKey.of(ready), 1, Integer::sum);
        int occurrences = state.mode() == GameMode.MAGIC ? magicOccurrences : classicalOccurrences;
        return new MoveResult(evaluate(ready, history, repetitions, magicRepetitions, occurrences, state.mode()),
                MoveResult.Status.ACCEPTED);
    }

    public Optional<AbilityStatus> inspectAbility(GameState state, PieceId id) {
        return state.readyPosition().squareOf(id).map(square -> {
            Piece piece = state.position().pieces().get(square);
            Ability ability = Ability.forPiece(piece.type());
            int cooldown = state.cooldown(id);
            var reasons = new ArrayList<AbilityStatus.Reason>();
            // Keep the existing reason for abilities without rules in the selected mode.
            if (state.mode() == GameMode.CLASSIC) {
                reasons.add(AbilityStatus.Reason.NOT_IMPLEMENTED);
            }
            if (state.outcome() != Outcome.ONGOING) {
                reasons.add(AbilityStatus.Reason.GAME_OVER);
            }
            for (var restriction : AbilityRules.restrictions(state.readyPosition(), id, piece.color(), ability)) {
                reasons.add(switch (restriction) {
                    case WRONG_TURN -> AbilityStatus.Reason.WRONG_TURN;
                    case INSUFFICIENT_MANA -> AbilityStatus.Reason.INSUFFICIENT_MANA;
                    case COOLDOWN -> AbilityStatus.Reason.COOLDOWN;
                    case FROZEN -> AbilityStatus.Reason.FROZEN;
                });
            }
            if (reasons.isEmpty() && TurnTransition.legalAbilities(state.readyPosition(), id).findAny().isEmpty()) {
                reasons.add(AbilityStatus.Reason.NO_LEGAL_TARGETS);
            }
            return new AbilityStatus(ability, cooldown, reasons);
        });
    }

    private static GameState evaluate(ReadyPosition ready, List<MoveRecord> history,
                                      Map<RepetitionKey, Integer> repetitions,
                                      Map<MagicRepetitionKey, Integer> magicRepetitions, int occurrences, GameMode mode) {
        Position position = ready.board();
        Color active = position.activeColor();
        Square king = AttackDetector.kingSquare(position.pieces(), active);
        boolean check = AttackDetector.isAttacked(position.pieces(), king, active.opponent(), ready.magic().walls());
        Outcome result = Outcome.ONGOING;
        boolean hasAction = TurnTransition.legalMoves(ready).findAny().isPresent()
                || (mode == GameMode.MAGIC && TurnTransition.legalAbilities(ready).findAny().isPresent());
        if (!hasAction) {
            result = check ? Outcome.CHECKMATE : Outcome.STALEMATE;
        } else if (position.pieces().size() == 2) {
            result = Outcome.BARE_KINGS;
        } else if (occurrences >= REPETITION_LIMIT) {
            result = Outcome.REPETITION;
        } else if (position.quietHalfTurns() >= QUIET_HALF_TURN_LIMIT) {
            result = Outcome.QUIET_LIMIT;
        }
        return new GameState(ready, history, repetitions, magicRepetitions, result,
                check ? Optional.of(king) : Optional.empty(), mode);
    }

    public record MoveOption(Move move, boolean capture) {
    }
}
