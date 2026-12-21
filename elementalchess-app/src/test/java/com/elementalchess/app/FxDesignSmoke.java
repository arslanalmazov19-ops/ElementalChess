package com.elementalchess.app;

import com.elementalchess.app.view.VisualAssets.Theme;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.prefs.Preferences;

/** Desktop smoke with a disposable preferences node and real navigation, themes, and settings. */
public final class FxDesignSmoke {
    public static void main(String[] arguments) throws Exception {
        Path output = Path.of(arguments[0]);
        Files.createDirectories(output);
        var store = Preferences.userNodeForPackage(FxDesignSmoke.class).node("smoke-" + UUID.randomUUID());
        Platform.startup(() -> Platform.setImplicitExit(false));
        Path profiles = Files.createTempDirectory("elementalchess-design-");
        try {
            var standard = open(store, profiles.resolve("standard.db"), 1280, 720);
            FxScenario.fx(() -> { run(output, store, standard); return null; });
            var wide = open(store, profiles.resolve("wide.db"), 1600, 900);
            var small = open(store, profiles.resolve("small.db"), 826, 630);
            FxScenario.fx(() -> { runResponsive(output, wide, small); return null; });
        } finally {
            Platform.exit();
            store.removeNode();
        }
    }

    private static Stage open(Preferences store, Path database, double width, double height) throws Exception {
        var stage = FxScenario.fx(() -> {
            var window = new Stage();
            var navigation = new Navigation(window, store, width, height, database);
            window.setOnHidden(event -> navigation.close());
            window.show();
            return window;
        });
        FxScenario.createAndLogin(FxScenario.fx(stage::getScene));
        return stage;
    }

    private static void run(Path output, Preferences store, Stage stage) throws Exception {
        var scene = stage.getScene();
        shot(scene, output, "menu-ru");
        require(scene.lookup("#multiplayer").isDisabled(), "Multiplayer is disabled");
        fire(scene, "settings");
        shot(scene, output, "settings-general-ru");
        language(scene).setValue(Language.EN);
        fire(scene, "backSettings");
        require(UiPreferences.load(store).language() == Language.RU, "Back discards draft language");
        require(((ButtonBase) scene.lookup("#settings")).getText().equals("Настройки"), "Russian menu");

        fire(scene, "settings");
        language(scene).setValue(Language.EN);
        ((CheckBox) scene.lookup("#settingDots")).setSelected(false);
        fire(scene, "applySettings");
        require(((ButtonBase) scene.lookup("#backSettings")).getText().equals("Back"), "Apply updates the visible locale");
        fire(scene, "backSettings");
        require(UiPreferences.load(store).language() == Language.EN && !UiPreferences.load(store).dots(),
                "Apply persists English and hidden dots");
        require(((ButtonBase) scene.lookup("#settings")).getText().equals("Settings"), "Menu uses the saved preferences");
        shot(scene, output, "menu-en");

        for (Theme theme : Theme.values()) {
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            fire(scene, "settings");
            ((TabPane) scene.lookup("#settingsTabs")).getSelectionModel().select(1);
            shot(scene, output, "settings-themes-en");
            fire(scene, "theme-" + theme.id());
            fire(scene, "applySettings");
            require(((TabPane) scene.lookup("#settingsTabs")).getSelectionModel().getSelectedIndex() == 1,
                    "Applying a theme keeps the selected tab");
            fire(scene, "backSettings");
            require(UiPreferences.load(store).theme() == theme, "Applied theme " + theme.id());
            fire(scene, "playClassic");
            require(!scene.lookup("#manaPanel").isVisible() && !scene.lookup("#abilityColumn").isVisible(), "Classic hides magic");
            shot(scene, output, "theme-" + theme.id());
            var bounds = boardBounds(scene);
            fire(scene, "resignGame");
            require(scene.lookup("#confirmationCard").isVisible(), "Resignation card");
            require(boardBounds(scene).equals(bounds), "Confirmation keeps board bounds for " + theme.id());
            fire(scene, "confirmAction");
            require(scene.lookup("#resultOverlay").isVisible(), "Result overlay");
            require(boardBounds(scene).equals(bounds), "Result keeps board bounds for " + theme.id());
            fire(scene, "resultMenu");
        }

        fire(scene, "settings");
        fire(scene, "resetSettings");
        require(UiPreferences.load(store).language() == Language.EN, "Reset remains a draft");
        fire(scene, "applySettings");
        fire(scene, "backSettings");
        require(UiPreferences.load(store).equals(UiPreferences.DEFAULT), "Reset applies defaults");
        fire(scene, "playElemental");
        require(scene.lookup("#manaPanel").isVisible() && scene.lookup("#abilityColumn").isVisible(), "Elemental shows magic");
        require(scene.lookup("#whiteMana").getAccessibleText().contains("2 / 6"), "White starts with 2 MP");
        require(scene.lookup("#blackMana").getAccessibleText().contains("2 / 6"), "Black starts with 2 MP");
        shot(scene, output, "elemental-ru");
        clickSquare(scene, 4, 1);
        shot(scene, output, "elemental-selected-ru");
        fire(scene, "resignGame");
        shot(scene, output, "confirm-resignation-ru");
        fire(scene, "confirmAction");
        shot(scene, output, "result-ru");
        String score = ((Label) scene.lookup("#score")).getText();
        fire(scene, "resultSettings");
        language(scene).setValue(Language.EN);
        fire(scene, "applySettings");
        fire(scene, "backSettings");
        require(((Label) scene.lookup("#score")).getText().equals(score), "Settings retain the completed match");
        require(((ButtonBase) scene.lookup("#resultMenu")).getText().equals("Main Menu"), "Finished match is relocalized");
        shot(scene, output, "result-en");
        fire(scene, "newGame");
        require(!scene.lookup("#resultOverlay").isVisible() && scene.lookup("#manaPanel").isVisible(),
                "Play again stays in Elemental mode");
        stage.close();
    }

    private static void runResponsive(Path output, Stage wide, Stage small) throws Exception {
        require(((ButtonBase) wide.getScene().lookup("#settings")).getText().equals("Settings"), "Preferences survive recreation");
        fire(wide.getScene(), "playClassic");
        shot(wide.getScene(), output, "classic-1600x900");
        verifyCardGeometry(wide.getScene());
        wide.close();
        fire(small.getScene(), "settings");
        shot(small.getScene(), output, "settings-general-minimum");
        ((TabPane) small.getScene().lookup("#settingsTabs")).getSelectionModel().select(1);
        shot(small.getScene(), output, "settings-themes-minimum");
        fire(small.getScene(), "backSettings");
        fire(small.getScene(), "playElemental");
        shot(small.getScene(), output, "elemental-minimum");
        var minimumBounds = boardBounds(small.getScene());
        clickSquare(small.getScene(), 4, 1);
        shot(small.getScene(), output, "elemental-selected-minimum");
        require(boardBounds(small.getScene()).equals(minimumBounds), "Ability selection keeps minimum window bounds");
        verifyCardGeometry(small.getScene());
        small.close();
        System.out.println("Menu, two locales, settings draft/apply/reset, persistence, six themes and result navigation passed.");
    }

    private static void verifyCardGeometry(Scene scene) {
        var before = boardBounds(scene);
        fire(scene, "offerDraw");
        require(scene.lookup("#confirmationCard").isVisible() && boardBounds(scene).equals(before), "Offer location");
        fire(scene, "cancelAction");
        require(!scene.lookup("#confirmationCard").isVisible() && boardBounds(scene).equals(before), "Cancelled offer location");
    }

    private static Canvas boardCanvas(Scene scene) {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        var board = (com.elementalchess.app.view.BoardView) scene.lookup("#board");
        return (Canvas) board.getChildrenUnmodifiable().getFirst();
    }

    private static Bounds boardBounds(Scene scene) {
        var canvas = boardCanvas(scene);
        return canvas.localToScene(canvas.getLayoutBounds());
    }

    private static void clickSquare(Scene scene, int file, int rank) {
        var canvas = boardCanvas(scene);
        double square = (canvas.getWidth() - 56) / 8;
        var point = canvas.localToScene(28 + (file + 0.5) * square, 28 + (7.5 - rank) * square);
        for (var type : java.util.List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED)) {
            Event.fireEvent(canvas, new MouseEvent(type, point.getX(), point.getY(), 0, 0, MouseButton.PRIMARY, 1,
                    false, false, false, false, type == MouseEvent.MOUSE_PRESSED, false, false,
                    false, false, true, new PickResult(canvas, point.getX(), point.getY())));
        }
    }

    @SuppressWarnings("unchecked")
    private static ChoiceBox<Language> language(Scene scene) {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        return (ChoiceBox<Language>) scene.lookup("#settingLanguage");
    }

    private static void fire(Scene scene, String id) {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        var button = (ButtonBase) scene.lookup("#" + id);
        require(button != null && !button.isDisabled(), "Enabled button " + id);
        button.fire();
    }

    private static void shot(Scene scene, Path folder, String name) throws Exception {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        WritableImage snapshot = scene.snapshot(null);
        int w = (int) snapshot.getWidth(), h = (int) snapshot.getHeight();
        int[] pixels = new int[w * h];
        snapshot.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        var image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, w, h, pixels, 0, w);
        ImageIO.write(image, "png", folder.resolve(name + ".png").toFile());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
