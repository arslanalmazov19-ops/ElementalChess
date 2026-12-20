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

final class Navigation {
    private final Scene scene;
    private GameController game;

    Navigation(Stage stage) {
        VisualAssets.loadFonts();
        scene = new Scene(new StackPane(), 1100, 760);
        scene.getStylesheets().add(Navigation.class.getResource("v4.css").toExternalForm());
        stage.setTitle("ElementalChess");
        stage.setMinWidth(600);
        stage.setMinHeight(490);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            if (game != null && !game.confirmDiscard("Закрыть игру?")) event.consume();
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
        var magic = menuButton("playElemental", "Elemental Chess", () -> showGame(GameMode.MAGIC));
        var classic = menuButton("playClassic", "Classic Chess", () -> showGame(GameMode.CLASSIC));
        var multiplayer = menuButton("multiplayer", "Multiplayer · скоро", () -> { });
        multiplayer.setDisable(true);
        var exit = menuButton("exit", "Выход", Platform::exit);
        var group = new VBox(8, title, ornament, magic, classic, multiplayer, exit);
        group.setAlignment(Pos.CENTER);
        VBox.setMargin(ornament, new Insets(0, 0, 12, 0));
        VBox.setMargin(multiplayer, new Insets(10, 0, 0, 0));
        scene.setRoot(backdrop("menu/background.jpg", group, 0.36));
        magic.requestFocus();
    }

    private void showGame(GameMode mode) {
        try {
            var loader = new FXMLLoader(Navigation.class.getResource("game.fxml"));
            Parent view = loader.load();
            game = loader.getController();
            game.setTheme(VisualAssets.Theme.ENCHANTED_MARBLE);
            game.startGame(mode);
            scene.setRoot(backdrop(VisualAssets.Theme.ENCHANTED_MARBLE.background(), view, 0.48));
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
