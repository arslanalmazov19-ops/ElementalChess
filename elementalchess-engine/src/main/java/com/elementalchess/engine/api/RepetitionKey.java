package com.elementalchess.engine.api;

import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.EnPassantRight;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.rules.OrdinaryMoves;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

record RepetitionKey(Map<Square, Piece> pieces, Color activeColor, Set<CastlingRight> castlingRights,
                     Optional<EnPassantRight> enPassant) {
    static RepetitionKey of(Position position) {
        Optional<EnPassantRight> effectiveRight = OrdinaryMoves.hasLegalEnPassant(position)
                ? position.enPassant() : Optional.empty();
        return new RepetitionKey(position.pieces(), position.activeColor(), position.castlingRights(), effectiveRight);
    }
}
