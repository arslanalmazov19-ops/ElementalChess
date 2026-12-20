package com.elementalchess.app.view;

import com.elementalchess.engine.model.Piece;
import javafx.scene.image.Image;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static com.elementalchess.engine.model.Piece.Type.ROOK;
import static org.junit.jupiter.api.Assertions.*;

class PieceSpritesTest {
    @ParameterizedTest
    @CsvSource({
            "WHITE,KING,white/king.png", "WHITE,QUEEN,white/queen.png",
            "WHITE,ROOK,white/rook.png", "WHITE,BISHOP,white/bishop.png",
            "WHITE,KNIGHT,white/knight.png", "WHITE,PAWN,white/pawn.png",
            "BLACK,KING,black/king.png", "BLACK,QUEEN,black/queen.png",
            "BLACK,ROOK,black/rook.png", "BLACK,BISHOP,black/bishop.png",
            "BLACK,KNIGHT,black/knight.png", "BLACK,PAWN,black/pawn.png"
    })
    void loadsMappedRgbaSpriteAndReusesItForIcons(Piece.Color side, Piece.Type type, String file) throws IOException {
        var piece = new Piece(type, side);
        String path = "/com/elementalchess/app/assets/pieces/" + file;
        assertEquals(path, PieceSprites.resourcePath(piece));
        var sprite = PieceSprites.image(piece);
        assertSame(sprite, PieceSprites.image(new Piece(type, side)));
        var icon = PieceSprites.icon(piece, 30);
        assertSame(sprite, icon.getImage());
        assertTrue(icon.isPreserveRatio());
        assertEquals(30, icon.getFitWidth());
        assertEquals(30, icon.getFitHeight());

        assertEquals(96, sprite.getWidth());
        assertEquals(96, sprite.getHeight());
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            byte[] png = stream.readAllBytes();
            var original = ImageIO.read(new ByteArrayInputStream(png));
            assertTrue(original.getColorModel().hasAlpha(), path);
            var reference = new Image(new ByteArrayInputStream(png));
            var actualPixels = sprite.getPixelReader();
            var referencePixels = reference.getPixelReader();
            int transparent = 0;
            int opaque = 0;
            for (int y = 0; y < 96; y++) {
                for (int x = 0; x < 96; x++) {
                    int pixel = actualPixels.getArgb(x, y);
                    assertEquals(referencePixels.getArgb(x, y), pixel);
                    if ((pixel >>> 24) == 0) transparent++;
                    if ((pixel >>> 24) == 255) opaque++;
                }
            }
            assertTrue(transparent > 0 && opaque > 0, path);
        }
    }

    @Test
    void rejectsMissingResourceWithItsPath() {
        assertInvalid("missing.png", null);
    }

    @Test
    void rejectsUndecodableResource() {
        assertInvalid("broken.png", new ByteArrayInputStream(new byte[]{1, 2, 3}));
    }

    @Test
    void rejectsWrongDimensions() throws IOException {
        assertInvalid("wrong-size.png", png(48, BufferedImage.TYPE_INT_ARGB));
    }

    @Test
    void rejectsOpaqueOrEmptyImages() throws IOException {
        assertInvalid("opaque.png", png(96, BufferedImage.TYPE_INT_RGB));
        assertInvalid("transparent.png", png(96, BufferedImage.TYPE_INT_ARGB));
    }

    @Test
    void spectralOutlineFollowsTheRookAlphaWithoutCoveringItsOpaqueInterior() {
        var source = PieceSprites.image(new Piece(ROOK, WHITE));
        var original = source.getPixelReader();
        var outline = PieceSprites.outline(source).getPixelReader();
        int visibleEdges = 0;
        for (int y = 0; y < 96; y++) {
            for (int x = 0; x < 96; x++) {
                int alpha = original.getArgb(x, y) >>> 24;
                int edge = outline.getArgb(x, y) >>> 24;
                if (alpha == 255) assertEquals(0, edge);
                if (alpha == 0 && edge > 0) visibleEdges++;
            }
        }
        assertTrue(visibleEdges > 0);
        assertEquals(0, outline.getArgb(0, 0));
    }

    private static ByteArrayInputStream png(int size, int type) throws IOException {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(size, size, type), "png", output);
        return new ByteArrayInputStream(output.toByteArray());
    }

    private static void assertInvalid(String path, ByteArrayInputStream stream) {
        var error = assertThrows(IllegalStateException.class, () -> PieceSprites.decode(path, stream));
        assertTrue(error.getMessage().contains(path));
    }
}
