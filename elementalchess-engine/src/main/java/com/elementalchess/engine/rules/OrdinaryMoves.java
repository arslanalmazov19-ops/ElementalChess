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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class OrdinaryMoves {
    private static final List<Type> PROMOTIONS = List.of(Type.QUEEN, Type.ROOK, Type.BISHOP, Type.KNIGHT);
    private static final List<Square> SQUARES = IntStream.range(0, Position.SIZE * Position.SIZE)
            .mapToObj(index -> new Square(index % Position.SIZE, index / Position.SIZE))
            .toList();

    private OrdinaryMoves() {
    }

    public static Stream<Transition> legalMoves(Position position) {
        return SQUARES.stream()
                .filter(from -> position.pieceAt(from).filter(piece -> piece.color() == position.activeColor()).isPresent())
                .flatMap(from -> candidates(position.pieces().get(from), from))
                .map(move -> tryMove(position, move))
                .flatMap(Optional::stream);
    }

    private static Stream<Move> candidates(Piece piece, Square from) {
        return SQUARES.stream()
                .filter(to -> !from.equals(to))
                .flatMap(to -> promotes(piece, to)
                        ? PROMOTIONS.stream().map(type -> new Move(from, to, type))
                        : Stream.of(new Move(from, to)));
    }

    /** Simulates one action, without updating game history, repetition counts or outcome. */
    public static Optional<Transition> tryMove(Position position, Move move) {
        Map<Square, Piece> pieces = position.pieces();
        Square from = move.from();
        Square to = move.to();
        Piece piece = pieces.get(from);
        Piece target = pieces.get(to);
        if (piece == null || piece.color() != position.activeColor() || from.equals(to)
                || (target != null && (target.color() == piece.color() || target.type() == Type.KING))
                || !validPromotion(piece, move)) {
            return Optional.empty();
        }

        Square captureSquare = target == null ? null : to;
        CastlingRight castling = null;
        if (piece.type() == Type.PAWN) {
            if (to.file() == from.file()) {
                if (!canAdvancePawn(pieces, piece.color(), from, to)) {
                    return Optional.empty();
                }
            } else if (!AttackDetector.attacks(pieces, piece, from, to)) {
                return Optional.empty();
            } else if (captureSquare == null) {
                captureSquare = enPassantCapture(position, from, to);
                if (captureSquare == null) {
                    return Optional.empty();
                }
            }
        } else if (piece.type() == Type.KING && Math.abs(to.file() - from.file()) == 2) {
            castling = legalCastling(position, move, piece.color());
            if (castling == null) {
                return Optional.empty();
            }
        } else if (!AttackDetector.attacks(pieces, piece, from, to)) {
            return Optional.empty();
        }

        var updated = new HashMap<>(pieces);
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
        if (AttackDetector.isAttacked(updated, king, piece.color().opponent())) {
            return Optional.empty();
        }

        Optional<EnPassantRight> enPassant = newEnPassantRight(piece, move);
        int quietHalfTurns = piece.type() == Type.PAWN || capture != null ? 0 : position.quietHalfTurns() + 1;
        var next = new Position(updated, piece.color().opponent(),
                remainingRights(position, piece, from, capture), enPassant, quietHalfTurns);
        var played = new MoveRecord(move, piece, Optional.ofNullable(capture), Optional.ofNullable(castling));
        return Optional.of(new Transition(next, played));
    }

    public static boolean hasLegalEnPassant(Position position) {
        EnPassantRight right = position.enPassant().orElse(null);
        if (right == null || position.pieces().containsKey(right.crossed())) {
            return false;
        }
        int file = right.landing().file();
        for (int offset : new int[]{-1, 1}) {
            int adjacent = file + offset;
            if (adjacent >= 0 && adjacent < Position.SIZE) {
                Square from = new Square(adjacent, right.landing().rank());
                if (enPassantCapture(position, from, right.crossed()) != null
                        && tryMove(position, new Move(from, right.crossed())).isPresent()) {
                    return true;
                }
            }
        }
        return false;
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

    private static boolean canAdvancePawn(Map<Square, Piece> pieces, Color color, Square from, Square to) {
        if (pieces.containsKey(to)) {
            return false;
        }
        int step = color.pawnStep();
        int distance = to.rank() - from.rank();
        return distance == step || (distance == 2 * step && from.rank() == color.homeRank() + step
                && !pieces.containsKey(new Square(from.file(), from.rank() + step)));
    }

    private static boolean promotes(Piece piece, Square to) {
        return piece.type() == Type.PAWN && to.rank() == piece.color().opponent().homeRank();
    }

    private static boolean validPromotion(Piece piece, Move move) {
        return promotes(piece, move.to())
                ? move.promotion().filter(PROMOTIONS::contains).isPresent()
                : move.promotion().isEmpty();
    }

    private static Optional<EnPassantRight> newEnPassantRight(Piece piece, Move move) {
        Square from = move.from();
        Square to = move.to();
        if (piece.type() == Type.PAWN && Math.abs(to.rank() - from.rank()) == 2) {
            return Optional.of(new EnPassantRight(to, new Square(from.file(), from.rank() + piece.color().pawnStep())));
        }
        return Optional.empty();
    }

    private static CastlingRight legalCastling(Position position, Move move, Color color) {
        for (CastlingRight right : position.castlingRights()) {
            if (right.color() == color && right.kingHome().equals(move.from())
                    && right.kingDestination().equals(move.to()) && safeCastlingTransit(position, right)) {
                return right;
            }
        }
        return null;
    }

    private static boolean safeCastlingTransit(Position position, CastlingRight right) {
        Map<Square, Piece> pieces = position.pieces();
        Square from = right.kingHome();
        Square rook = right.rookHome();
        Color opponent = right.color().opponent();
        if (!isPiece(pieces.get(rook), Type.ROOK, right.color()) || AttackDetector.isAttacked(pieces, from, opponent)) {
            return false;
        }
        int step = Integer.compare(rook.file(), from.file());
        for (int file = from.file() + step; file != rook.file(); file += step) {
            if (pieces.containsKey(new Square(file, from.rank()))) {
                return false;
            }
        }
        var transit = new HashMap<>(pieces);
        transit.put(right.rookDestination(), transit.remove(from));
        return !AttackDetector.isAttacked(transit, right.rookDestination(), opponent);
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
