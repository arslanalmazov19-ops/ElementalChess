package com.elementalchess.app;

import com.elementalchess.app.controller.GameController;
import com.elementalchess.app.view.VisualAssets;
import com.elementalchess.engine.model.GameMode;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.Image;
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
        this(stage, systemStore());
    }

    private static Preferences systemStore() {
        try {
            return Preferences.userNodeForPackage(Navigation.class).node("interface-v4");
        } catch (SecurityException exception) {
            return null;
        }
    }

    Navigation(Stage stage, Preferences store) {
        this(stage, store, 1100, 760);
    }

    Navigation(Stage stage, Preferences store, double width, double height) {
        this.store = store;
        if (store != null) settings = UiPreferences.load(store);
        VisualAssets.loadFonts();
        scene = new Scene(new StackPane(), width, height);
        scene.getStylesheets().add(Navigation.class.getResource("v4.css").toExternalForm());
        stage.setTitle("ElementalChess");
        stage.setMinWidth(826);
        stage.setMinHeight(630);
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
        var group = new VBox(7, title, ornament, magic, classic, multiplayer, prefs, exit);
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
        var match = retained == null ? null : (Backdrop) scene.getRoot();
        Runnable back = () -> {
            if (retained == null) showMenu();
            else {
                retained.setPreferences(language(), settings.dots());
                retained.setTheme(settings.theme());
                match.setImage(settings.theme().background());
                scene.setRoot(match);
            }
        };
        showSettingsForm(back, 0);
    }

    private void showSettingsForm(Runnable back, int tab) {
        var view = new SettingsView(settings, draft -> {
            var tabs = (javafx.scene.control.TabPane) scene.lookup("#settingsTabs");
            int selectedTab = tabs.getSelectionModel().getSelectedIndex();
            settings = draft;
            try {
                if (store != null) draft.save(store);
            } catch (BackingStoreException | SecurityException exception) {
                var notice = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING,
                        language().text("Настройки применены на время этого запуска.", "Settings apply for this session."));
                notice.initOwner(scene.getWindow());
                notice.show();
            }
            showSettingsForm(back, selectedTab);
        }, back);
        var form = backdrop("menu/background.jpg", view.root(), 0.48);
        StackPane.setMargin(view.root(), new Insets(16));
        scene.setRoot(form);
        view.selectTab(tab);
    }

    private void showGame(GameMode mode) {
        try {
            var loader = new FXMLLoader(Navigation.class.getResource("game.fxml"));
            Parent view = loader.load();
            game = loader.getController();
            game.setNavigation(this::showMenu, this::showSettings);
            game.setTheme(settings.theme());
            game.setPreferences(language(), settings.dots());
            game.startGame(mode);
            scene.setRoot(backdrop(settings.theme().background(), view, 0.48));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not load the game view", exception);
        }
    }

    static Backdrop backdrop(String image, Parent content, double opacity) {
        return backdrop(VisualAssets.image(image), content, opacity);
    }

    static Backdrop backdrop(Image image, Parent content, double opacity) {
        return new Backdrop(image, content, opacity);
    }

    static final class Backdrop extends StackPane {
        private final ImageView scenery = new ImageView();

        Backdrop(Image image, Parent content, double opacity) {
            var shade = new Pane();
            shade.setStyle("-fx-background-color: rgba(10, 8, 17, " + opacity + ");");
            shade.setMouseTransparent(true);
            scenery.setMouseTransparent(true);
            scenery.setManaged(false);
            scenery.setSmooth(true);
            getChildren().addAll(scenery, shade, content);
            setImage(image);
        }

        void setImage(Image image) {
            scenery.setImage(image);
            requestLayout();
        }

        @Override protected void layoutChildren() {
            super.layoutChildren();
            double width = getWidth(), height = getHeight();
            if (width <= 0 || height <= 0) return;
            var image = scenery.getImage();
            double scale = Math.max(width / image.getWidth(), height / image.getHeight());
            double cropWidth = width / scale, cropHeight = height / scale;
            scenery.setViewport(new Rectangle2D((image.getWidth() - cropWidth) / 2,
                    (image.getHeight() - cropHeight) / 2, cropWidth, cropHeight));
            scenery.setFitWidth(width);
            scenery.setFitHeight(height);
        }
    }

    static Button menuButton(String id, String name, Runnable action) {
        var button = new Button(name);
        button.setId(id);
        button.getStyleClass().add("arcane-button");
        button.setOnAction(event -> action.run());
        return button;
    }
}
