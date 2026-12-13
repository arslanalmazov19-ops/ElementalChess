package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Effect.PieceTarget;
import com.elementalchess.engine.model.Effect.CellTarget;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position.Square;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Rule state for a game. Position alone remains the board used by classical Perft. */
public record ReadyPosition(Position board, Map<Square, PieceId> pieceIds, Optional<PieceId> enPassantPawn,
                            MagicState magic, long halfTurn) {
    public ReadyPosition {
        Objects.requireNonNull(board);
        pieceIds = Map.copyOf(pieceIds);
        Objects.requireNonNull(enPassantPawn);
        Objects.requireNonNull(magic);
        var liveIds = new HashSet<>(pieceIds.values());
        if (!pieceIds.keySet().equals(board.pieces().keySet()) || liveIds.size() != pieceIds.size()) {
            throw new IllegalArgumentException("Each occupied square needs a distinct piece ID");
        }
        if (halfTurn < 0 || !liveIds.containsAll(magic.cooldowns().keySet())) {
            throw new IllegalArgumentException("Invalid half-turn or cooldown owner");
        }
        if (enPassantPawn.isPresent()) {
            var right = board.enPassant().orElseThrow(() -> new IllegalArgumentException("Missing en passant right"));
            if (!enPassantPawn.orElseThrow().equals(pieceIds.get(right.landing()))) {
                throw new IllegalArgumentException("En passant pawn is missing from its landing square");
            }
        }
        for (Effect effect : magic.effects()) {
            if (effect.createdAt() > halfTurn || effect.expiresAt() <= halfTurn
                    || (effect.target() instanceof PieceTarget target && !liveIds.contains(target.id()))
                    || (effect.target() instanceof CellTarget target && board.pieces().containsKey(target.square()))) {
                throw new IllegalArgumentException("Effect has no live target or is outside its lifetime");
            }
        }
    }

    public static ReadyPosition start(Position board) {
        return start(board, GameMode.MAGIC);
    }

    public static ReadyPosition start(Position board, GameMode mode) {
        var ids = new HashMap<Square, PieceId>();
        for (Square square : board.pieces().keySet()) {
            ids.put(square, PieceId.startingAt(square));
        }
        var pawn = board.enPassant().map(Position.EnPassantRight::landing)
                .filter(square -> board.pieceAt(square).filter(piece -> piece.type() == Type.PAWN).isPresent())
                .map(ids::get);
        var magic = mode == GameMode.MAGIC ? MagicState.opening() : MagicState.CLASSIC;
        return new ReadyPosition(board, ids, pawn, magic, 0);
    }

    public Optional<PieceId> pieceIdAt(Square square) {
        return Optional.ofNullable(pieceIds.get(square));
    }

    public Optional<Square> squareOf(PieceId id) {
        return pieceIds.entrySet().stream()
                .filter(entry -> entry.getValue().equals(id)).map(Map.Entry::getKey).findFirst();
    }

    public boolean hasOriginalCastlingPieces(CastlingRight right) {
        return isOriginal(right.kingHome(), Type.KING, right) && isOriginal(right.rookHome(), Type.ROOK, right);
    }

    private boolean isOriginal(Square home, Type type, CastlingRight right) {
        Piece piece = board.pieces().get(home);
        return piece != null && piece.type() == type && piece.color() == right.color()
                && PieceId.startingAt(home).equals(pieceIds.get(home));
    }
}
