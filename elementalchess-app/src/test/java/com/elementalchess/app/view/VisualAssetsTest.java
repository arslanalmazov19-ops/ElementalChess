package com.elementalchess.app.view;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class VisualAssetsTest {
    @Test
    void matchesTheSixApprovedThemesAndBundlesLicensedFonts() {
        assertEquals(Set.of("enchanted-marble", "ancient-arcane-stone", "royal-arcane-board",
                        "enchanted-forest", "dark-castle", "frozen-wasteland"),
                Arrays.stream(VisualAssets.Theme.values()).map(VisualAssets.Theme::id).collect(Collectors.toSet()));
        assertNotNull(VisualAssets.class.getResource("/com/elementalchess/app/assets/fonts/OFL.txt"));
        assertThrows(IllegalStateException.class, () -> VisualAssets.image("nonexistent.png"));
        assertNotNull(VisualAssets.class.getResource("/com/elementalchess/app/assets/fonts/CormorantGaramond_400Regular.ttf"));
        assertNotNull(VisualAssets.class.getResource("/com/elementalchess/app/assets/fonts/CormorantGaramond_700Bold.ttf"));
    }

    @Test
    void suppliesSeparateTransparentStatusLayers() {
        for (String file : Set.of("shield-back", "shield-front", "ice-glow", "frost", "stun-glow", "stun-front")) {
            var image = VisualAssets.image("effects/" + file + ".png");
            assertEquals(256, image.getWidth(), file);
            assertEquals(256, image.getHeight(), file);
            assertEquals(0, image.getPixelReader().getArgb(0, 0) >>> 24, file);
        }
    }

    @ParameterizedTest
    @EnumSource(VisualAssets.Theme.class)
    void loadsTheCorrectGeometryAndReusesImages(VisualAssets.Theme theme) {
        var board = theme.board();
        var frame = theme.frame();
        var background = theme.background();
        assertSame(board, theme.board());
        assertSame(frame, theme.frame());
        assertSame(background, theme.background());
        assertEquals(768, board.getWidth());
        assertEquals(768, board.getHeight());
        assertEquals(864, frame.getWidth());
        assertEquals(864, frame.getHeight());
        assertEquals(1280, background.getWidth());
        assertEquals(720, background.getHeight());
        var pixels = frame.getPixelReader();
        for (int y = 48; y < 816; y++) {
            for (int x = 48; x < 816; x++) {
                assertEquals(0, pixels.getArgb(x, y) >>> 24);
            }
        }
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                assertEquals(255, board.getPixelReader().getArgb(column * 96 + 48, row * 96 + 48) >>> 24);
            }
        }
    }
}
