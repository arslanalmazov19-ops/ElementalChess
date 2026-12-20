package com.elementalchess.app.view;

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

    public MaterialDisplay() {
        super(150, 36);
        setAccessibleRole(AccessibleRole.TEXT);
    }

    public void show(GameState state) {
        var data = MaterialSummary.from(state);
        if (data.equals(summary)) return;
        summary = data;
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        String white = drawRow(g, "Белые", Color.BLACK, data.white(), 0);
        String black = drawRow(g, "Чёрные", Color.WHITE, data.black(), 18);
        setAccessibleText("Взятые фигуры. " + white + ". " + black + ".");
    }

    private static String drawRow(GraphicsContext g, String side, Color enemy, MaterialSummary.Side data, int y) {
        g.setTextAlign(TextAlignment.LEFT);
        g.setFont(LABEL);
        g.setFill(TEXT);
        g.fillText(side, 0, y + 12);
        int x = 37;
        var descriptions = new ArrayList<String>();
        for (Type type : ORDER) {
            int count = data.captures().getOrDefault(type, 0);
            if (count == 0) continue;
            g.setFill(javafx.scene.paint.Color.web("#6E7C89"));
            g.fillRoundRect(x, y + 1, 15, 15, 3, 3);
            PieceSprites.draw(g, new Piece(type, enemy), x, y + 1, 15);
            if (count > 1) {
                g.setFont(COUNT);
                g.setFill(TEXT);
                g.fillText(Integer.toString(count), x + 14, y + 15);
            }
            x += count > 1 ? 19 : 16;
            descriptions.add(pieceLabel(type) + " ×" + count);
        }
        if (descriptions.isEmpty()) {
            g.fillText("—", x + 1, y + 12);
        }
        String advantage = data.advantage() > 0 ? "+" + data.advantage() : "";
        if (!advantage.isEmpty()) {
            g.setTextAlign(TextAlignment.RIGHT);
            g.setFont(LABEL);
            g.setFill(ACCENT);
            g.fillText(advantage, 149, y + 12);
        }
        return side + " — " + (descriptions.isEmpty() ? "без взятий" : String.join(", ", descriptions))
                + (advantage.isEmpty() ? "" : ", преимущество " + advantage);
    }

    private static String pieceLabel(Type type) {
        return switch (type) {
            case PAWN -> "пешка";
            case KNIGHT -> "конь";
            case BISHOP -> "слон";
            case ROOK -> "ладья";
            case QUEEN -> "ферзь";
            case KING -> "король";
        };
    }
}
