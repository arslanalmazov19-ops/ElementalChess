package com.elementalchess.app;

import com.elementalchess.app.view.VisualAssets;
import com.elementalchess.engine.model.GameMode;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;

import java.util.function.Consumer;

final class MainMenu {
    private final Button elemental;
    private final StackPane root;

    MainMenu(Language language, String username, Consumer<GameMode> play, Runnable archive, Runnable settings, Runnable logout) {
        var title = new Label("ElementalChess");
        title.getStyleClass().add("menu-title");
        title.setFont(VisualAssets.titleFont(52));
        var ornament = new ImageView(VisualAssets.image("menu/title-ornament.png"));
        ornament.setFitWidth(280);
        ornament.setPreserveRatio(true);

        elemental = button("playElemental", language.text("Стихийные шахматы", "Elemental Chess"),
                "primary-menu-action", () -> play.accept(GameMode.MAGIC));
        var classic = button("playClassic", language.text("Классические шахматы", "Classic Chess"),
                "primary-menu-action", () -> play.accept(GameMode.CLASSIC));
        var saved = button("gameArchive", language.text("Архив партий", "Game Archive"), "secondary-menu-action", archive);
        saved.setGraphic(Icon.ARCHIVE.draw());
        var preferences = button("settings", language.text("Настройки", "Settings"), "secondary-menu-action", settings);
        preferences.setGraphic(Icon.SETTINGS.draw());
        var secondary = new HBox(14, saved, preferences);
        secondary.setAlignment(Pos.CENTER);
        var exit = button("exit", language.text("Выход", "Exit"), "menu-exit", Platform::exit);

        var actions = new VBox(10, title, ornament, elemental, classic, secondary, exit);
        actions.setAlignment(Pos.CENTER);
        VBox.setMargin(ornament, new Insets(0, 0, 10, 0));
        VBox.setMargin(secondary, new Insets(8, 0, 0, 0));
        VBox.setMargin(exit, new Insets(8, 0, 0, 0));

        var account = new HBox(accountButton(language, username, logout));
        account.setAlignment(Pos.CENTER_RIGHT);
        account.setMaxHeight(Region.USE_PREF_SIZE);
        account.setPadding(new Insets(22, 24, 0, 24));
        StackPane.setAlignment(account, Pos.TOP_RIGHT);
        root = new StackPane(actions, account);
        root.setId("mainMenu");
    }

    Parent root() { return root; }

    void requestInitialFocus() { elemental.requestFocus(); }

    private static Button button(String id, String text, String style, Runnable action) {
        var button = new Button(text);
        button.setId(id);
        button.getStyleClass().addAll("arcane-button", style);
        button.setOnAction(event -> action.run());
        return button;
    }

    private static MenuButton accountButton(Language language, String username, Runnable logout) {
        var item = new MenuItem(language.text("Выйти из аккаунта", "Log out"));
        item.setId("logout");
        item.setOnAction(event -> logout.run());
        var account = new MenuButton(username, Icon.ACCOUNT.draw(), item);
        account.setId("accountMenu");
        account.getStyleClass().add("account-menu");
        account.setAccessibleText(language.text("Аккаунт ", "Account ") + username);
        account.setTooltip(new Tooltip(username));
        account.setTextOverrun(OverrunStyle.ELLIPSIS);
        account.setMaxWidth(248);
        return account;
    }

    private enum Icon {
        ARCHIVE, SETTINGS, ACCOUNT;

        Canvas draw() {
            var canvas = new Canvas(20, 20);
            var pen = canvas.getGraphicsContext2D();
            pen.setStroke(Color.web("#e3d7f3"));
            pen.setLineWidth(1.55);
            switch (this) {
                case ARCHIVE -> {
                    pen.strokeRoundRect(2, 3, 16, 4, 2, 2);
                    pen.strokeRoundRect(3.5, 7, 13, 10, 3, 3);
                    pen.strokeLine(8, 10.5, 12, 10.5);
                }
                case SETTINGS -> {
                    pen.strokeOval(4.5, 4.5, 11, 11);
                    pen.strokeOval(8, 8, 4, 4);
                    pen.setLineWidth(2.1);
                    for (int spoke = 0; spoke < 8; spoke++) {
                        double angle = spoke * Math.PI / 4;
                        double x = Math.cos(angle), y = Math.sin(angle);
                        pen.strokeLine(10 + 5.5 * x, 10 + 5.5 * y, 10 + 8 * x, 10 + 8 * y);
                    }
                }
                case ACCOUNT -> {
                    pen.strokeOval(6.8, 2.2, 6.4, 6.4);
                    pen.strokeArc(3.1, 10.7, 13.8, 12, 0, 180, ArcType.OPEN);
                }
            }
            return canvas;
        }
    }
}
