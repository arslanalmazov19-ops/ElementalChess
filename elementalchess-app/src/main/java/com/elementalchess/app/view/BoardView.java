package com.elementalchess.app.view;

import com.elementalchess.engine.model.Position;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

public final class BoardView extends Region {
    private static final int SIZE = Position.SIZE;
    private static final int GUTTER = 28;
    private static final int MAX_SQUARE = 58;
    private static final Color LIGHT_SQUARE = Color.web("#E2D8B9");
    private static final Color DARK_SQUARE = Color.web("#788474");
    private static final Color COORDINATE = Color.web("#D5DBE5");
    private static final Color FRAME_GLOW = Color.web("#64B5EF", 0.12);
    private static final Color FRAME_EDGE = Color.web("#64B5EF", 0.55);

    private final Canvas canvas = new Canvas();
    private Position position;

    public BoardView() {
        getChildren().add(canvas);
        setAccessibleRole(AccessibleRole.IMAGE_VIEW);
        setAccessibleText("Начальная шахматная расстановка. Белые фигуры снизу.");
    }

    public void setPosition(Position position) {
        this.position = position;
        requestLayout();
    }

    @Override
    protected void layoutChildren() {
        int square = Math.min(MAX_SQUARE, (int) ((Math.min(getWidth(), getHeight()) - 2 * GUTTER) / SIZE));
        if (square <= 0) {
            canvas.setWidth(0);
            canvas.setHeight(0);
            return;
        }

        int extent = SIZE * square + 2 * GUTTER;
        canvas.setWidth(extent);
        canvas.setHeight(extent);
        canvas.relocate(Math.floor((getWidth() - extent) / 2), Math.floor((getHeight() - extent) / 2));

        GraphicsContext graphics = canvas.getGraphicsContext2D();
        graphics.clearRect(0, 0, extent, extent);
        drawFrame(graphics, SIZE * square);
        drawSquares(graphics, square);
        drawCoordinates(graphics, square);
        if (position != null) {
            position.pieces().forEach((location, piece) -> PixelPieces.draw(graphics, piece,
                    GUTTER + location.file() * square,
                    GUTTER + (SIZE - 1 - location.rank()) * square, square));
        }
    }

    private static void drawFrame(GraphicsContext graphics, int boardSize) {
        graphics.setFill(FRAME_GLOW);
        graphics.fillRect(GUTTER - 3, GUTTER - 3, boardSize + 6, boardSize + 6);
        graphics.setFill(FRAME_EDGE);
        graphics.fillRect(GUTTER - 1, GUTTER - 1, boardSize + 2, boardSize + 2);
    }

    private static void drawSquares(GraphicsContext graphics, int square) {
        for (int row = 0; row < SIZE; row++) {
            for (int file = 0; file < SIZE; file++) {
                graphics.setFill((row + file) % 2 == 0 ? LIGHT_SQUARE : DARK_SQUARE);
                graphics.fillRect(GUTTER + file * square, GUTTER + row * square, square, square);
            }
        }
    }

    private static void drawCoordinates(GraphicsContext graphics, int square) {
        graphics.setFill(COORDINATE);
        graphics.setFont(Font.font("Monospaced", 13));
        graphics.setTextAlign(TextAlignment.CENTER);
        graphics.setTextBaseline(VPos.CENTER);
        for (int index = 0; index < SIZE; index++) {
            double center = GUTTER + (index + 0.5) * square;
            graphics.fillText(Integer.toString(SIZE - index), GUTTER / 2.0, center);
            graphics.fillText(Character.toString('a' + index), center, GUTTER + SIZE * square + GUTTER / 2.0);
        }
    }
}
