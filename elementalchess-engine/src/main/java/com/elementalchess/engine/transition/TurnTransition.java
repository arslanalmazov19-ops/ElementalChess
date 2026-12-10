package com.elementalchess.engine.transition;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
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
        return switch (action) {
            case Move move -> tryMove(before, move);
            case AbilityAction cast -> before.squareOf(cast.caster())
                    .flatMap(from -> prepareCast(before, cast.caster(), cast.ability(), from, before.magic().walls()))
                    .flatMap(candidate -> simulateCast(before, cast, candidate));
        };
    }

    public static Optional<Result> tryMove(ReadyPosition before, Move move) {
        var walls = before.magic().walls();
        return OrdinaryMoves.tryMove(before.board(), move, walls)
                .flatMap(candidate -> finishMove(before, candidate, before.magic(), Optional.empty(), walls));
    }

    public static Stream<Result> legalMoves(ReadyPosition before) {
        var walls = before.magic().walls();
        return OrdinaryMoves.legalMoves(before.board(), walls)
                .flatMap(candidate -> finishMove(before, candidate, before.magic(), Optional.empty(), walls).stream());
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
        var ability = Ability.forPiece(before.board().pieces().get(from).type());
        return prepareCast(before, caster, ability, from, walls).stream()
                .flatMap(candidate -> AbilityRules.candidates(before.board(), caster, ability, candidate.piece(), from)
                        .flatMap(action -> simulateCast(before, action, candidate).stream()));
    }

    private static Optional<Cast> prepareCast(ReadyPosition before, PieceId id, Ability ability, Square from,
                                              Set<Square> walls) {
        Piece piece = before.board().pieces().get(from);
        if (piece.type() != ability.pieceType() || !AbilityRules.restrictions(before, id, piece.color(), ability).isEmpty()) {
            return Optional.empty();
        }
        return before.magic().reserveCast(piece.color(), id, ability)
                .map(staged -> new Cast(from, piece, staged, walls));
    }

    private static Optional<Result> simulateCast(ReadyPosition before, AbilityAction action, Cast cast) {
        return switch (action.ability()) {
            case STONE_WALL, ICE_FREEZE, ROYAL_SHIELD ->
                    AbilityRules.stationaryEffect(before, action, cast.from(), cast.piece(), cast.walls())
                            .flatMap(cast.staged()::addEffect)
                            .flatMap(staged -> finishStationary(before, action, cast, staged));
            case FIRE_DASH, DOUBLE_JUMP, TELEPORTATION ->
                    AbilityRules.simulateMovement(before.board(), action, cast.from(), cast.piece(), cast.walls())
                            .flatMap(candidate -> finishMove(before, candidate, cast.staged(), Optional.of(action),
                                    cast.walls()));
        };
    }

    private static Optional<Result> finishStationary(ReadyPosition before, AbilityAction action, Cast cast,
                                                     MagicState staged) {
        Position board = before.board();
        var nextBoard = new Position(board.pieces(), board.activeColor().opponent(), board.castlingRights(),
                Optional.empty(), board.quietHalfTurns() + 1);
        return finishTurn(before, nextBoard, before.pieceIds(), staged)
                .map(next -> new Result(next, MoveRecord.stationary(cast.from(), cast.piece(), action)));
    }

    private static Optional<Result> finishMove(ReadyPosition before, OrdinaryMoves.Transition candidate,
                                               MagicState staged, Optional<AbilityAction> ability, Set<Square> walls) {
        MoveRecord played = candidate.playedMove();
        Move move = played.move();
        var ids = before.pieceIds();
        PieceId mover = ids.get(move.from());
        MagicState magic = before.magic();
        if (magic.affects(Kind.FREEZE, mover) || played.castling().filter(right ->
                !before.hasOriginalCastlingPieces(right) || magic.affects(Kind.FREEZE, ids.get(right.rookHome())))
                .isPresent()) {
            return Optional.empty();
        }

        var updatedIds = new HashMap<>(ids);
        updatedIds.remove(move.from());
        Optional<Capture> capture = Optional.empty();
        if (played.capture().isPresent()) {
            Capture taken = played.capture().orElseThrow();
            PieceId target = ids.get(taken.square());
            boolean enPassant = !taken.square().equals(move.to());
            if (magic.affects(Kind.SHIELD, target)
                    || (enPassant && before.enPassantPawn().filter(target::equals).isEmpty())) {
                return Optional.empty();
            }
            updatedIds.remove(taken.square());
            staged = staged.removeCaptured(target);
            capture = Optional.of(new Capture(taken.square(), taken.piece(), Optional.of(target)));
        }

        updatedIds.put(move.to(), mover);
        played.castling().ifPresent(right -> updatedIds.put(right.rookDestination(), updatedIds.remove(right.rookHome())));
        var identified = new MoveRecord(move, played.piece(), capture, played.castling(), Optional.of(mover), ability);
        // Board relocation already checked king safety with these walls. Captures only remove piece effects.
        return advanceTurn(before, candidate.position(), updatedIds, staged, walls)
                .map(next -> new Result(next, identified));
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
        return advanceTurn(before, simulated, ids, staged, walls);
    }

    private static Optional<ReadyPosition> advanceTurn(ReadyPosition before, Position simulated, Map<Square, PieceId> ids,
                                                       MagicState staged, Set<Square> wallsBeforeExpiry) {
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
        MagicState afterExpiry = cooled.expireFor(incoming, halfTurn);
        var wallsAfterExpiry = afterExpiry.walls();
        if (!wallsBeforeExpiry.equals(wallsAfterExpiry)
                && AttackDetector.isAttacked(simulated.pieces(), AttackDetector.kingSquare(simulated.pieces(), outgoing),
                        incoming, wallsAfterExpiry)) {
            return Optional.empty();
        }

        var enPassantPawn = simulated.enPassant().map(Position.EnPassantRight::landing).map(ids::get);
        return Optional.of(new ReadyPosition(simulated, ids, enPassantPawn, afterExpiry.regenerate(incoming), halfTurn));
    }

    public record Result(ReadyPosition position, MoveRecord playedMove) {
    }

    private record Cast(Square from, Piece piece, MagicState staged, Set<Square> walls) {
    }
}
