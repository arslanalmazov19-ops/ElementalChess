package com.elementalchess.app.view;

import com.elementalchess.engine.model.Piece;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Uses the complete sprite canvas so distinct piece heights share one baseline. */
public final class PieceSprites {
    private static final String ROOT = "/com/elementalchess/app/assets/pieces/";
    private static final int SIZE = 256;
    private static final int SILHOUETTE_ALPHA = 48;
    private static final int BASE_ROWS = 14;
    private static final int OUTLINE_RADIUS = 8;
    private static final RadialGradient LIGHT_SQUARE_SHADOW = shadow(0.30);
    private static final RadialGradient DARK_SQUARE_SHADOW = shadow(0.24);

    private PieceSprites() {
    }

    public static ImageView icon(Piece piece, double size) {
        var view = new ImageView(image(piece));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    public static Image imageFor(Piece piece) {
        return image(piece);
    }

    static void draw(GraphicsContext graphics, Piece piece, double x, double y, double size) {
        graphics.drawImage(image(piece), x, y, size, size);
    }

    static void drawOnBoard(GraphicsContext graphics, Piece piece, double x, double y, double size,
                            boolean lightSquare) {
        var sprite = Sprites.CACHE.pieces().get(piece);
        var silhouette = sprite.silhouette();
        // A shallow fade across the contact area just under the opaque base.
        double width = silhouette.baseWidth() * size * 1.10;
        double height = size * 0.09;
        graphics.setFill(lightSquare ? LIGHT_SQUARE_SHADOW : DARK_SQUARE_SHADOW);
        graphics.fillOval(x + silhouette.baseCenter() * size - width / 2,
                y + (silhouette.base() + 0.012) * size - height / 2, width, height);
        graphics.drawImage(sprite.image(), x, y, size, size);
    }

    private static RadialGradient shadow(double opacity) {
        return new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(20, 25, 23, opacity)),
                new Stop(0.55, Color.rgb(20, 25, 23, opacity * 0.56)),
                new Stop(1, Color.rgb(20, 25, 23, 0)));
    }

    static void drawRookOutline(GraphicsContext graphics, Piece.Color side, double x, double y, double size) {
        graphics.drawImage(Sprites.CACHE.rookOutlines().get(side), x, y, size, size);
    }

    static Image image(Piece piece) {
        return Sprites.CACHE.pieces().get(piece).image();
    }

    static Silhouette silhouette(Piece piece) {
        return Sprites.CACHE.pieces().get(piece).silhouette();
    }

    static String resourcePath(Piece piece) {
        return ROOT + piece.color().name().toLowerCase(Locale.ROOT) + "/"
                + piece.type().name().toLowerCase(Locale.ROOT) + ".png";
    }

    static Image decode(String path, InputStream stream) {
        if (stream == null) {
            throw new IllegalStateException("Missing piece sprite: " + path);
        }
        var image = new Image(stream);
        if (image.isError() || image.getWidth() != SIZE || image.getHeight() != SIZE) {
            throw new IllegalStateException("Invalid " + SIZE + "×" + SIZE + " piece sprite: " + path,
                    image.getException());
        }
        var reader = image.getPixelReader();
        for (int index = 0; index < SIZE; index++) {
            if (((reader.getArgb(index, 0) | reader.getArgb(index, SIZE - 1)
                    | reader.getArgb(0, index) | reader.getArgb(SIZE - 1, index)) >>> 24) != 0) {
                throw new IllegalStateException("Piece sprite needs transparent edges: " + path);
            }
        }
        boolean hasVisiblePixel = false;
        for (int y = 1; y < SIZE - 1 && !hasVisiblePixel; y++) {
            for (int x = 1; x < SIZE - 1; x++) {
                hasVisiblePixel |= (reader.getArgb(x, y) >>> 24) >= SILHOUETTE_ALPHA;
            }
        }
        if (!hasVisiblePixel) {
            throw new IllegalStateException("Piece sprite needs visible artwork: " + path);
        }
        return image;
    }

    private static final class Sprites {
        private static final SpriteSet CACHE = loadAll();

        private static SpriteSet loadAll() {
            var sprites = new HashMap<Piece, Sprite>();
            var rookOutlines = new EnumMap<Piece.Color, Image>(Piece.Color.class);
            for (var side : Piece.Color.values()) {
                for (var type : Piece.Type.values()) {
                    var piece = new Piece(type, side);
                    String path = resourcePath(piece);
                    try (var stream = PieceSprites.class.getResourceAsStream(path)) {
                        var image = decode(path, stream);
                        sprites.put(piece, new Sprite(image, measure(image)));
                    } catch (IOException exception) {
                        throw new IllegalStateException("Cannot read piece sprite: " + path, exception);
                    }
                }
                rookOutlines.put(side, outline(sprites.get(new Piece(Piece.Type.ROOK, side)).image()));
            }
            return new SpriteSet(Map.copyOf(sprites), Map.copyOf(rookOutlines));
        }
    }

    private record SpriteSet(Map<Piece, Sprite> pieces, Map<Piece.Color, Image> rookOutlines) {
    }

    private record Sprite(Image image, Silhouette silhouette) {
    }

    record Silhouette(double top, double base, double baseCenter, double baseWidth) {
    }

    private static Silhouette measure(Image image) {
        var reader = image.getPixelReader();
        int top = SIZE;
        int bottom = -1;
        int left = SIZE;
        int right = -1;
        for (int y = SIZE - 1; y >= 0; y--) {
            for (int x = 0; x < SIZE; x++) {
                if ((reader.getArgb(x, y) >>> 24) < SILHOUETTE_ALPHA) continue;
                top = y;
                bottom = Math.max(bottom, y);
                if (bottom - y < BASE_ROWS) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                }
            }
        }
        return new Silhouette((double) top / SIZE, (bottom + 1.0) / SIZE,
                (left + right + 1.0) / (2 * SIZE), (right - left + 1.0) / SIZE);
    }

    static Image outline(Image source) {
        int[] pixels = new int[SIZE * SIZE];
        var format = PixelFormat.getIntArgbInstance();
        source.getPixelReader().getPixels(0, 0, SIZE, SIZE, format, pixels, 0, SIZE);
        int[] edges = new int[pixels.length];
        var result = new WritableImage(SIZE, SIZE);
        var tint = ElementalEffects.ETHER;
        int rgb = (int) Math.round(tint.getRed() * 255) << 16
                | (int) Math.round(tint.getGreen() * 255) << 8 | (int) Math.round(tint.getBlue() * 255);
        // Keep only the alpha added by dilation. The original rook is drawn separately.
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int alpha = pixels[y * SIZE + x] >>> 24;
                if (alpha == 255) continue;
                int expanded = alpha;
                for (int dy = -OUTLINE_RADIUS; dy <= OUTLINE_RADIUS && expanded < 255; dy++) {
                    for (int dx = -OUTLINE_RADIUS; dx <= OUTLINE_RADIUS; dx++) {
                        int sx = x + dx;
                        int sy = y + dy;
                        if (dx * dx + dy * dy <= OUTLINE_RADIUS * OUTLINE_RADIUS
                                && sx >= 0 && sx < SIZE && sy >= 0 && sy < SIZE) {
                            expanded = Math.max(expanded, pixels[sy * SIZE + sx] >>> 24);
                        }
                    }
                }
                edges[y * SIZE + x] = (expanded - alpha) << 24 | rgb;
            }
        }
        result.getPixelWriter().setPixels(0, 0, SIZE, SIZE, format, edges, 0, SIZE);
        return result;
    }
}
