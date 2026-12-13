package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Effect.Kind;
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
    private static final int THREEFOLD = 3;
    private static final int CLASSIC_REPETITION_LIMIT = 5;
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
        return newGame(ReadyPosition.start(initialPosition(), mode), mode);
    }

    GameState newGame(Position position) {
        return newGame(ReadyPosition.start(position, GameMode.CLASSIC));
    }

    GameState newGame(ReadyPosition ready) {
        return newGame(ready, GameMode.CLASSIC);
    }

    GameState newGame(ReadyPosition ready, GameMode mode) {
        Objects.requireNonNull(mode);
        return evaluate(ready, List.of(), Map.of(RepetitionKey.of(ready.board()), 1),
                Map.of(MagicRepetitionKey.of(ready), 1), 1, mode, DrawOffers.INITIAL);
    }

    /** Ordinary move options, used by the classical JavaFX game. */
    public List<MoveOption> legalActions(GameState state) {
        if (state.outcome() != Outcome.ONGOING) {
            return List.of();
        }
        return TurnTransition.legalMoves(state.readyPosition(), state.mode() == GameMode.MAGIC)
                .map(TurnTransition.Result::playedMove)
                .map(played -> new MoveOption((Move) played.action(), played.capture().isPresent() || played.impact().isPresent()))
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
                .flatMap(action -> abilitySelectionPrefix(state, action).stream()).distinct().toList();
    }

    /** Supply the first landing of Double Jump or Ice Freeze's victim to list continuations. */
    public List<Square> abilityTargets(GameState state, PieceId caster, Optional<Square> intermediate) {
        return legalAbilityActions(state, caster).stream()
                .filter(action -> abilitySelectionPrefix(state, action).equals(intermediate))
                .map(AbilityAction::finalSelection).distinct().toList();
    }

    /** Stationary Freeze still needs confirmation after targeting. Shield shatter commits directly. */
    public Optional<Square> abilitySelectionPrefix(GameState state, AbilityAction action) {
        if (action.ability() == Ability.ICE_FREEZE) {
            var ready = state.readyPosition();
            if (ready.pieceIdAt(action.target()).filter(id -> ready.magic().affects(Kind.SHIELD, id)).isEmpty()) {
                return Optional.of(action.target());
            }
        }
        return action.firstSelection();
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

    /** Ends a live game with the active player resigning. Confirmation belongs to the caller. */
    public GameState resign(GameState state) {
        if (state.outcome() != Outcome.ONGOING) {
            return state;
        }
        return state.withDrawOffers(state.drawOffers(), Outcome.RESIGNATION);
    }

    public boolean canOfferDraw(GameState state, Color sender) {
        return state.outcome() == Outcome.ONGOING && state.position().activeColor() == sender
                && state.drawOffers().pending().isEmpty() && state.drawOffers().remaining(sender) > 0;
    }

    public GameState offerDraw(GameState state, Color sender) {
        return canOfferDraw(state, sender) ? state.withDrawOffers(state.drawOffers().offer(sender), Outcome.ONGOING) : state;
    }

    public boolean canAnswerDraw(GameState state, Color recipient) {
        return state.outcome() == Outcome.ONGOING && state.position().activeColor() == recipient
                && state.drawOffers().pending().filter(sender -> sender != recipient).isPresent();
    }

    public GameState answerDraw(GameState state, Color recipient, boolean accept) {
        if (!canAnswerDraw(state, recipient)) {
            return state;
        }
        var response = accept ? DrawOffers.Kind.ACCEPTED : DrawOffers.Kind.DECLINED;
        return state.withDrawOffers(state.drawOffers().resolve(response), accept ? Outcome.MUTUAL_AGREEMENT : Outcome.ONGOING);
    }

    public boolean canClaimDraw(GameState state) {
        return canClaimInClassic(state) && state.repetitions().getOrDefault(RepetitionKey.of(state.position()), 0) >= THREEFOLD;
    }

    public List<Move> prospectiveDrawMoves(GameState state) {
        if (!canClaimInClassic(state) || state.repetitions().values().stream().noneMatch(count -> count >= THREEFOLD - 1)) {
            return List.of();
        }
        return TurnTransition.legalMoves(state.readyPosition(), false)
                .filter(candidate -> reachesThreefold(state, candidate.position()))
                .map(candidate -> candidate.playedMove().move()).toList();
    }

    public GameState claimDraw(GameState state) {
        return canClaimDraw(state) ? claimedDraw(state) : state;
    }

    public GameState claimDraw(GameState state, Move intendedMove) {
        if (!canClaimInClassic(state) || intendedMove == null) {
            return state;
        }
        return TurnTransition.tryAction(state.readyPosition(), intendedMove, false)
                .filter(candidate -> reachesThreefold(state, candidate.position()))
                .map(ignored -> claimedDraw(state)).orElse(state);
    }

    private static boolean canClaimInClassic(GameState state) {
        return state.mode() == GameMode.CLASSIC && state.outcome() == Outcome.ONGOING;
    }

    private static boolean reachesThreefold(GameState state, ReadyPosition candidate) {
        return state.repetitions().getOrDefault(RepetitionKey.of(candidate.board()), 0) >= THREEFOLD - 1;
    }

    private static GameState claimedDraw(GameState state) {
        return state.withDrawOffers(state.drawOffers(), Outcome.CLAIMED_REPETITION);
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
        var transition = TurnTransition.tryAction(state.readyPosition(), action, state.mode() == GameMode.MAGIC);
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
        var offers = canAnswerDraw(state, state.position().activeColor())
                ? state.drawOffers().resolve(DrawOffers.Kind.DECLINED_BY_MOVE) : state.drawOffers();
        return new MoveResult(evaluate(ready, history, repetitions, magicRepetitions, occurrences, state.mode(), offers),
                MoveResult.Status.ACCEPTED);
    }

    public Optional<AbilityStatus> inspectAbility(GameState state, PieceId id) {
        return state.readyPosition().squareOf(id).map(square -> {
            Piece piece = state.position().pieces().get(square);
            Ability ability = AbilityRules.forCaster(state.readyPosition(), id, piece);
            int cooldown = state.cooldown(id);
            var reasons = new ArrayList<AbilityStatus.Reason>();
            // Keep the existing reason for abilities without rules in the selected mode.
            if (state.mode() == GameMode.CLASSIC) {
                reasons.add(AbilityStatus.Reason.NOT_IMPLEMENTED);
            }
            if (state.outcome() != Outcome.ONGOING) {
                reasons.add(AbilityStatus.Reason.GAME_OVER);
            }
            var restrictions = state.mode() == GameMode.MAGIC
                    ? AbilityRules.restrictions(state.readyPosition(), id, piece.color(), ability)
                    : Set.<AbilityRules.Restriction>of();
            for (var restriction : restrictions) {
                reasons.add(switch (restriction) {
                    case WRONG_TURN -> AbilityStatus.Reason.WRONG_TURN;
                    case INSUFFICIENT_MANA -> AbilityStatus.Reason.INSUFFICIENT_MANA;
                    case COOLDOWN -> AbilityStatus.Reason.COOLDOWN;
                    case FROZEN -> AbilityStatus.Reason.FROZEN;
                    case STUNNED -> AbilityStatus.Reason.STUNNED;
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
                                      Map<MagicRepetitionKey, Integer> magicRepetitions, int occurrences, GameMode mode,
                                      DrawOffers offers) {
        Position position = ready.board();
        Color active = position.activeColor();
        Square king = AttackDetector.kingSquare(position.pieces(), active);
        boolean check = AttackDetector.isAttacked(position.pieces(), king, active.opponent(), ready.magic().walls());
        Outcome result = Outcome.ONGOING;
        boolean hasAction = TurnTransition.legalMoves(ready, mode == GameMode.MAGIC).findAny().isPresent()
                || (mode == GameMode.MAGIC && TurnTransition.legalAbilities(ready).findAny().isPresent());
        if (!hasAction) {
            result = check ? Outcome.CHECKMATE : Outcome.STALEMATE;
        } else if (position.pieces().size() == 2) {
            result = Outcome.BARE_KINGS;
        } else if (mode == GameMode.MAGIC && occurrences >= THREEFOLD) {
            result = Outcome.THREEFOLD_REPETITION;
        } else if (mode == GameMode.CLASSIC && occurrences >= CLASSIC_REPETITION_LIMIT) {
            result = Outcome.REPETITION;
        } else if (position.quietHalfTurns() >= QUIET_HALF_TURN_LIMIT) {
            result = Outcome.QUIET_LIMIT;
        }
        return new GameState(ready, history, repetitions, magicRepetitions, result,
                check ? Optional.of(king) : Optional.empty(), mode, offers);
    }

    public record MoveOption(Move move, boolean capture) {
    }
}
