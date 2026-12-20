package com.elementalchess.app.view;

import com.elementalchess.engine.model.Piece;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Uses the complete sprite canvas so distinct piece heights share one baseline. */
public final class PieceSprites {
    private static final String ROOT = "/com/elementalchess/app/assets/pieces/";
    private static final int SIZE = 96;
    private static final int OUTLINE_RADIUS = 3;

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

    static void draw(GraphicsContext graphics, Piece piece, double x, double y, double size) {
        graphics.drawImage(image(piece), x, y, size, size);
    }

    static void drawRookOutline(GraphicsContext graphics, Piece.Color side, double x, double y, double size) {
        graphics.drawImage(Sprites.CACHE.rookOutlines().get(side), x, y, size, size);
    }

    static Image image(Piece piece) {
        return Sprites.CACHE.images().get(piece);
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
            throw new IllegalStateException("Invalid 96×96 piece sprite: " + path, image.getException());
        }
        var reader = image.getPixelReader();
        boolean hasTransparentPixel = false;
        boolean hasVisiblePixel = false;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int alpha = reader.getArgb(x, y) >>> 24;
                hasTransparentPixel |= alpha == 0;
                hasVisiblePixel |= alpha > 0;
            }
        }
        if (!hasTransparentPixel || !hasVisiblePixel) {
            throw new IllegalStateException("Piece sprite needs visible artwork and transparency: " + path);
        }
        return image;
    }

    private static final class Sprites {
        private static final SpriteSet CACHE = loadAll();

        private static SpriteSet loadAll() {
            var images = new HashMap<Piece, Image>();
            var rookOutlines = new EnumMap<Piece.Color, Image>(Piece.Color.class);
            for (var side : Piece.Color.values()) {
                for (var type : Piece.Type.values()) {
                    var piece = new Piece(type, side);
                    String path = resourcePath(piece);
                    try (var stream = PieceSprites.class.getResourceAsStream(path)) {
                        images.put(piece, decode(path, stream));
                    } catch (IOException exception) {
                        throw new IllegalStateException("Cannot read piece sprite: " + path, exception);
                    }
                }
                rookOutlines.put(side, outline(images.get(new Piece(Piece.Type.ROOK, side))));
            }
            return new SpriteSet(Map.copyOf(images), Map.copyOf(rookOutlines));
        }
    }

    private record SpriteSet(Map<Piece, Image> images, Map<Piece.Color, Image> rookOutlines) {
    }

    static Image outline(Image source) {
        var reader = source.getPixelReader();
        var result = new WritableImage(SIZE, SIZE);
        var writer = result.getPixelWriter();
        // Keep only the alpha added by dilation. The original rook is drawn separately.
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int alpha = reader.getArgb(x, y) >>> 24;
                int expanded = alpha;
                for (int dy = -OUTLINE_RADIUS; dy <= OUTLINE_RADIUS; dy++) {
                    for (int dx = -OUTLINE_RADIUS; dx <= OUTLINE_RADIUS; dx++) {
                        int sx = x + dx;
                        int sy = y + dy;
                        if (dx * dx + dy * dy <= OUTLINE_RADIUS * OUTLINE_RADIUS
                                && sx >= 0 && sx < SIZE && sy >= 0 && sy < SIZE) {
                            expanded = Math.max(expanded, reader.getArgb(sx, sy) >>> 24);
                        }
                    }
                }
                writer.setColor(x, y, ElementalEffects.ETHER.deriveColor(0, 1, 1, (expanded - alpha) / 255.0));
            }
        }
        return result;
    }
}
