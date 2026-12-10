package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Position.Square;

import java.util.Optional;

public record MoveRecord(Move move, Piece piece, Optional<Capture> capture, Optional<CastlingRight> castling) {
    public record Capture(Square square, Piece piece) {
    }
}
