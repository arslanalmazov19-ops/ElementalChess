package com.elementalchess.engine.transition;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.MoveRecord.Capture;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.model.ReadyPosition;
import com.elementalchess.engine.rules.AbilityRules;
import com.elementalchess.engine.rules.AttackDetector;
import com.elementalchess.engine.rules.OrdinaryMoves;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Pure candidate processing. Only the engine facade records an accepted transition. */
public final class TurnTransition {
    private TurnTransition() {
    }

    public static Optional<Result> tryAction(ReadyPosition before, Action action) {
        return tryAction(before, action, true);
    }

    public static Optional<Result> tryAction(ReadyPosition before, Action action, boolean magicEnabled) {
        return switch (action) {
            case Move move -> tryMove(before, move, magicEnabled);
            case AbilityAction cast -> !magicEnabled ? Optional.empty() : before.squareOf(cast.caster())
                    .flatMap(from -> prepareCast(before, cast.caster(), cast.ability(), from, before.magic().walls()))
                    .flatMap(candidate -> simulateCast(before, cast, candidate));
        };
    }

    public static Optional<Result> tryMove(ReadyPosition before, Move move) {
        return tryMove(before, move, true);
    }

    private static Optional<Result> tryMove(ReadyPosition before, Move move, boolean magicEnabled) {
        var walls = before.magic().walls();
        return OrdinaryMoves.tryMove(before.board(), move, walls, square -> shielded(before, square))
                .flatMap(candidate -> finishMove(before, candidate, before.magic(), Optional.empty(), walls, magicEnabled));
    }

    public static Stream<Result> legalMoves(ReadyPosition before) {
        return legalMoves(before, true);
    }

    public static Stream<Result> legalMoves(ReadyPosition before, boolean magicEnabled) {
        var walls = before.magic().walls();
        return OrdinaryMoves.legalMoves(before.board(), walls, square -> shielded(before, square))
                .flatMap(candidate -> finishMove(before, candidate, before.magic(), Optional.empty(), walls, magicEnabled).stream());
    }

    private static boolean shielded(ReadyPosition before, Square square) {
        return before.magic().affects(Kind.SHIELD, before.pieceIds().get(square));
    }

    public static Stream<Result> legalAbilities(ReadyPosition before) {
        var walls = before.magic().walls();
        return before.pieceIds().entrySet().stream()
                .filter(entry -> before.board().pieces().get(entry.getKey()).color() == before.board().activeColor())
                .flatMap(entry -> legalAbilities(before, entry.getValue(), entry.getKey(), walls));
    }

    public static Stream<Result> legalAbilities(ReadyPosition before, PieceId caster) {
        return before.squareOf(caster).stream().flatMap(from -> legalAbilities(before, caster, from, before.magic().walls()));
    }

    private static Stream<Result> legalAbilities(ReadyPosition before, PieceId caster, Square from, Set<Square> walls) {
        var ability = AbilityRules.forCaster(before, caster, before.board().pieces().get(from));
        return prepareCast(before, caster, ability, from, walls).stream()
                .flatMap(candidate -> AbilityRules.candidates(before, caster, ability, candidate.piece(), from, walls)
                        .flatMap(action -> simulateCast(before, action, candidate).stream()));
    }

    private static Optional<Cast> prepareCast(ReadyPosition before, PieceId id, Ability ability, Square from,
                                              Set<Square> walls) {
        Piece piece = before.board().pieces().get(from);
        if (ability != AbilityRules.forCaster(before, id, piece)
                || !AbilityRules.restrictions(before, id, piece.color(), ability).isEmpty()) {
            return Optional.empty();
        }
        return before.magic().reserveCast(piece.color(), id, ability)
                .map(staged -> new Cast(from, piece, staged.removeEffect(Kind.SHIELD, id), walls));
    }

    private static Optional<Result> simulateCast(ReadyPosition before, AbilityAction action, Cast cast) {
        return switch (action.ability()) {
            case ICE_FREEZE, ROYAL_SHIELD -> control(before, action, cast);
            case SELF_THAW -> thaw(before, action, cast);
            case FIRE_DASH, DOUBLE_JUMP, TELEPORTATION, PIERCING_STRIKE ->
                    AbilityRules.simulateMovement(before, action, cast.from(), cast.piece(), cast.walls())
                            .flatMap(candidate -> finishMove(before, candidate, cast.staged(), Optional.of(action),
                                    cast.walls(), true));
        };
    }

    private static Optional<Result> thaw(ReadyPosition before, AbilityAction action, Cast cast) {
        if (action.intermediate().isPresent() || action.followUp().isPresent()
                || action.target().file() != cast.from().file()) {
            return Optional.empty();
        }
        var thawed = cast.staged().removeEffect(Kind.FREEZE, action.caster());
        if (action.target().equals(cast.from())) {
            return action.promotion().isEmpty() ? finishStationary(before, action, cast, thawed, Optional.empty())
                    : Optional.empty();
        }
        var move = new Move(cast.from(), action.target(), action.promotion());
        return OrdinaryMoves.tryMove(before.board(), move, cast.walls())
                .flatMap(candidate -> finishMove(before, candidate, thawed, Optional.of(action), cast.walls(), true));
    }

    private static Optional<Result> control(ReadyPosition before, AbilityAction action, Cast cast) {
        if (action.intermediate().isPresent() || action.promotion().isPresent()) {
            return Optional.empty();
        }
        return AbilityRules.controlTarget(before, action.ability(), cast.from(), action.target(), cast.piece(), cast.walls())
                .flatMap(target -> applyControl(before, action, cast, target));
    }

    private static Optional<Result> applyControl(ReadyPosition before, AbilityAction action, Cast cast, PieceId target) {
        if (action.ability() == Ability.ROYAL_SHIELD) {
            if (action.followUp().isPresent()) {
                return Optional.empty();
            }
            return cast.staged().addEffect(new Effect(Kind.SHIELD, cast.piece().color(),
                            new Effect.PieceTarget(target), before.halfTurn()))
                    .flatMap(staged -> finishStationary(before, action, cast, staged, Optional.empty()));
        }
        if (cast.staged().affects(Kind.SHIELD, target)) {
            if (action.followUp().isPresent()) {
                return Optional.empty();
            }
            var impact = new MoveRecord.Impact(MoveRecord.Impact.Kind.SHIELD_BROKEN, action.target(), Optional.empty());
            return finishStationary(before, action, cast, cast.staged().removeEffect(Kind.SHIELD, target), Optional.of(impact));
        }
        var freeze = new Effect(Kind.FREEZE, cast.piece().color(), new Effect.PieceTarget(target), before.halfTurn());
        return cast.staged().addEffect(freeze).flatMap(staged -> {
            if (action.followUp().isEmpty()) {
                return finishStationary(before, action, cast, staged, Optional.empty());
            }
            var move = new Move(cast.from(), action.followUp().orElseThrow());
            return OrdinaryMoves.tryMove(before.board(), move, cast.walls(), square -> shielded(before, square))
                    .filter(candidate -> candidate.playedMove().impact().isEmpty())
                    .flatMap(candidate -> finishMove(before, candidate, staged, Optional.of(action), cast.walls(), true));
        });
    }

    private static Optional<Result> finishStationary(ReadyPosition before, AbilityAction action, Cast cast,
                                                     MagicState staged, Optional<MoveRecord.Impact> impact) {
        var record = new MoveRecord(cast.from(), Optional.empty(), cast.piece(), Optional.empty(), Optional.empty(),
                Optional.of(action.caster()), Optional.of(action), impact);
        return finishTurn(before, OrdinaryMoves.stationaryTurn(before.board()), before.pieceIds(), staged)
                .map(next -> recorded(next, record, staged));
    }

    private static Optional<Result> finishMove(ReadyPosition before, OrdinaryMoves.Transition candidate,
                                               MagicState staged, Optional<AbilityAction> ability, Set<Square> walls,
                                               boolean regenerate) {
        MoveRecord played = candidate.playedMove();
        var ids = before.pieceIds();
        PieceId mover = ids.get(played.origin());
        MagicState magic = before.magic();
        if (staged.immobilized(mover) || played.castling().filter(right ->
                !before.hasOriginalCastlingPieces(right) || magic.immobilized(ids.get(right.rookHome())))
                .isPresent()) {
            return Optional.empty();
        }

        var updatedIds = new HashMap<>(ids);
        Optional<Capture> capture = Optional.empty();
        if (played.impact().isPresent()) {
            var impact = played.impact().orElseThrow();
            var target = ids.get(impact.shieldSquare());
            if (!impact.shieldSquare().equals(impact.attemptedMove().orElseThrow().to())
                    && before.enPassantPawn().filter(target::equals).isEmpty()) {
                return Optional.empty();
            }
            staged = staged.removeEffect(Kind.SHIELD, target)
                    .addEffect(new Effect(Kind.STUN, played.piece().color().opponent(),
                    new Effect.PieceTarget(mover), before.halfTurn())).orElseThrow();
        }
        if (played.capture().isPresent()) {
            Capture taken = played.capture().orElseThrow();
            PieceId target = ids.get(taken.square());
            boolean enPassant = !taken.square().equals(played.move().to());
            if (enPassant && before.enPassantPawn().filter(target::equals).isEmpty()) {
                return Optional.empty();
            }
            updatedIds.remove(taken.square());
            staged = staged.removeCaptured(target);
            capture = Optional.of(new Capture(taken.square(), taken.piece(), Optional.of(target)));
        }

        if (played.movement().isPresent()) {
            updatedIds.remove(played.origin());
            updatedIds.put(played.move().to(), mover);
            staged = staged.removeEffect(Kind.SHIELD, mover);
        }
        if (played.castling().isPresent()) {
            var right = played.castling().orElseThrow();
            var rook = updatedIds.remove(right.rookHome());
            updatedIds.put(right.rookDestination(), rook);
            staged = staged.removeEffect(Kind.SHIELD, rook);
        }
        var identified = new MoveRecord(played.origin(), played.movement(), played.piece(), capture,
                played.castling(), Optional.of(mover), ability, played.impact());
        // Board relocation already checked king safety with these walls. Captures only remove piece effects.
        MagicState committed = staged;
        boolean promoted = regenerate && played.movement().flatMap(Move::promotion).isPresent();
        return advanceTurn(before, candidate.position(), updatedIds, committed, walls, regenerate)
                .map(next -> {
                    if (promoted) {
                        // Apply the minimum after the normal outgoing cooldown tick.
                        next = new ReadyPosition(next.board(), next.pieceIds(), next.enPassantPawn(),
                                next.magic().afterPromotion(mover), next.halfTurn());
                    }
                    return recorded(next, identified, committed);
                });
    }

    private static Result recorded(ReadyPosition next, MoveRecord record, MagicState staged) {
        if (staged.effects().isEmpty()) {
            return new Result(next, record);
        }
        var expiredShields = staged.effects().stream()
                .filter(effect -> effect.kind() == Kind.SHIELD && effect.expiresAt() == next.halfTurn())
                .map(effect -> ((Effect.PieceTarget) effect.target()).id())
                .flatMap(id -> next.squareOf(id).stream())
                .sorted(java.util.Comparator.comparing(Square::notation)).toList();
        return new Result(next, record.withExpiredShields(expiredShields));
    }

    // Staging is shared by future ability candidates. It supplies the paid mana, newly assigned cooldown
    // and effects after capture cleanup; neither this phase nor its callers write history or repetition.
    static Optional<ReadyPosition> finishTurn(ReadyPosition before, Position simulated, Map<Square, PieceId> ids,
                                              MagicState staged) {
        Color outgoing = before.board().activeColor();
        var king = AttackDetector.kingSquare(simulated.pieces(), outgoing);
        var walls = staged.walls();
        if (AttackDetector.isAttacked(simulated.pieces(), king, outgoing.opponent(), walls)) {
            return Optional.empty();
        }
        return advanceTurn(before, simulated, ids, staged, walls, true);
    }

    private static Optional<ReadyPosition> advanceTurn(ReadyPosition before, Position simulated, Map<Square, PieceId> ids,
                                                       MagicState staged, Set<Square> wallsBeforeExpiry, boolean regenerate) {
        Color outgoing = before.board().activeColor();
        Color incoming = outgoing.opponent();
        if (simulated.activeColor() != incoming) {
            throw new IllegalArgumentException("Simulated board must advance the active player");
        }

        MagicState cooled = staged;
        if (!before.magic().cooldowns().isEmpty()) {
            var survivors = simulated.pieces().entrySet().stream()
                    .filter(entry -> entry.getValue().color() == outgoing)
                    .map(entry -> ids.get(entry.getKey()))
                    .collect(Collectors.toSet());
            cooled = staged.tickOutgoing(before.magic(), survivors);
        }
        long halfTurn = Math.incrementExact(before.halfTurn());
        MagicState afterExpiry = cooled.expireAt(halfTurn);
        var wallsAfterExpiry = afterExpiry.walls();
        if (!wallsBeforeExpiry.equals(wallsAfterExpiry)
                && AttackDetector.isAttacked(simulated.pieces(), AttackDetector.kingSquare(simulated.pieces(), outgoing),
                        incoming, wallsAfterExpiry)) {
            return Optional.empty();
        }

        var enPassantPawn = simulated.enPassant().map(Position.EnPassantRight::landing).map(ids::get);
        return Optional.of(new ReadyPosition(simulated, ids, enPassantPawn,
                regenerate && halfTurn > 1 ? afterExpiry.regenerate(incoming) : afterExpiry, halfTurn));
    }

    public record Result(ReadyPosition position, MoveRecord playedMove) {
    }

    private record Cast(Square from, Piece piece, MagicState staged, Set<Square> walls) {
    }
}
