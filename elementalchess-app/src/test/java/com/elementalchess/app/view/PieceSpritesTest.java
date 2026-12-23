package com.elementalchess.app.view;

import com.elementalchess.engine.model.Piece;
import javafx.scene.image.Image;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import static com.elementalchess.engine.model.Piece.Type.KING;
import static com.elementalchess.engine.model.Piece.Type.PAWN;
import static com.elementalchess.engine.model.Piece.Type.ROOK;
import static org.junit.jupiter.api.Assertions.*;

class PieceSpritesTest {
    private static final int SIZE = 256;

    @ParameterizedTest
    @CsvSource({
            "WHITE,KING,white/king.png,7fbe39297d669a224b3b65aace2f5e161309c29a978488606a481c81cad90434",
            "WHITE,QUEEN,white/queen.png,c0abb8c27391f0b04c23a9c077c45eaea0425ed5dca3530d9e1f1607243a2958",
            "WHITE,ROOK,white/rook.png,71bd0652ae0a32c427707d0baa64fb8af6f8a81816651ea7c07d5bd2a98fd88c",
            "WHITE,BISHOP,white/bishop.png,1a01924a310967a8c05d1aef9a150bdeb754752c99bf290ecb089032497ee0ae",
            "WHITE,KNIGHT,white/knight.png,247f929884433c885c3818a65e7a588b38d0208d8b8be9adee0f65fee4005b25",
            "WHITE,PAWN,white/pawn.png,53209b74668a077d5761952ebc503377b4585e841bc2aecae435c86542d335bb",
            "BLACK,KING,black/king.png,04aac35efeafcd89671ae20cb428fd6f02c5a15096d5c9d282975e4d1eccc093",
            "BLACK,QUEEN,black/queen.png,114ecf081cd249117926b3c4a240b43485e32859c53559ca43fc43999c6b953f",
            "BLACK,ROOK,black/rook.png,f4f016b15b78afd3155f720ef16984cc067ace113fe4de50ef8a96ff1192cb76",
            "BLACK,BISHOP,black/bishop.png,187fbc9711ad04a0b6845164eafe0d796f91757daf281a90b54470f571a4e46e",
            "BLACK,KNIGHT,black/knight.png,a2a9c23caa5869860680ce80adbf6e7a29ceb7d414f1bf6b37fd138bb8cfbb55",
            "BLACK,PAWN,black/pawn.png,0a4e5614cd9a6726e2984b4400fe4ae85725f47e7089367aa50be09ad006372c"
    })
    void loadsApprovedRgbaSpriteAndReusesItForIcons(Piece.Color side, Piece.Type type, String file, String checksum)
            throws IOException, NoSuchAlgorithmException {
        var piece = new Piece(type, side);
        String path = "/com/elementalchess/app/assets/pieces/" + file;
        assertEquals(path, PieceSprites.resourcePath(piece));
        var sprite = PieceSprites.image(piece);
        assertSame(sprite, PieceSprites.image(new Piece(type, side)));
        var icon = PieceSprites.icon(piece, 30);
        assertSame(sprite, icon.getImage());
        assertSame(sprite, PieceSprites.icon(piece, 48).getImage());
        assertTrue(icon.isPreserveRatio());
        assertEquals(30, icon.getFitWidth());
        assertEquals(30, icon.getFitHeight());

        assertEquals(SIZE, sprite.getWidth());
        assertEquals(SIZE, sprite.getHeight());
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            byte[] png = stream.readAllBytes();
            assertEquals(checksum, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(png)));
            var original = ImageIO.read(new ByteArrayInputStream(png));
            assertTrue(original.getColorModel().hasAlpha(), path);
            assertEquals(4, original.getColorModel().getNumComponents(), path);
            var reference = new Image(new ByteArrayInputStream(png));
            var actualPixels = sprite.getPixelReader();
            var referencePixels = reference.getPixelReader();
            int transparent = 0;
            int opaque = 0;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int pixel = actualPixels.getArgb(x, y);
                    assertEquals(referencePixels.getArgb(x, y), pixel);
                    if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                        assertEquals(0, pixel >>> 24, path);
                    }
                    if ((pixel >>> 24) == 0) transparent++;
                    if ((pixel >>> 24) == 255) opaque++;
                }
            }
            assertTrue(transparent > 0 && opaque > 0, path);
        }
        var silhouette = PieceSprites.silhouette(piece);
        assertEquals(0.93, silhouette.base(), 0.008, path);
        assertEquals(0.50, silhouette.baseCenter(), 0.03, path);
    }

    @Test
    void preservesTheHeightDifferenceBetweenKingsAndPawns() {
        for (var side : Piece.Color.values()) {
            var king = PieceSprites.silhouette(new Piece(KING, side));
            var pawn = PieceSprites.silhouette(new Piece(PAWN, side));
            assertEquals(0.89, king.base() - king.top(), 0.02);
            assertEquals(0.71, pawn.base() - pawn.top(), 0.02);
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
        assertInvalid("opaque.png", png(SIZE, BufferedImage.TYPE_INT_RGB));
        assertInvalid("transparent.png", png(SIZE, BufferedImage.TYPE_INT_ARGB));
    }

    @Test
    void rejectsAnImageWithVisiblePixelsOnTheOuterEdge() throws IOException {
        var image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(SIZE / 2, SIZE / 2, 0xffcc8844);
        image.setRGB(SIZE / 2, SIZE - 1, 0xffcc8844);
        assertInvalid("clipped.png", png(image));
    }

    @ParameterizedTest
    @EnumSource(Piece.Color.class)
    void spectralOutlineFollowsTheRookAlphaWithoutCoveringItsOpaqueInterior(Piece.Color side) {
        var source = PieceSprites.image(new Piece(ROOK, side));
        var original = source.getPixelReader();
        var outline = PieceSprites.outline(source).getPixelReader();
        int visibleEdges = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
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
        return png(new BufferedImage(size, size, type));
    }

    private static ByteArrayInputStream png(BufferedImage image) throws IOException {
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return new ByteArrayInputStream(output.toByteArray());
    }

    private static void assertInvalid(String path, ByteArrayInputStream stream) {
        var error = assertThrows(IllegalStateException.class, () -> PieceSprites.decode(path, stream));
        assertTrue(error.getMessage().contains(path));
    }
}
