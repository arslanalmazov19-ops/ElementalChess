package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.Effect.CellTarget;
import com.elementalchess.engine.model.Effect.PieceTarget;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.model.ReadyPosition;
import com.elementalchess.engine.rules.OrdinaryMoves;
import com.elementalchess.engine.transition.TurnTransition;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

record MagicRepetitionKey(RepetitionKey board, Mana mana, Map<Square, Integer> cooldowns, Set<EffectKey> effects,
                          boolean beforeFirstMove) {
    static MagicRepetitionKey of(ReadyPosition ready) {
        var position = ready.board();
        var rights = position.castlingRights().stream().filter(ready::hasOriginalCastlingPieces)
                .collect(Collectors.toUnmodifiableSet());
        boolean canCaptureEnPassant = OrdinaryMoves.enPassantCandidates(position)
                .anyMatch(move -> TurnTransition.tryMove(ready, move).isPresent());
        var boardKey = new RepetitionKey(position.pieces(), position.activeColor(), rights,
                canCaptureEnPassant ? position.enPassant() : Optional.empty());

        var cooldowns = new HashMap<Square, Integer>();
        ready.pieceIds().forEach((square, id) -> {
            int remaining = ready.magic().cooldown(id);
            if (remaining > 0) {
                cooldowns.put(square, remaining);
            }
        });
        var effects = ready.magic().effects().stream()
                .map(effect -> effectKey(ready, effect)).collect(Collectors.toUnmodifiableSet());
        return new MagicRepetitionKey(boardKey, ready.magic().mana(), Map.copyOf(cooldowns), effects, ready.halfTurn() == 0);
    }

    private static EffectKey effectKey(ReadyPosition position, Effect effect) {
        Square square = switch (effect.target()) {
            case PieceTarget target -> position.squareOf(target.id()).orElseThrow();
            case CellTarget target -> target.square();
        };
        return new EffectKey(effect.kind(), effect.owner(), square, effect.remainingHalfTurns(position.halfTurn()));
    }

    record EffectKey(Effect.Kind kind, Color owner, Square target, long remainingHalfTurns) {
    }
}
