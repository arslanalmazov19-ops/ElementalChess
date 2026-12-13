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
        Sprite sprite = spriteFor(piece.type());
        boolean white = piece.color() == Piece.Color.WHITE;
        int extent = spriteExtent(square);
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

    static void drawSpectralSilhouette(GraphicsContext graphics, Piece.Type type, int x, int y, int square, Color color) {
        String[] rows = spriteFor(type).silhouette();
        int extent = spriteExtent(square);
        int inset = (square - extent) / 2;
        double pixel = (double) extent / SPRITE_SIZE;
        graphics.setFill(color);
        for (int row = 0; row < rows.length; row++) {
            String mask = rows[row];
            int top = (int) Math.round(y + inset + row * pixel);
            int bottom = (int) Math.round(y + inset + (row + 1) * pixel);
            for (int column = 0; column < mask.length(); column++) {
                if (mask.charAt(column) == '.') continue;
                int start = column;
                while (column + 1 < mask.length() && mask.charAt(column + 1) != '.') column++;
                int left = (int) Math.round(x + inset + start * pixel);
                int right = (int) Math.round(x + inset + (column + 1) * pixel);
                graphics.fillRect(left - 1, top - 1, right - left + 2, bottom - top + 2);
            }
        }
    }

    private static int spriteExtent(int square) {
        int preferred = Math.max(2 * SPRITE_SIZE, square * 4 / 5);
        return Math.min(preferred, Math.max(1, square - 3));
    }

    static void drawSymbol(GraphicsContext graphics, Piece.Type type, double width, double height) {
        Sprite sprite = spriteFor(type);
        String[] symbol = sprite.symbol();
        int columns = symbol[0].length();
        double pixel = Math.floor(Math.min(width / columns, height / symbol.length));
        drawMask(graphics, symbol, (width - columns * pixel) / 2, (height - symbol.length * pixel) / 2,
                pixel, sprite.accent(), sprite.highlight(), OUTLINE, 0);
    }

    private static Sprite spriteFor(Piece.Type type) {
        return switch (type) {
            case KING -> KING;
            case QUEEN -> QUEEN;
            case ROOK -> ROOK;
            case BISHOP -> BISHOP;
            case KNIGHT -> KNIGHT;
            case PAWN -> PAWN;
        };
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
