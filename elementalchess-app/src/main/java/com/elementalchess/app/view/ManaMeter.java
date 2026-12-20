package com.elementalchess.app.view;

import com.elementalchess.app.Language;
import com.elementalchess.engine.model.Mana;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.css.PseudoClass;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

public final class ManaMeter extends VBox {
    private static final PseudoClass ACTIVE = PseudoClass.getPseudoClass("active");
    private static final Color FILLED = Color.web("#64B5EF");
    private static final Color EMPTY = Color.web("#384656");
    private static final int STEP = 10;

    private final Label label = new Label();
    private final Canvas bar = new Canvas(Mana.MAXIMUM * STEP - 2, 9);
    private final SimpleDoubleProperty displayed = new SimpleDoubleProperty();
    private Timeline change;
    private Language language = Language.RU;
    private int value = -1;

    public ManaMeter() {
        getStyleClass().add("mana-meter");
        getChildren().addAll(label, bar);
        displayed.addListener((observable, old, next) -> paint());
        paint();
    }

    public void show(String player, int next, boolean active, boolean animate) {
        label.setText(player + "  " + next + " / " + Mana.MAXIMUM);
        setAccessibleText(language.text("Мана. ", "Mana. ") + label.getText()
                + (active ? language.text(". Текущий ход.", ". To move.") : ""));
        pseudoClassStateChanged(ACTIVE, active);
        if (animate && value == next) {
            return;
        }
        if (change != null) {
            change.stop();
        }
        if (animate && value >= 0) {
            change = new Timeline(new KeyFrame(Duration.millis(170), new KeyValue(displayed, next)));
            change.play();
        } else {
            displayed.set(next);
        }
        value = next;
    }

    public void setLanguage(Language language) {
        this.language = language;
    }

    private void paint() {
        var graphics = bar.getGraphicsContext2D();
        double fill = displayed.get();
        for (int segment = 0; segment < Mana.MAXIMUM; segment++) {
            graphics.setFill(EMPTY);
            graphics.fillRect(segment * STEP, 0, STEP - 2, 9);
            double fraction = Math.clamp(fill - segment, 0, 1);
            graphics.setFill(FILLED);
            graphics.fillRect(segment * STEP, 0, Math.round((STEP - 2) * fraction), 9);
        }
    }
}
