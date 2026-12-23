package com.elementalchess.app;

import com.elementalchess.app.view.PieceSprites;
import com.elementalchess.app.view.VisualAssets;
import com.elementalchess.app.view.VisualAssets.Theme;
import com.elementalchess.engine.api.GameEngine;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.EnumMap;
import java.util.function.Consumer;

final class SettingsView {
    private final ChoiceBox<Language> language = new ChoiceBox<>();
    private final CheckBox dots;
    private final EnumMap<Theme, ToggleButton> cards = new EnumMap<>(Theme.class);
    private final ToggleGroup selection = new ToggleGroup();
    private final VBox panel;
    private final TabPane tabs;
    private final Canvas sample = new Canvas(340, 254);

    SettingsView(UiPreferences initial, BackupView data, Consumer<UiPreferences> apply, Runnable back) {
        var locale = initial.language();
        var heading = new Label(locale.text("Настройки", "Settings"));
        heading.setFont(VisualAssets.titleFont(39));
        language.setId("settingLanguage");
        language.setPrefWidth(230);
        language.getItems().addAll(Language.RU, Language.EN);
        language.setConverter(new StringConverter<>() {
            @Override public String toString(Language item) {
                return item == null ? "" : item.text("Русский", "English");
            }
            @Override public Language fromString(String text) {
                return "English".equals(text) ? Language.EN : Language.RU;
            }
        });
        dots = new CheckBox(locale.text("Показывать доступные ходы", "Show legal move dots"));
        dots.setId("settingDots");
        var caption = new Label(locale.text("Язык интерфейса", "Interface language"));
        caption.setLabelFor(language);
        var controls = new VBox(16, caption, language, dots);
        controls.getStyleClass().add("settings-controls");
        controls.setAlignment(Pos.CENTER_LEFT);
        var example = new VBox(10, new Label(locale.text("Предпросмотр ходов", "Move preview")), sample);
        example.setAlignment(Pos.CENTER);
        var general = new HBox(32, controls, example);
        general.setAlignment(Pos.CENTER);
        var tiles = new TilePane(14, 14);
        tiles.setPrefColumns(3);
        tiles.setAlignment(Pos.TOP_CENTER);
        for (Theme theme : Theme.values()) {
            var image = new Canvas(222, 139);
            paintPreview(image, theme, false);
            var card = new ToggleButton(theme.label(locale == Language.EN), image);
            card.setId("theme-" + theme.id());
            card.setContentDisplay(javafx.scene.control.ContentDisplay.TOP);
            card.setToggleGroup(selection);
            card.setUserData(theme);
            card.getStyleClass().add("theme-card");
            cards.put(theme, card);
            tiles.getChildren().add(card);
        }
        var scroll = new ScrollPane(tiles);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        var generalScroll = new ScrollPane(general);
        generalScroll.setFitToWidth(true);
        generalScroll.setFitToHeight(true);
        var generalTab = new Tab(locale.text("Общие", "General"), generalScroll);
        var themesTab = new Tab(locale.text("Темы", "Themes"), scroll);
        var dataTab = new Tab(locale.text("Данные", "Data"), new javafx.scene.layout.StackPane(data));
        dataTab.setId("settingsData");
        generalTab.disableProperty().bind(data.workingProperty());
        themesTab.disableProperty().bind(data.workingProperty());
        tabs = new TabPane(generalTab, themesTab, dataTab);
        tabs.setId("settingsTabs");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        var reset = new Button(locale.text("По умолчанию", "Reset to Default"));
        reset.setId("resetSettings");
        reset.setOnAction(event -> fill(UiPreferences.DEFAULT));
        var backButton = new Button(locale.text("Назад", "Back"));
        backButton.setId("backSettings");
        backButton.setOnAction(event -> back.run());
        var applyButton = new Button(locale.text("Применить", "Apply"));
        applyButton.setId("applySettings");
        applyButton.setOnAction(event -> apply.accept(new UiPreferences(language.getValue(), dots.isSelected(), theme())));
        var showPreferences = tabs.getSelectionModel().selectedItemProperty().isNotEqualTo(dataTab);
        reset.visibleProperty().bind(showPreferences);
        reset.managedProperty().bind(showPreferences);
        applyButton.visibleProperty().bind(showPreferences);
        applyButton.managedProperty().bind(showPreferences);
        backButton.disableProperty().bind(data.workingProperty());
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var footer = new HBox(12, reset, spacer, backButton, applyButton);
        footer.setAlignment(Pos.CENTER);
        footer.getStyleClass().add("settings-footer");
        panel = new VBox(14, heading, tabs, footer);
        panel.setId("settingsView");
        panel.getStyleClass().add("settings-panel");
        panel.setAlignment(Pos.TOP_CENTER);
        panel.setMaxSize(910, 630);
        panel.widthProperty().addListener((property, previous, next) -> {
            double width = next.doubleValue();
            resizePreview(sample, Math.clamp(width * 0.43, 254, 380),
                    Math.clamp(width * 0.31, 200, 282), theme(), dots.isSelected());
            cards.forEach((theme, card) -> {
                double cardWidth = Math.clamp(Math.floor((width - 136) / 3), 154, 248);
                resizePreview((Canvas) card.getGraphic(), cardWidth, Math.floor(cardWidth * 0.64), theme, false);
            });
        });
        panel.setMaxSize(860, 590);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        fill(initial);
        dots.selectedProperty().addListener((property, previous, next) -> paintPreview(sample, theme(), next));
        selection.selectedToggleProperty().addListener((property, previous, next) -> {
            if (next == null) selection.selectToggle(previous);
            paintPreview(sample, theme(), dots.isSelected());
        });
    }

    Parent root() { return panel; }

    void selectTab(int index) {
        tabs.getSelectionModel().select(index);
    }

    private Theme theme() {
        return (Theme) selection.getSelectedToggle().getUserData();
    }

    private void fill(UiPreferences values) {
        language.setValue(values.language());
        cards.get(values.theme()).setSelected(true);
        dots.setSelected(values.dots());
        paintPreview(sample, values.theme(), values.dots());
    }

    private static void resizePreview(Canvas canvas, double width, double height, Theme theme, boolean dots) {
        canvas.setWidth(width);
        canvas.setHeight(height);
        paintPreview(canvas, theme, dots);
    }

    private static void paintPreview(Canvas canvas, Theme theme, boolean dots) {
        var g = canvas.getGraphicsContext2D();
        double width = canvas.getWidth(), height = canvas.getHeight();
        var background = theme.background();
        double scale = Math.max(width / background.getWidth(), height / background.getHeight());
        g.clearRect(0, 0, width, height);
        g.drawImage(background, (width - background.getWidth() * scale) / 2,
                (height - background.getHeight() * scale) / 2, background.getWidth() * scale,
                background.getHeight() * scale);
        g.setFill(Color.rgb(16, 12, 24, 0.35));
        g.fillRect(0, 0, width, height);
        double square = Math.floor((height - 12) / 8);
        double size = 8 * square, x = (width - size) / 2, y = (height - size) / 2;
        VisualAssets.drawFrame(g, theme.frame(), x, y, size, 4);
        g.drawImage(theme.board(), x, y, size, size);
        InitialBoard.PIECES.forEach((cell, piece) -> g.drawImage(PieceSprites.imageFor(piece),
                x + cell.file() * square, y + (7 - cell.rank()) * square, square, square));
        if (dots) {
            g.setFill(Color.web("#9d74d2", 0.85));
            for (int row : new int[]{4, 5}) {
                g.fillOval(x + 4.38 * square, y + (row + 0.38) * square, square * 0.24, square * 0.24);
            }
        }
    }

    private static final class InitialBoard {
        private static final java.util.Map<com.elementalchess.engine.model.Position.Square,
                com.elementalchess.engine.model.Piece> PIECES = new GameEngine().newGame().position().pieces();
    }
}
