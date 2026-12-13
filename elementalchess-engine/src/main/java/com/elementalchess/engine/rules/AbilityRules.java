package com.elementalchess.engine.rules;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.model.ReadyPosition;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class AbilityRules {
    private AbilityRules() {
    }

    public static Ability forCaster(ReadyPosition ready, PieceId id, Piece piece) {
        return piece.type() == Piece.Type.PAWN && ready.magic().affects(Kind.FREEZE, id)
                ? Ability.SELF_THAW : Ability.forPiece(piece.type());
    }

    public static Set<Restriction> restrictions(ReadyPosition ready, PieceId id, Color owner, Ability ability) {
        var reasons = EnumSet.noneOf(Restriction.class);
        if (owner != ready.board().activeColor()) {
            reasons.add(Restriction.WRONG_TURN);
        }
        if (ready.magic().mana().balance(owner) < ability.manaCost()) {
            reasons.add(Restriction.INSUFFICIENT_MANA);
        }
        if (ready.magic().cooldown(id) > 0) {
            reasons.add(Restriction.COOLDOWN);
        }
        if (ability != Ability.SELF_THAW && ready.magic().affects(Kind.FREEZE, id)) {
            reasons.add(Restriction.FROZEN);
        }
        if (ready.magic().affects(Kind.STUN, id)) {
            reasons.add(Restriction.STUNNED);
        }
        return reasons;
    }

    /** Geometry candidates are passed back through the same simulation used for submitted actions. */
    public static Stream<AbilityAction> candidates(ReadyPosition ready, PieceId id, Ability ability, Piece piece,
                                                    Square from, Set<Square> walls) {
        Position board = ready.board();
        return switch (ability) {
            case FIRE_DASH -> destination(from.file(), from.rank() + 2 * piece.color().pawnStep()).stream()
                    .flatMap(target -> OrdinaryMoves.promotionChoices(piece, target)
                            .map(promotion -> new AbilityAction(id, ability, target, Optional.empty(), promotion)));
            case SELF_THAW -> Stream.concat(Stream.of(new AbilityAction(id, ability, from)),
                    IntStream.rangeClosed(1, 2).mapToObj(distance ->
                                    destination(from.file(), from.rank() + distance * piece.color().pawnStep()))
                            .flatMap(Optional::stream)
                            .flatMap(target -> OrdinaryMoves.promotionChoices(piece, target)
                                    .map(promotion -> new AbilityAction(id, ability, target, Optional.empty(), promotion))));
            case DOUBLE_JUMP -> knightLandings(from).stream()
                    .flatMap(middle -> knightLandings(middle).stream().filter(target -> !from.equals(target))
                            .map(target -> new AbilityAction(id, ability, target, Optional.of(middle), Optional.empty())));
            case TELEPORTATION -> nearby(from, 2).filter(target -> !target.equals(from))
                    .map(target -> new AbilityAction(id, ability, target));
            case PIERCING_STRIKE, ROYAL_SHIELD -> board.pieces().keySet().stream()
                    .map(target -> new AbilityAction(id, ability, target));
            case ICE_FREEZE -> board.pieces().keySet().stream()
                    .filter(target -> controlTarget(ready, ability, from, target, piece, walls).isPresent())
                    .flatMap(target -> {
                        var victim = ready.pieceIds().get(target);
                        var stationary = Stream.of(new AbilityAction(id, ability, target));
                        if (ready.magic().affects(Kind.SHIELD, victim)) {
                            return stationary;
                        }
                        var moving = OrdinaryMoves.candidates(piece, from).filter(move ->
                                        AttackDetector.attacks(board.pieces(), piece, from, move.to(), walls))
                                .map(move -> new AbilityAction(id, ability, target, Optional.empty(),
                                        Optional.empty(), Optional.of(move.to())));
                        return Stream.concat(stationary, moving);
                    });
        };
    }

    public static Optional<OrdinaryMoves.Transition> simulateMovement(ReadyPosition ready, AbilityAction action, Square from,
                                                                      Piece caster, Set<Square> walls) {
        if (action.followUp().isPresent()) {
            return Optional.empty();
        }
        var board = ready.board();
        return switch (action.ability()) {
            case FIRE_DASH -> fireDash(board, action, from, caster, walls);
            case DOUBLE_JUMP -> doubleJump(ready, action, from, caster, walls);
            case TELEPORTATION -> teleport(board, action, from, caster, walls);
            case PIERCING_STRIKE -> pierce(ready, action, from, caster, walls);
            default -> Optional.empty();
        };
    }

    public static Optional<PieceId> controlTarget(ReadyPosition ready, Ability ability, Square from, Square target,
                                                   Piece caster, Set<Square> walls) {
        var pieces = ready.board().pieces();
        Piece victim = pieces.get(target);
        if (victim == null || victim.type() == Piece.Type.KING) {
            return Optional.empty();
        }
        boolean eligible = switch (ability) {
            case ICE_FREEZE -> victim.color() != caster.color() && AttackDetector.attacks(pieces, caster, from, target, walls);
            case ROYAL_SHIELD -> victim.color() == caster.color();
            default -> false;
        };
        return eligible ? ready.pieceIdAt(target) : Optional.empty();
    }

    private static Optional<OrdinaryMoves.Transition> pierce(ReadyPosition ready, AbilityAction action, Square from,
                                                              Piece rook, Set<Square> walls) {
        var board = ready.board();
        Square to = action.target();
        Piece victim = board.pieces().get(to);
        if (action.intermediate().isPresent() || action.promotion().isPresent()
                || victim == null || victim.color() == rook.color() || victim.type() == Piece.Type.KING
                || walls.contains(to) || (from.file() != to.file() && from.rank() != to.rank())) {
            return Optional.empty();
        }
        int fileStep = Integer.compare(to.file(), from.file());
        int rankStep = Integer.compare(to.rank(), from.rank());
        int allies = 0;
        for (int file = from.file() + fileStep, rank = from.rank() + rankStep;
                file != to.file() || rank != to.rank(); file += fileStep, rank += rankStep) {
            var cell = new Square(file, rank);
            var blocker = board.pieces().get(cell);
            if (walls.contains(cell) || (blocker != null && blocker.color() != rook.color())) {
                return Optional.empty();
            }
            if (blocker != null && ++allies > 1) {
                return Optional.empty();
            }
        }
        return allies == 1 ? capture(ready, new Move(from, to), rook, to, walls, false) : Optional.empty();
    }

    private static Optional<OrdinaryMoves.Transition> teleport(Position board, AbilityAction action, Square from,
                                                                Piece queen, Set<Square> walls) {
        Square target = action.target();
        int distance = Math.max(Math.abs(target.file() - from.file()), Math.abs(target.rank() - from.rank()));
        if (distance == 0 || distance > 2 || !freeSingleTarget(board, action, walls)) {
            return Optional.empty();
        }
        return OrdinaryMoves.simulate(board, new Move(from, target), queen, null, null, walls);
    }

    private static boolean freeSingleTarget(Position board, AbilityAction action, Set<Square> walls) {
        return action.intermediate().isEmpty() && action.promotion().isEmpty() && empty(board, action.target(), walls);
    }

    private static Stream<Square> nearby(Square origin, int radius) {
        return IntStream.rangeClosed(origin.rank() - radius, origin.rank() + radius).boxed()
                .flatMap(rank -> IntStream.rangeClosed(origin.file() - radius, origin.file() + radius).boxed()
                        .flatMap(file -> destination(file, rank).stream()));
    }

    private static Optional<OrdinaryMoves.Transition> fireDash(Position board, AbilityAction action, Square from,
                                                              Piece pawn, Set<Square> walls) {
        Square target = action.target();
        int step = pawn.color().pawnStep();
        if (action.intermediate().isPresent() || from.file() != target.file()
                || target.rank() - from.rank() != 2 * step
                || !OrdinaryMoves.validPromotion(pawn, target, action.promotion())) {
            return Optional.empty();
        }

        Square middle = new Square(from.file(), from.rank() + step);
        if (!empty(board, middle, walls) || !empty(board, target, walls)) {
            return Optional.empty();
        }
        return OrdinaryMoves.simulate(board, new Move(from, target, action.promotion()), pawn, null, null, walls);
    }

    private static Optional<OrdinaryMoves.Transition> doubleJump(ReadyPosition ready, AbilityAction action, Square from,
                                                                Piece knight, Set<Square> walls) {
        var board = ready.board();
        Square middle = action.intermediate().orElse(null);
        Square target = action.target();
        if (middle == null || action.promotion().isPresent() || from.equals(target)
                || !AttackDetector.isKnightJump(from, middle) || !AttackDetector.isKnightJump(middle, target)
                || !empty(board, middle, walls) || walls.contains(target)) {
            return Optional.empty();
        }

        Piece victim = board.pieces().get(target);
        if (victim != null && (victim.color() == knight.color() || victim.type() == Piece.Type.KING)) {
            return Optional.empty();
        }

        var interim = new HashMap<>(board.pieces());
        interim.put(middle, interim.remove(from));
        Square king = AttackDetector.kingSquare(interim, knight.color());
        if (AttackDetector.isAttacked(interim, king, knight.color().opponent(), walls)) {
            return Optional.empty();
        }
        return capture(ready, new Move(from, target), knight, victim == null ? null : target, walls, true);
    }

    private static Optional<OrdinaryMoves.Transition> capture(ReadyPosition ready, Move move, Piece piece, Square target,
                                                               Set<Square> walls, boolean nonlinear) {
        return target != null && ready.magic().affects(Kind.SHIELD, ready.pieceIds().get(target))
                ? OrdinaryMoves.collide(ready.board(), move, piece, target, walls, nonlinear)
                : OrdinaryMoves.simulate(ready.board(), move, piece, target, null, walls);
    }

    private static boolean empty(Position board, Square square, Set<Square> walls) {
        return !board.pieces().containsKey(square) && !walls.contains(square);
    }

    private static List<Square> knightLandings(Square origin) {
        var landings = new ArrayList<Square>(8);
        for (int rank = origin.rank() - 2; rank <= origin.rank() + 2; rank++) {
            for (int file = origin.file() - 2; file <= origin.file() + 2; file++) {
                destination(file, rank).filter(target -> AttackDetector.isKnightJump(origin, target))
                        .ifPresent(landings::add);
            }
        }
        return landings;
    }

    private static Optional<Square> destination(int file, int rank) {
        return file >= 0 && file < Position.SIZE && rank >= 0 && rank < Position.SIZE
                ? Optional.of(new Square(file, rank)) : Optional.empty();
    }

    public enum Restriction {
        WRONG_TURN,
        INSUFFICIENT_MANA,
        COOLDOWN,
        FROZEN,
        STUNNED
    }
}
