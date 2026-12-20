package com.elementalchess.app.view;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.text.Font;

import java.util.HashMap;
import java.util.Map;
import java.io.IOException;

public final class VisualAssets {
    private static final String ROOT = "/com/elementalchess/app/assets/";
    private static final Map<String, Image> IMAGES = new HashMap<>();

    private VisualAssets() { }

    public static synchronized Image image(String name) {
        return IMAGES.computeIfAbsent(name, key -> {
            try (var stream = VisualAssets.class.getResourceAsStream(ROOT + key)) {
                if (stream == null) throw new IllegalStateException("Missing visual asset: " + key);
                var image = new Image(stream);
                if (image.isError()) throw new IllegalStateException("Unreadable visual asset: " + key, image.getException());
                return image;
            } catch (IOException exception) {
                throw new IllegalStateException("Could not read visual asset: " + key, exception);
            }
        });
    }

    public static void loadFonts() {
        Fonts.load();
    }

    public static Font titleFont(double size) {
        return Font.font(Fonts.FAMILY, javafx.scene.text.FontWeight.BOLD, size);
    }

    private static final class Fonts {
        private static final String FAMILY = loadFont("CormorantGaramond_400Regular.ttf");
        static {
            loadFont("CormorantGaramond_700Bold.ttf");
        }
        private static void load() { }
        private static String loadFont(String name) {
            var resource = VisualAssets.class.getResource(ROOT + "fonts/" + name);
            Font font = resource == null ? null : Font.loadFont(resource.toExternalForm(), 16);
            return font == null ? "Serif" : font.getFamily();
        }
    }

    public static Background cover(Image image) {
        return new Background(new BackgroundImage(image, BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT,
                        BackgroundPosition.CENTER, new BackgroundSize(0, 0, false, false, false, true)));
    }

    public enum Theme {
        ENCHANTED_MARBLE("enchanted-marble", "Enchanted Marble", "Зачарованный мрамор"),
        ANCIENT_ARCANE_STONE("ancient-arcane-stone", "Ancient Arcane Stone", "Древний магический камень"),
        ROYAL_ARCANE_BOARD("royal-arcane-board", "Royal Arcane Board", "Королевская магическая доска"),
        ENCHANTED_FOREST("enchanted-forest", "Enchanted Forest", "Зачарованный лес"),
        DARK_CASTLE("dark-castle", "Dark Castle", "Тёмный замок"),
        FROZEN_WASTELAND("frozen-wasteland", "Frozen Wasteland", "Ледяная пустошь");

        private final String id;
        private final String english;
        private final String russian;

        Theme(String id, String english, String russian) {
            this.id = id;
            this.english = english;
            this.russian = russian;
        }

        public String id() { return id; }
        public String label(boolean english) { return english ? this.english : russian; }
        public Image board() { return asset("board.png"); }
        public Image frame() { return asset("frame.png"); }
        public Image background() { return asset("background.jpg"); }

        private Image asset(String file) {
            return image("themes/" + id + "/" + file);
        }
    }

    public static void drawFrame(GraphicsContext graphics, Image frame, double x, double y, double size, double rail) {
        int[] source = {0, 48, 816, 864};
        double[] dx = {x - rail, x, x + size, x + size + rail};
        double[] dy = {y - rail, y, y + size, y + size + rail};
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                if (row == 1 && column == 1) continue;
                graphics.drawImage(frame, source[column], source[row], source[column + 1] - source[column],
                        source[row + 1] - source[row], dx[column], dy[row], dx[column + 1] - dx[column],
                        dy[row + 1] - dy[row]);
            }
        }
    }
}
