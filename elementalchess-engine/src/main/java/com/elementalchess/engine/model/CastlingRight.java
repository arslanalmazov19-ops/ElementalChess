package com.elementalchess.engine.model;

import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position.Square;

/** A right is removed permanently when its original king or rook moves or the rook is captured. */
public enum CastlingRight {
    WHITE_SHORT(Color.WHITE, 7),
    WHITE_LONG(Color.WHITE, 0),
    BLACK_SHORT(Color.BLACK, 7),
    BLACK_LONG(Color.BLACK, 0);

    private final Color color;
    private final Square rookHome;

    CastlingRight(Color color, int rookFile) {
        this.color = color;
        rookHome = new Square(rookFile, color.homeRank());
    }

    public Color color() {
        return color;
    }

    public Square rookHome() {
        return rookHome;
    }

    public Square kingHome() {
        return new Square(4, color.homeRank());
    }

    public Square kingDestination() {
        return new Square(rookHome.file() == 7 ? 6 : 2, color.homeRank());
    }

    public Square rookDestination() {
        return new Square(rookHome.file() == 7 ? 5 : 3, color.homeRank());
    }
}
