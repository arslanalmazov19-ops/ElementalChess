package com.elementalchess.engine.rules;

import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.MoveRecord.Capture;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.EnPassantRight;
import com.elementalchess.engine.model.Position.Square;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class OrdinaryMoves {
    private static final Predicate<Square> UNPROTECTED = square -> false;
    private static final List<Type> PROMOTIONS = List.of(Type.QUEEN, Type.ROOK, Type.BISHOP, Type.KNIGHT);
    private static final List<Square> SQUARES = IntStream.range(0, Position.SIZE * Position.SIZE)
            .mapToObj(index -> new Square(index % Position.SIZE, index / Position.SIZE))
            .toList();

    private OrdinaryMoves() {
    }

    public static Stream<Transition> legalMoves(Position position) {
        return legalMoves(position, Set.of());
    }

    public static Stream<Transition> legalMoves(Position position, Set<Square> walls) {
        return legalMoves(position, walls, UNPROTECTED);
    }

    public static Stream<Transition> legalMoves(Position position, Set<Square> walls, Predicate<Square> shielded) {
        return SQUARES.stream()
                .filter(from -> position.pieceAt(from).filter(piece -> piece.color() == position.activeColor()).isPresent())
                .flatMap(from -> candidates(position.pieces().get(from), from, shielded))
                .map(move -> tryMove(position, move, walls, shielded))
                .flatMap(Optional::stream);
    }

    static Stream<Move> candidates(Piece piece, Square from) {
        return candidates(piece, from, UNPROTECTED);
    }

    private static Stream<Move> candidates(Piece piece, Square from, Predicate<Square> shielded) {
        return SQUARES.stream()
                .filter(to -> !from.equals(to))
                .flatMap(to -> promotes(piece, to) && !shielded.test(to)
                        ? PROMOTIONS.stream().map(type -> new Move(from, to, type))
                        : Stream.of(new Move(from, to)));
    }

    /** Simulates one action, without updating game history, repetition counts or outcome. */
    public static Optional<Transition> tryMove(Position position, Move move) {
        return tryMove(position, move, Set.of());
    }

    public static Optional<Transition> tryMove(Position position, Move move, Set<Square> walls) {
        return tryMove(position, move, walls, UNPROTECTED);
    }

    public static Optional<Transition> tryMove(Position position, Move move, Set<Square> walls, Predicate<Square> shielded) {
        Map<Square, Piece> pieces = position.pieces();
        Square from = move.from();
        Square to = move.to();
        Piece piece = pieces.get(from);
        Piece target = pieces.get(to);
        if (piece == null || piece.color() != position.activeColor() || from.equals(to)
                || (target != null && (target.color() == piece.color() || target.type() == Type.KING))
                || walls.contains(to)) {
            return Optional.empty();
        }
        if (!validPromotion(piece, to, move.promotion())
                && !(target != null && move.promotion().isEmpty() && promotes(piece, to) && shielded.test(to))) {
            return Optional.empty();
        }

        Square captureSquare = target == null ? null : to;
        CastlingRight castling = null;
        if (piece.type() == Type.PAWN) {
            if (to.file() == from.file()) {
                if (!canAdvancePawn(pieces, piece.color(), from, to, walls)) {
                    return Optional.empty();
                }
            } else if (!AttackDetector.attacks(pieces, piece, from, to, walls)) {
                return Optional.empty();
            } else if (captureSquare == null) {
                captureSquare = enPassantCapture(position, from, to);
                if (captureSquare == null) {
                    return Optional.empty();
                }
            }
        } else if (piece.type() == Type.KING && Math.abs(to.file() - from.file()) == 2) {
            castling = legalCastling(position, move, piece.color(), walls);
            if (castling == null) {
                return Optional.empty();
            }
        } else if (!AttackDetector.attacks(pieces, piece, from, to, walls)) {
            return Optional.empty();
        }

        if (captureSquare != null && shielded.test(captureSquare)) {
            return move.promotion().isPresent() ? Optional.empty()
                    : collide(position, move, piece, captureSquare, walls, piece.type() == Type.KNIGHT);
        }
        return simulate(position, move, piece, captureSquare, castling, walls);
    }

    static Optional<Transition> collide(Position board, Move attempted, Piece piece, Square shield, Set<Square> walls,
                                        boolean nonlinear) {
        Square from = attempted.from();
        Square landing = from;
        if (!nonlinear && shield.equals(attempted.to())) {
            var back = new Square(shield.file() + Integer.compare(from.file(), shield.file()),
                    shield.rank() + Integer.compare(from.rank(), shield.rank()));
            if (!board.pieces().containsKey(back) && !walls.contains(back)) {
                landing = back;
            }
        }
        var impact = new MoveRecord.Impact(MoveRecord.Impact.Kind.COLLISION, shield, Optional.of(attempted));
        if (!landing.equals(from)) {
            return simulate(board, new Move(from, landing), piece, null, null, walls)
                    .map(result -> new Transition(result.position(), new MoveRecord(from, result.playedMove().movement(),
                            piece, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(impact))));
        }
        Square king = AttackDetector.kingSquare(board.pieces(), piece.color());
        if (AttackDetector.isAttacked(board.pieces(), king, piece.color().opponent(), walls)) {
            return Optional.empty();
        }
        return Optional.of(new Transition(stationaryTurn(board), new MoveRecord(from, Optional.empty(), piece,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(impact))));
    }

    public static Position stationaryTurn(Position board) {
        return new Position(board.pieces(), board.activeColor().opponent(), board.castlingRights(),
                Optional.empty(), board.quietHalfTurns() + 1);
    }

    // Shared board relocation after geometry and capture-square validation by the action's rule.
    static Optional<Transition> simulate(Position position, Move move, Piece piece, Square captureSquare,
                                         CastlingRight castling, Set<Square> walls) {
        Square from = move.from();
        Square to = move.to();
        var updated = new HashMap<>(position.pieces());
        updated.remove(from);
        Capture capture = null;
        if (captureSquare != null) {
            capture = new Capture(captureSquare, updated.remove(captureSquare));
        }
        Piece arriving = move.promotion().map(type -> new Piece(type, piece.color())).orElse(piece);
        updated.put(to, arriving);
        if (castling != null) {
            updated.put(castling.rookDestination(), updated.remove(castling.rookHome()));
        }
        Square king = piece.type() == Type.KING ? to : AttackDetector.kingSquare(updated, piece.color());
        if (AttackDetector.isAttacked(updated, king, piece.color().opponent(), walls)) {
            return Optional.empty();
        }

        Optional<EnPassantRight> enPassant = newEnPassantRight(arriving, move);
        int quietHalfTurns = piece.type() == Type.PAWN || capture != null ? 0 : position.quietHalfTurns() + 1;
        var next = new Position(updated, piece.color().opponent(),
                remainingRights(position, piece, from, capture), enPassant, quietHalfTurns);
        var played = new MoveRecord(move, piece, Optional.ofNullable(capture), Optional.ofNullable(castling));
        return Optional.of(new Transition(next, played));
    }

    public static boolean hasLegalEnPassant(Position position) {
        return enPassantCandidates(position).anyMatch(move -> tryMove(position, move).isPresent());
    }

    public static Stream<Move> enPassantCandidates(Position position) {
        EnPassantRight right = position.enPassant().orElse(null);
        if (right == null || position.pieces().containsKey(right.crossed())) {
            return Stream.empty();
        }
        int file = right.landing().file();
        return IntStream.of(file - 1, file + 1)
                .filter(adjacent -> adjacent >= 0 && adjacent < Position.SIZE)
                .mapToObj(adjacent -> new Square(adjacent, right.landing().rank()))
                .filter(from -> enPassantCapture(position, from, right.crossed()) != null)
                .flatMap(from -> promotionChoices(position.pieces().get(from), right.crossed())
                        .map(promotion -> new Move(from, right.crossed(), promotion)));
    }

    private static Square enPassantCapture(Position position, Square from, Square to) {
        EnPassantRight right = position.enPassant().orElse(null);
        Color active = position.activeColor();
        if (right == null || !right.crossed().equals(to) || from.rank() != right.landing().rank()
                || right.landing().file() != to.file() || Math.abs(from.file() - to.file()) != 1
                || to.rank() - from.rank() != active.pawnStep()) {
            return null;
        }
        Piece moving = position.pieces().get(from);
        Piece captured = position.pieces().get(right.landing());
        return isPiece(moving, Type.PAWN, active) && isPiece(captured, Type.PAWN, active.opponent())
                ? right.landing() : null;
    }

    private static boolean canAdvancePawn(Map<Square, Piece> pieces, Color color, Square from, Square to,
                                          Set<Square> walls) {
        if (pieces.containsKey(to)) {
            return false;
        }
        int step = color.pawnStep();
        int distance = to.rank() - from.rank();
        if (distance == step) {
            return true;
        }
        if (distance != 2 * step || from.rank() != color.homeRank() + step) {
            return false;
        }
        Square crossed = new Square(from.file(), from.rank() + step);
        return !pieces.containsKey(crossed) && !walls.contains(crossed);
    }

    private static boolean promotes(Piece piece, Square to) {
        return piece.type() == Type.PAWN && to.rank() == piece.color().opponent().homeRank();
    }

    static Stream<Optional<Type>> promotionChoices(Piece piece, Square to) {
        return promotes(piece, to) ? PROMOTIONS.stream().map(Optional::of) : Stream.of(Optional.empty());
    }

    static boolean validPromotion(Piece piece, Square to, Optional<Type> promotion) {
        return promotes(piece, to) ? promotion.filter(PROMOTIONS::contains).isPresent() : promotion.isEmpty();
    }

    private static Optional<EnPassantRight> newEnPassantRight(Piece piece, Move move) {
        Square from = move.from();
        Square to = move.to();
        if (piece.type() == Type.PAWN && from.file() == to.file()
                && to.rank() - from.rank() == 2 * piece.color().pawnStep()) {
            return Optional.of(new EnPassantRight(to, new Square(from.file(), from.rank() + piece.color().pawnStep())));
        }
        return Optional.empty();
    }

    private static CastlingRight legalCastling(Position position, Move move, Color color, Set<Square> walls) {
        for (CastlingRight right : position.castlingRights()) {
            if (right.color() == color && right.kingHome().equals(move.from())
                    && right.kingDestination().equals(move.to()) && safeCastlingTransit(position, right, walls)) {
                return right;
            }
        }
        return null;
    }

    private static boolean safeCastlingTransit(Position position, CastlingRight right, Set<Square> walls) {
        Map<Square, Piece> pieces = position.pieces();
        Square from = right.kingHome();
        Square rook = right.rookHome();
        Color opponent = right.color().opponent();
        if (!isPiece(pieces.get(rook), Type.ROOK, right.color())
                || AttackDetector.isAttacked(pieces, from, opponent, walls)) {
            return false;
        }
        int step = Integer.compare(rook.file(), from.file());
        for (int file = from.file() + step; file != rook.file(); file += step) {
            Square square = new Square(file, from.rank());
            if (pieces.containsKey(square) || walls.contains(square)) {
                return false;
            }
        }
        var transit = new HashMap<>(pieces);
        transit.put(right.rookDestination(), transit.remove(from));
        return !AttackDetector.isAttacked(transit, right.rookDestination(), opponent, walls);
    }

    private static Set<CastlingRight> remainingRights(Position position, Piece moving, Square from, Capture capture) {
        return position.castlingRights().stream()
                .filter(right -> !losesRight(right, moving, from))
                .filter(right -> capture == null || !losesRight(right, capture.piece(), capture.square()))
                .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean losesRight(CastlingRight right, Piece piece, Square square) {
        return right.color() == piece.color()
                && (piece.type() == Type.KING || (piece.type() == Type.ROOK && right.rookHome().equals(square)));
    }

    private static boolean isPiece(Piece piece, Type type, Color color) {
        return piece != null && piece.type() == type && piece.color() == color;
    }

    public record Transition(Position position, MoveRecord playedMove) {
    }
}
