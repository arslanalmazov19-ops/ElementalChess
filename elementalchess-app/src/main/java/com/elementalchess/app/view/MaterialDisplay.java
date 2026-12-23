package com.elementalchess.app.view;

import com.elementalchess.app.Language;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;

/** Two fixed-height rows near the side and resource indicators. */
public final class MaterialDisplay extends Canvas {
    private static final List<Type> ORDER = List.of(Type.QUEEN, Type.ROOK, Type.BISHOP, Type.KNIGHT, Type.PAWN);
    private static final Font LABEL = Font.font(10);
    private static final Font COUNT = Font.font("Monospaced", 9);
    private static final javafx.scene.paint.Color TEXT = javafx.scene.paint.Color.web("#CCD6E2");
    private static final javafx.scene.paint.Color ACCENT = javafx.scene.paint.Color.web("#9FD6B9");
    private MaterialSummary summary;
    private Language language = Language.RU;
    private Color player;

    public MaterialDisplay() {
        super(150, 36);
        setAccessibleRole(AccessibleRole.TEXT);
        widthProperty().addListener((observable, previous, current) -> paint());
    }

    public void show(GameState state) {
        var data = MaterialSummary.from(state);
        if (data.equals(summary)) return;
        summary = data;
        paint();
    }

    private void paint() {
        if (summary == null) return;
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        String white = drawRow(g, language.side(Color.WHITE), Color.BLACK, summary.white(),
                player == Color.BLACK ? -30 : 0);
        String black = drawRow(g, language.side(Color.BLACK), Color.WHITE, summary.black(),
                player == Color.BLACK ? 0 : player == Color.WHITE ? -30 : 18);
        setAccessibleText(language.text("Взятые фигуры. ", "Captured pieces. ") + white + ". " + black + ".");
    }

    public void setPlayer(Color color) {
        player = color;
        setWidth(110);
        setHeight(18);
        summary = null;
    }

    public void setLanguage(Language language) {
        this.language = language;
        summary = null;
    }

    private String drawRow(GraphicsContext g, String side, Color enemy, MaterialSummary.Side data, int y) {
        g.setTextAlign(TextAlignment.LEFT);
        g.setFont(LABEL);
        g.setFill(TEXT);
        if (player == null) g.fillText(side, 0, y + 12);
        int x = player == null ? 37 : 1;
        int icon = player == null ? 15 : (int) Math.clamp((getWidth() - 20) / 5 - 3, 8, 15);
        var descriptions = new ArrayList<String>();
        for (Type type : ORDER) {
            int count = data.captures().getOrDefault(type, 0);
            if (count == 0) continue;
            g.setFill(javafx.scene.paint.Color.web("#6E7C89"));
            int top = y + (18 - icon) / 2;
            g.fillRoundRect(x, top, icon, icon, 3, 3);
            PieceSprites.draw(g, new Piece(type, enemy), x, top, icon);
            if (count > 1) {
                g.setFont(COUNT);
                g.setFill(TEXT);
                g.fillText(Integer.toString(count), x + icon - 1, y + 15);
            }
            x += icon + (count > 1 ? 4 : 1);
            descriptions.add(language.piece(type).toLowerCase(java.util.Locale.ROOT) + " ×" + count);
        }
        if (descriptions.isEmpty()) {
            g.fillText("—", x + 1, y + 12);
        }
        String advantage = data.advantage() > 0 ? "+" + data.advantage() : "";
        if (!advantage.isEmpty()) {
            g.setTextAlign(TextAlignment.RIGHT);
            g.setFont(LABEL);
            g.setFill(ACCENT);
            g.fillText(advantage, getWidth() - 1, y + 12);
        }
        return side + " — " + (descriptions.isEmpty() ? language.text("без взятий", "no captures") : String.join(", ", descriptions))
                + (advantage.isEmpty() ? "" : language.text(", преимущество ", ", advantage ") + advantage);
    }
}
