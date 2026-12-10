package com.elementalchess.app.view;

import com.elementalchess.engine.model.Piece;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

final class PixelPieces {
    private static final int SPRITE_SIZE = 13;
    private static final Color WHITE_FILL = Color.web("#FFF5DB");
    private static final Color WHITE_SHADE = Color.web("#CAB998");
    private static final Color BLACK_FILL = Color.web("#272D38");
    private static final Color BLACK_SHADE = Color.web("#566175");
    private static final Color OUTLINE = Color.web("#151922");
    private static final Color IVORY_INLAY_EDGE = Color.web("#66594A");

    // Inlays sit on a 26×26 grid, twice the silhouette resolution on each axis.
    // '.' is transparent, '#' is fill, '+' is a second tone and 'o' is the inlay edge.
    private static final Sprite KING = new Sprite("""
            ......#......
            .....###.....
            ......#......
            ...#######...
            ..#########..
            ..#+#####++..
            ...#######...
            ....#####....
            ....####+....
            ...#######...
            ..#########..
            ..+++++++++..
            .###########.
            """, 9, 8, "#E4BA55", """
            oooooooo
            o##+###o
            o##+###o
            o##+###o
            .o####o.
            .o####o.
            ..o##o..
            ...oo...
            """);
    private static final Sprite QUEEN = new Sprite("""
            ......#......
            ..#...#...#..
            ..##.###.##..
            ...#######...
            ...#######...
            ....+###+....
            ....#####....
            ....####+....
            ...#######...
            ...+#####+...
            ..#########..
            ..+++++++++..
            .###########.
            """, 9, 5, "#B38AE8", """
            ...oo...
            ..o++o..
            .o+###o.
            o+#####o
            o######o
            .o####o.
            ..o##o..
            ...oo...
            """);
    private static final Sprite ROOK = new Sprite("""
            ..##.###.##..
            ..##.###.##..
            ..#########..
            ..+++++++++..
            ...#######...
            ....####+....
            ....####+....
            ....####+....
            ....#####....
            ...#######...
            ..#########..
            ..+++++++++..
            .###########.
            """, 9, 9, "#C49A70", """
            .ooo..oo
            .o##oo#o
            .o##+#o.
            .o###o..
            .o##+#o.
            .o##oo#o
            .o##o.oo
            .o##o...
            .oooo...
            """);
    private static final Sprite BISHOP = new Sprite("""
            ......#......
            .....###.....
            ....###......
            ...###.##....
            ...##.####...
            ...######+...
            ....####+....
            .....###.....
            ....+++++....
            ...#######...
            ..#########..
            ..+++++++++..
            .###########.
            """, 8, 14, "#64C9F5", """
            ....o....
            ...o#o...
            .oo###oo.
            o#oo#oo#o
            .o#o#o#o.
            ..o#+#o..
            .o#o#o#o.
            o#oo#oo#o
            .oo###oo.
            ...o#o...
            ....o....
            """);
    private static final Sprite KNIGHT = new Sprite("""
            .......#.....
            .....###.....
            ....#####....
            ...##+####...
            ..#########..
            .####.+####..
            .###..+####..
            ..#..+#####..
            ....+######..
            ...########..
            ..#########..
            ..+++++++++..
            .###########.
            """, 10, 12, "#6ACBA2", """
            ....oo....
            ...o+#o...
            ..o####o..
            .o##oo##o.
            ..oo..oo..
            ....oo....
            ...o+#o...
            ..o####o..
            .o##oo##o.
            ..oo..oo..
            """);
    private static final Sprite PAWN = new Sprite("""
            .............
            .............
            .....###.....
            ....####+....
            ....####+....
            .....###.....
            ....+++++....
            .....###.....
            ....####+....
            ....#####....
            ...#######...
            ..+++++++++..
            .###########.
            """, 10, 13, "#F18B49", """
            ...o..
            ..o#o.
            ..o##o
            .oo##o
            o####o
            o#+##o
            .o##o.
            ..oo..
            """);

    private PixelPieces() {
    }

    static void draw(GraphicsContext graphics, Piece piece, int x, int y, int square) {
        Sprite sprite = switch (piece.type()) {
            case KING -> KING;
            case QUEEN -> QUEEN;
            case ROOK -> ROOK;
            case BISHOP -> BISHOP;
            case KNIGHT -> KNIGHT;
            case PAWN -> PAWN;
        };
        boolean white = piece.color() == Piece.Color.WHITE;
        int preferredExtent = Math.max(2 * SPRITE_SIZE, square * 4 / 5);
        int availableExtent = Math.max(1, square - 3);
        int extent = Math.min(preferredExtent, availableExtent);
        int inset = (square - extent) / 2;
        double pixel = (double) extent / SPRITE_SIZE;
        Color fill = white ? WHITE_FILL : BLACK_FILL;
        Color shade = white ? WHITE_SHADE : BLACK_SHADE;
        drawMask(graphics, sprite.silhouette(), x + inset, y + inset, pixel, fill, shade, OUTLINE, 1);
        drawMask(graphics, sprite.silhouette(), x + inset, y + inset, pixel, fill, shade, OUTLINE, 0);

        double detailPixel = pixel / 2;
        double symbolX = x + inset + sprite.symbolColumn() * detailPixel;
        double symbolY = y + inset + sprite.symbolRow() * detailPixel;
        Color inlayEdge = white ? IVORY_INLAY_EDGE : OUTLINE;
        drawMask(graphics, sprite.symbol(), symbolX, symbolY, detailPixel,
                sprite.accent(), sprite.highlight(), inlayEdge, 0);
    }

    private static void drawMask(GraphicsContext graphics, String[] rows, double x, double y,
                                 double pixel, Color fill, Color shade, Color edge, int border) {
        for (int row = 0; row < rows.length; row++) {
            int top = (int) Math.round(y + row * pixel);
            int bottom = (int) Math.round(y + (row + 1) * pixel);
            for (int column = 0; column < rows[row].length(); column++) {
                char cell = rows[row].charAt(column);
                if (cell != '.') {
                    int left = (int) Math.round(x + column * pixel);
                    int right = (int) Math.round(x + (column + 1) * pixel);
                    graphics.setFill(border > 0 ? OUTLINE : switch (cell) {
                        case '+' -> shade;
                        case 'o' -> edge;
                        default -> fill;
                    });
                    graphics.fillRect(left - border, top - border,
                            right - left + 2 * border, bottom - top + 2 * border);
                }
            }
        }
    }

    private record Sprite(String[] silhouette, int symbolColumn, int symbolRow, String[] symbol,
                          Color accent, Color highlight) {
        private Sprite(String silhouette, int symbolColumn, int symbolRow, String accent, String symbol) {
            this(silhouette, symbolColumn, symbolRow, Color.web(accent), symbol);
        }

        private Sprite(String silhouette, int symbolColumn, int symbolRow, Color accent, String symbol) {
            this(silhouette.split("\n"), symbolColumn, symbolRow, symbol.split("\n"),
                    accent, accent.interpolate(Color.WHITE, 0.28));
        }
    }
}
