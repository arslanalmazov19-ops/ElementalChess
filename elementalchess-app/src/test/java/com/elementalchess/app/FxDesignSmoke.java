package com.elementalchess.app;

import com.elementalchess.app.view.VisualAssets.Theme;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

/** Desktop smoke with a disposable preferences node and real navigation, themes, and settings. */
public final class FxDesignSmoke {
    public static void main(String[] arguments) throws Exception {
        Path output = Path.of(arguments[0]);
        Files.createDirectories(output);
        var store = Preferences.userNodeForPackage(FxDesignSmoke.class).node("smoke-" + UUID.randomUUID());
        Platform.startup(() -> { });
        var process = new FutureTask<Void>(() -> {
            run(output, store);
            return null;
        });
        Platform.runLater(process);
        try {
            process.get(60, TimeUnit.SECONDS);
        } finally {
            Platform.exit();
            store.removeNode();
        }
    }

    private static void run(Path output, Preferences store) throws Exception {
        var stage = new Stage();
        var navigation = new Navigation(stage, store);
        stage.show();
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
        new Navigation(stage, store);
        scene = stage.getScene();
        require(((ButtonBase) scene.lookup("#settings")).getText().equals("Settings"), "Preferences survive recreation");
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
            fire(scene, "resignGame");
            require(scene.lookup("#confirmationCard").isVisible(), "Resignation card");
            fire(scene, "confirmAction");
            require(scene.lookup("#resultOverlay").isVisible(), "Result overlay");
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
        System.out.println("Menu, two locales, settings draft/apply/reset, persistence, six themes and result navigation passed.");
    }

    @SuppressWarnings("unchecked")
    private static ChoiceBox<Language> language(Scene scene) {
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
