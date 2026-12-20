package com.elementalchess.app;

import com.elementalchess.app.controller.GameController;
import com.elementalchess.app.view.VisualAssets;
import com.elementalchess.engine.model.GameMode;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

final class Navigation {
    private final Scene scene;
    private Preferences store;
    private UiPreferences settings = UiPreferences.DEFAULT;
    private GameController game;

    Navigation(Stage stage) {
        try {
            store = Preferences.userNodeForPackage(Navigation.class).node("interface-v4");
            settings = UiPreferences.load(store);
        } catch (SecurityException exception) {
            store = null;
        }
        VisualAssets.loadFonts();
        scene = new Scene(new StackPane(), 1100, 760);
        scene.getStylesheets().add(Navigation.class.getResource("v4.css").toExternalForm());
        stage.setTitle("ElementalChess");
        stage.setMinWidth(600);
        stage.setMinHeight(490);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            if (game != null && !game.confirmDiscard(language().text("Закрыть игру?", "Exit the game?"))) event.consume();
            else if (game != null) game.dispose();
        });
        showMenu();
    }

    void showMenu() {
        if (game != null) game.dispose();
        game = null;
        var title = new Label("ElementalChess");
        title.getStyleClass().add("menu-title");
        title.setFont(VisualAssets.titleFont(48));
        var ornament = new ImageView(VisualAssets.image("menu/title-ornament.png"));
        ornament.setFitWidth(280);
        ornament.setPreserveRatio(true);
        var magic = menuButton("playElemental", language().text("Стихийные шахматы", "Elemental Chess"), () -> showGame(GameMode.MAGIC));
        var classic = menuButton("playClassic", language().text("Классические шахматы", "Classic Chess"), () -> showGame(GameMode.CLASSIC));
        var multiplayer = menuButton("multiplayer", language().text("Сетевая игра · скоро", "Multiplayer · Soon"), () -> { });
        multiplayer.setDisable(true);
        var prefs = menuButton("settings", language().text("Настройки", "Settings"), this::showSettings);
        var exit = menuButton("exit", language().text("Выход", "Exit"), Platform::exit);
        var group = new VBox(8, title, ornament, magic, classic, multiplayer, prefs, exit);
        group.setAlignment(Pos.CENTER);
        VBox.setMargin(ornament, new Insets(0, 0, 12, 0));
        VBox.setMargin(multiplayer, new Insets(10, 0, 0, 0));
        scene.setRoot(backdrop("menu/background.jpg", group, 0.36));
        magic.requestFocus();
    }

    private Language language() {
        return settings.language();
    }

    void showSettings() {
        var retained = game;
        var match = retained == null ? null : (StackPane) scene.getRoot();
        Runnable back = () -> {
            if (retained == null) showMenu();
            else {
                retained.setPreferences(language(), settings.dots());
                retained.setTheme(settings.theme());
                match.setBackground(VisualAssets.cover(settings.theme().background()));
                scene.setRoot(match);
            }
        };
        var view = new SettingsView(settings, draft -> {
            settings = draft;
            try {
                if (store != null) draft.save(store);
            } catch (BackingStoreException | SecurityException exception) {
                var notice = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING,
                        language().text("Настройки применены на время этого запуска.", "Settings apply for this session."));
                notice.initOwner(scene.getWindow());
                notice.show();
            }
            back.run();
        }, back);
        scene.setRoot(backdrop("menu/background.jpg", view.root(), 0.48));
    }

    private void showGame(GameMode mode) {
        try {
            var loader = new FXMLLoader(Navigation.class.getResource("game.fxml"));
            Parent view = loader.load();
            game = loader.getController();
            game.setTheme(settings.theme());
            game.setPreferences(language(), settings.dots());
            game.startGame(mode);
            scene.setRoot(backdrop(settings.theme().background(), view, 0.48));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not load the game view", exception);
        }
    }

    static StackPane backdrop(String image, Parent content, double opacity) {
        return backdrop(VisualAssets.image(image), content, opacity);
    }

    static StackPane backdrop(javafx.scene.image.Image image, Parent content, double opacity) {
        var shade = new Pane();
        shade.setStyle("-fx-background-color: rgba(10, 8, 17, " + opacity + ");");
        shade.setMouseTransparent(true);
        var root = new StackPane(shade, content);
        root.setBackground(VisualAssets.cover(image));
        return root;
    }

    static Button menuButton(String id, String name, Runnable action) {
        var button = new Button(name);
        button.setId(id);
        button.getStyleClass().add("arcane-button");
        button.setOnAction(event -> action.run());
        return button;
    }
}
