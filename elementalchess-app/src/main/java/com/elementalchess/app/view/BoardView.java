package com.elementalchess.app.view;

import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.MoveRecord.Capture;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.event.EventHandler;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Predicate;

public final class BoardView extends Region {
    private static final int SIZE = Position.SIZE;
    private static final int GUTTER = 28;
    private static final int MAX_SQUARE = 58;
    private static final double DRAG_THRESHOLD = 5;
    private static final Duration MOVE_DURATION = Duration.millis(150);
    private static final Duration CHECK_DURATION = Duration.millis(500);
    private static final Color LIGHT_SQUARE = Color.web("#E2D8B9");
    private static final Color DARK_SQUARE = Color.web("#788474");
    private static final Color COORDINATE = Color.web("#D5DBE5");
    private static final Color FRAME_GLOW = Color.web("#64B5EF", 0.12);
    private static final Color FRAME_EDGE = Color.web("#64B5EF", 0.55);
    private static final Color LAST_MOVE = Color.web("#64B5EF", 0.32);
    private static final Color SELECTION = Color.web("#37637F");
    private static final Color SELECTION_FILL = Color.web("#64B5EF", 0.34);
    private static final Color TARGET = Color.web("#1A374A", 0.54);
    private static final Color CAPTURE = Color.web("#29455E", 0.94);
    private static final Color CHECK = Color.web("#D94B4B");

    private final Canvas canvas = new Canvas();
    private final Canvas floating = new Canvas();
    private final BoardAnnotations annotations = new BoardAnnotations();
    private final EventHandler<KeyEvent> clearOnEscape = event -> {
        if (event.getCode() == KeyCode.ESCAPE) {
            clearAnnotations();
            event.consume();
        }
    };
    private Position position;
    private Square selected;
    private Map<Square, Boolean> targets = Map.of();
    private Move previous;
    private Square checkedKing;
    private int squareSize;
    private Press press;
    private boolean dragged;
    private Square arrowEnd;
    private HeldPiece held;
    private Motion motion;
    private double travel;
    private Timeline movement;
    private Timeline checkPulse;
    private double checkIntensity;

    public BoardView() {
        floating.setManaged(false);
        floating.setMouseTransparent(true);
        floating.setVisible(false);
        getChildren().addAll(canvas, floating);
        sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, clearOnEscape);
            }
            if (newScene != null) {
                newScene.addEventFilter(KeyEvent.KEY_PRESSED, clearOnEscape);
            }
        });
        setAccessibleRole(AccessibleRole.IMAGE_VIEW);
        setAccessibleText("Шахматная доска. Белые фигуры снизу.");
    }

    public void setMoveHandlers(Consumer<Square> click, Predicate<Square> beginDrag, BiConsumer<Square, Square> drop) {
        canvas.setOnMousePressed(this::press);
        canvas.setOnMouseDragged(event -> drag(event, beginDrag));
        canvas.setOnMouseReleased(event -> release(event, click, drop));
    }

    private void press(MouseEvent event) {
        MouseButton button = event.getButton();
        Square square = squareAt(event);
        if (square == null || press != null || held != null
                || (button != MouseButton.PRIMARY && button != MouseButton.SECONDARY)) {
            return;
        }
        if (button == MouseButton.PRIMARY) {
            finishMovement();
        }
        press = new Press(button, square, event.getSceneX(), event.getSceneY());
        dragged = false;
        event.consume();
    }

    private void drag(MouseEvent event, Predicate<Square> beginDrag) {
        if (press == null || squareSize <= 0) {
            return;
        }
        if (!dragged && press.hasMoved(event)) {
            dragged = true;
            if (press.button() == MouseButton.PRIMARY && position != null) {
                Piece piece = position.pieces().get(press.square());
                if (piece != null && beginDrag.test(press.square())) {
                    held = new HeldPiece(press.square(), piece, pointer(event));
                    drawFloating();
                }
            }
        }
        if (press.button() == MouseButton.SECONDARY) {
            arrowEnd = squareAt(event);
        } else if (held != null) {
            held = new HeldPiece(held.from(), held.piece(), pointer(event));
            moveFloating();
        }
        repaint();
        event.consume();
    }

    private void release(MouseEvent event, Consumer<Square> click, BiConsumer<Square, Square> drop) {
        if (press == null || press.button() != event.getButton()) {
            return;
        }
        Press released = press;
        boolean wasDrag = dragged || released.hasMoved(event);
        Square target = squareAt(event);
        press = null;
        arrowEnd = null;
        dragged = false;
        event.consume();
        if (released.button() == MouseButton.SECONDARY) {
            if (target != null && !released.square().equals(target)) {
                annotations.toggleArrow(released.square(), target);
            } else if (!wasDrag && released.square().equals(target)) {
                annotations.toggleMark(target);
            }
            repaint();
        } else if (held != null) {
            if (squareSize > 0) {
                held = new HeldPiece(held.from(), held.piece(), pointer(event));
                moveFloating();
            }
            if (target == null) {
                returnHeldPiece();
            } else {
                drop.accept(released.square(), target);
            }
        } else if (!wasDrag && released.square().equals(target)) {
            clearAnnotations();
            click.accept(target);
        }
    }

    private Square squareAt(MouseEvent event) {
        Point2D local = canvas.sceneToLocal(event.getSceneX(), event.getSceneY());
        return squareAtCanvas(local.getX(), local.getY(), squareSize);
    }

    static Square squareAtCanvas(double x, double y, int squareSize) {
        int edge = GUTTER + SIZE * squareSize;
        if (squareSize <= 0 || x < GUTTER || x >= edge || y < GUTTER || y >= edge) {
            return null;
        }
        return new Square((int) ((x - GUTTER) / squareSize), SIZE - 1 - (int) ((y - GUTTER) / squareSize));
    }

    private Point2D pointer(MouseEvent event) {
        Point2D local = canvas.sceneToLocal(event.getSceneX(), event.getSceneY());
        return new Point2D((local.getX() - GUTTER) / squareSize, (local.getY() - GUTTER) / squareSize);
    }

    public void show(Position position, Square selected, Map<Square, Boolean> targets, Move previous,
                     Square checkedKing) {
        this.position = position;
        this.selected = selected;
        this.targets = Map.copyOf(targets);
        this.previous = previous;
        if (!Objects.equals(this.checkedKing, checkedKing)) {
            stopCheckPulse();
        }
        this.checkedKing = checkedKing;
        requestLayout();
    }

    public void animateMove(MoveRecord played) {
        Move move = played.move();
        Point2D start = held == null ? boardCenter(move.from()) : held.pointer();
        clearHeld();
        var slides = new ArrayList<Slide>();
        slides.add(new Slide(played.piece(), start, move.to()));
        played.castling().ifPresent(right -> slides.add(new Slide(
                position.pieces().get(right.rookDestination()), boardCenter(right.rookHome()), right.rookDestination())));
        animate(new Motion(slides, played.capture()));
    }

    public void returnHeldPiece() {
        if (held != null) {
            var slide = new Slide(held.piece(), held.pointer(), held.from());
            clearHeld();
            animate(new Motion(List.of(slide), Optional.empty()));
        }
    }

    public void pulseCheck() {
        stopCheckPulse();
        if (checkedKing != null) {
            checkPulse = timeline(CHECK_DURATION, Interpolator.LINEAR, fraction -> {
                checkIntensity = Math.sin(Math.PI * fraction);
                repaint();
            }, () -> {
                checkIntensity = 0;
                checkPulse = null;
                repaint();
            });
            checkPulse.play();
        }
    }

    public void resetBoardEffects() {
        press = null;
        dragged = false;
        clearAnnotations();
        clearHeld();
        stopCheckPulse();
        finishMovement();
    }

    public void clearAnnotations() {
        if (press != null && press.button() == MouseButton.SECONDARY) {
            press = null;
            dragged = false;
        }
        arrowEnd = null;
        annotations.clear();
        requestLayout();
    }

    private void animate(Motion next) {
        finishMovement();
        motion = next;
        travel = 0;
        movement = timeline(MOVE_DURATION, Interpolator.EASE_BOTH, fraction -> {
            travel = fraction;
            repaint();
        }, this::finishMovement);
        movement.play();
        repaint();
    }

    private static Timeline timeline(Duration duration, Interpolator curve, DoubleConsumer frame, Runnable end) {
        var progress = new SimpleDoubleProperty();
        progress.addListener((observable, oldValue, newValue) -> frame.accept(newValue.doubleValue()));
        var timeline = new Timeline(new KeyFrame(duration, new KeyValue(progress, 1.0, curve)));
        timeline.setOnFinished(event -> end.run());
        return timeline;
    }

    private void finishMovement() {
        if (movement != null) {
            movement.stop();
            movement = null;
        }
        if (motion != null) {
            motion = null;
            repaint();
        }
    }

    private void stopCheckPulse() {
        if (checkPulse != null) {
            checkPulse.stop();
            checkPulse = null;
        }
        checkIntensity = 0;
    }

    private void clearHeld() {
        held = null;
        floating.setVisible(false);
    }

    @Override
    protected void layoutChildren() {
        int square = Math.min(MAX_SQUARE, (int) ((Math.min(getWidth(), getHeight()) - 2 * GUTTER) / SIZE));
        squareSize = square;
        if (square <= 0) {
            canvas.setWidth(0);
            canvas.setHeight(0);
            floating.setVisible(false);
            return;
        }

        int extent = SIZE * square + 2 * GUTTER;
        canvas.setWidth(extent);
        canvas.setHeight(extent);
        canvas.relocate(Math.floor((getWidth() - extent) / 2), Math.floor((getHeight() - extent) / 2));
        if (held != null) {
            drawFloating();
        }
        repaint();
    }

    private void repaint() {
        int square = squareSize;
        if (square <= 0) {
            return;
        }
        double extent = canvas.getWidth();
        GraphicsContext graphics = canvas.getGraphicsContext2D();
        graphics.clearRect(0, 0, extent, extent);
        drawFrame(graphics, SIZE * square);
        drawSquares(graphics, square);
        drawCoordinates(graphics, square);
        drawHighlights(graphics, square);
        for (Square mark : annotations.marks()) {
            BoardAnnotations.drawSeal(graphics, canvasPoint(boardCenter(mark)), square,
                    position != null && position.pieces().containsKey(mark));
        }
        if (position != null) {
            position.pieces().forEach((location, piece) -> {
                if (!hidden(location)) {
                    PixelPieces.draw(graphics, piece, squareX(location, square), squareY(location, square), square);
                }
            });
        }
        drawMotion(graphics);
        drawTargets(graphics, square);
        for (var arrow : annotations.arrows()) {
            drawArrow(graphics, arrow, false);
        }
        if (press != null && arrowEnd != null && !press.square().equals(arrowEnd)) {
            drawArrow(graphics, new BoardAnnotations.Arrow(press.square(), arrowEnd), true);
        }
    }

    private boolean hidden(Square square) {
        if (held != null && held.from().equals(square)) {
            return true;
        }
        if (motion != null) {
            for (Slide slide : motion.slides()) {
                if (slide.to().equals(square)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void drawMotion(GraphicsContext graphics) {
        if (motion == null) {
            return;
        }
        motion.capture().ifPresent(capture -> {
            graphics.setGlobalAlpha(Math.max(0, 1 - travel * 1.65));
            drawPieceAt(graphics, capture.piece(), canvasPoint(boardCenter(capture.square())));
            graphics.setGlobalAlpha(1);
        });
        for (Slide slide : motion.slides()) {
            Point2D destination = boardCenter(slide.to());
            Point2D middle = slide.from().add(destination.subtract(slide.from()).multiply(travel));
            drawPieceAt(graphics, slide.piece(), canvasPoint(middle));
        }
    }

    private void drawPieceAt(GraphicsContext graphics, Piece piece, Point2D center) {
        int x = (int) Math.round(center.getX() - squareSize / 2.0);
        int y = (int) Math.round(center.getY() - squareSize / 2.0);
        PixelPieces.draw(graphics, piece, x, y, squareSize);
    }

    private void drawFloating() {
        floating.setWidth(squareSize);
        floating.setHeight(squareSize);
        var graphics = floating.getGraphicsContext2D();
        graphics.clearRect(0, 0, squareSize, squareSize);
        PixelPieces.draw(graphics, held.piece(), 0, 0, squareSize);
        moveFloating();
        floating.setVisible(true);
    }

    private void moveFloating() {
        Point2D center = canvasPoint(held.pointer());
        floating.relocate(Math.round(canvas.getLayoutX() + center.getX() - squareSize / 2.0),
                Math.round(canvas.getLayoutY() + center.getY() - squareSize / 2.0));
    }

    private void drawArrow(GraphicsContext graphics, BoardAnnotations.Arrow arrow, boolean preview) {
        Square bend = arrow.bend();
        BoardAnnotations.drawArrow(graphics, canvasPoint(boardCenter(arrow.from())),
                bend == null ? null : canvasPoint(boardCenter(bend)), canvasPoint(boardCenter(arrow.to())),
                squareSize, preview);
    }

    private static Point2D boardCenter(Square square) {
        return new Point2D(square.file() + 0.5, SIZE - square.rank() - 0.5);
    }

    private Point2D canvasPoint(Point2D boardPoint) {
        return new Point2D(GUTTER + boardPoint.getX() * squareSize, GUTTER + boardPoint.getY() * squareSize);
    }

    private void drawHighlights(GraphicsContext graphics, int square) {
        if (previous != null) {
            paintSquare(graphics, previous.from(), square, LAST_MOVE);
            paintSquare(graphics, previous.to(), square, LAST_MOVE);
        }
        if (selected != null) {
            paintSquare(graphics, selected, square, SELECTION_FILL);
            outlineSquare(graphics, selected, square, SELECTION);
        }
        if (checkedKing != null) {
            paintSquare(graphics, checkedKing, square, CHECK.deriveColor(0, 1, 1, 0.40 + checkIntensity * 0.30));
            outlineSquare(graphics, checkedKing, square, CHECK);
        }
    }

    private void drawTargets(GraphicsContext graphics, int square) {
        graphics.setLineWidth(2);
        for (var target : targets.entrySet()) {
            int x = squareX(target.getKey(), square);
            int y = squareY(target.getKey(), square);
            if (target.getValue()) {
                graphics.setStroke(CAPTURE);
                graphics.strokeRoundRect(x + 3, y + 3, square - 6, square - 6, 9, 9);
            } else {
                double diameter = Math.max(4, square * 0.17);
                double inset = (square - diameter) / 2;
                graphics.setFill(TARGET);
                graphics.fillOval(x + inset, y + inset, diameter, diameter);
            }
        }
    }

    private static void paintSquare(GraphicsContext graphics, Square location, int square, Color color) {
        graphics.setFill(color);
        graphics.fillRect(squareX(location, square), squareY(location, square), square, square);
    }

    private static void outlineSquare(GraphicsContext graphics, Square location, int square, Color color) {
        graphics.setStroke(color);
        graphics.setLineWidth(2);
        graphics.strokeRect(squareX(location, square) + 1, squareY(location, square) + 1, square - 2, square - 2);
    }

    private static int squareX(Square location, int square) {
        return GUTTER + location.file() * square;
    }

    private static int squareY(Square location, int square) {
        return GUTTER + (SIZE - 1 - location.rank()) * square;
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

    private record Press(MouseButton button, Square square, double x, double y) {
        boolean hasMoved(MouseEvent event) {
            return Math.hypot(event.getSceneX() - x, event.getSceneY() - y) >= DRAG_THRESHOLD;
        }
    }

    private record HeldPiece(Square from, Piece piece, Point2D pointer) {
    }

    private record Slide(Piece piece, Point2D from, Square to) {
    }

    private record Motion(List<Slide> slides, Optional<Capture> capture) {
    }
}
