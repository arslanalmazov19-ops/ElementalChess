package com.elementalchess.app.view;

import com.elementalchess.app.Language;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.GameMode;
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
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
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
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Predicate;

public final class BoardView extends Region {
    private static final int SIZE = Position.SIZE;
    private static final int GUTTER = 28;
    private static final int MAX_SQUARE = 88;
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
    private VisualAssets.Theme theme;
    private Language language = Language.RU;
    private final BoardAnnotations annotations = new BoardAnnotations();
    private Position position;
    private Square selected;
    private Map<Square, Boolean> targets = Map.of();
    private Move previous;
    private MoveRecord lastRecord;
    private BoardMagic magic = BoardMagic.EMPTY;
    private PromotionMotion promotionMotion;
    private double promotionProgress = -1;
    private Ability targetingAbility;
    private Set<Square> magicTargets = Set.of();
    private Square firstLanding;
    private Square checkedKing;
    private int squareSize;
    private Press press;
    private boolean dragged;
    private Square arrowEnd;
    private HeldPiece held;
    private Motion motion;
    private MoveRecord magicMotion;
    private List<BoardMagic.Expired> expired = List.of();
    private Runnable actionFinished;
    private double travel;
    private Timeline movement;
    private Timeline residual;
    private Square emberSquare;
    private double emberProgress;
    private Square piercingAlly;
    private Timeline checkPulse;
    private double checkIntensity;

    public BoardView() {
        canvas.getGraphicsContext2D().setImageSmoothing(true);
        floating.getGraphicsContext2D().setImageSmoothing(true);
        floating.setManaged(false);
        floating.setMouseTransparent(true);
        floating.setVisible(false);
        getChildren().addAll(canvas, floating);
        setAccessibleRole(AccessibleRole.IMAGE_VIEW);
        setAccessibleText("Шахматная доска. Белые фигуры снизу.");
    }

    public void setTheme(VisualAssets.Theme theme) {
        this.theme = theme;
        repaint();
    }

    public void setLanguage(Language language) {
        this.language = language;
    }

    private static int cellSize(double width, double height) {
        return Math.max(0, Math.min(MAX_SQUARE, (int) ((Math.min(width, height) - 2 * GUTTER) / SIZE)));
    }

    static double frameWidth(double width, double height) {
        int cell = cellSize(width, height);
        return SIZE * cell + 2 * Math.min(24, cell * 0.30);
    }

    static int canvasExtent(double width, double height) {
        return SIZE * cellSize(width, height) + 2 * GUTTER;
    }

    public Bounds squareOnScreen(Square square) {
        return canvas.localToScreen(new javafx.geometry.BoundingBox(squareX(square, squareSize),
                squareY(square, squareSize), squareSize, squareSize));
    }

    public Bounds boardOnScreen() {
        return canvas.localToScreen(canvas.getLayoutBounds());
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
            if (actionFinished != null) {
                event.consume();
                return;
            }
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

    public void show(GameState state, Square selected, Map<Square, Boolean> targets, Ability targetingAbility,
                     Set<Square> magicTargets, Square firstLanding) {
        this.position = state.position();
        this.selected = selected;
        this.targets = Map.copyOf(targets);
        this.targetingAbility = targetingAbility;
        this.magicTargets = Set.copyOf(magicTargets);
        this.firstLanding = firstLanding;
        var history = state.history();
        lastRecord = history.isEmpty() ? null : history.getLast();
        previous = lastRecord == null ? null : lastRecord.movement().orElse(null);
        magic = BoardMagic.from(state);
        if (state.mode() == GameMode.MAGIC) BoardMagic.loadLayers();
        String effects = magic.accessibleDescription(language);
        setAccessibleText(language.text("Шахматная доска. Белые фигуры снизу.", "Chessboard. White is at the bottom.")
                + (effects.isEmpty() ? "" : " " + effects + "."));
        Square checkedKing = state.checkedKing().orElse(null);
        if (!Objects.equals(this.checkedKing, checkedKing)) {
            stopCheckPulse();
        }
        this.checkedKing = checkedKing;
        requestLayout();
    }

    public void animateAction(GameState before, GameState after, MoveRecord played, Runnable finished) {
        finishMovement();
        if (after.mode() == GameMode.MAGIC && played.movement().isPresent()) {
            var move = played.move();
            move.promotion().ifPresent(type -> promotionMotion = new PromotionMotion(move.to(), played.piece(),
                    new Piece(type, played.piece().color()),
                    played.abilityAction().filter(action -> action.ability() == Ability.FIRE_DASH).isPresent()));
        }
        expired = BoardMagic.expired(before, after);
        actionFinished = finished;
        if (played.abilityAction().isPresent() || played.impact().isPresent()) {
            clearHeld();
            magicMotion = played;
            piercingAlly = played.abilityAction().filter(cast -> cast.ability() == Ability.PIERCING_STRIKE)
                    .map(cast -> allyOnPath(before, played, cast.target())).orElse(null);
            startAnimation(actionDuration(played), Interpolator.LINEAR);
            return;
        }
        Move move = played.move();
        Point2D start = held == null ? boardCenter(move.from()) : held.pointer();
        clearHeld();
        var slides = new ArrayList<Slide>();
        slides.add(new Slide(played.piece(), start, move.to()));
        played.castling().ifPresent(right -> slides.add(new Slide(
                position.pieces().get(right.rookDestination()), boardCenter(right.rookHome()), right.rookDestination())));
        motion = new Motion(slides, played.capture());
        startAnimation(MOVE_DURATION, Interpolator.EASE_BOTH);
    }

    static Duration actionDuration(MoveRecord played) {
        return played.abilityAction().map(cast -> Duration.millis(switch (cast.ability()) {
            case FIRE_DASH -> 310;
            case SELF_THAW -> 320;
            case DOUBLE_JUMP, ROYAL_SHIELD -> 350;
            case PIERCING_STRIKE -> 425;
            case TELEPORTATION -> 285;
            case ICE_FREEZE -> 375;
        })).orElse(played.impact().isPresent() ? Duration.millis(325) : MOVE_DURATION);
    }

    public void returnHeldPiece() {
        if (held != null) {
            var slide = new Slide(held.piece(), held.pointer(), held.from());
            clearHeld();
            finishMovement();
            motion = new Motion(List.of(slide), Optional.empty());
            startAnimation(MOVE_DURATION, Interpolator.EASE_BOTH);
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
        stopResidual();
        actionFinished = null;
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

    private void startAnimation(Duration duration, Interpolator easing) {
        travel = 0;
        promotionProgress = -1;
        if (promotionMotion == null) {
            movement = timeline(duration, easing, fraction -> {
                travel = fraction;
                repaint();
            }, this::completeMovement);
        } else {
            double moveMs = duration.toMillis();
            double transformationStart = promotionMotion.fireDash() ? moveMs * 0.76 : moveMs;
            double transformationMs = 270;
            double total = transformationStart + transformationMs;
            movement = timeline(Duration.millis(total), Interpolator.LINEAR, fraction -> {
                double elapsed = fraction * total;
                travel = easing.interpolate(0.0, 1.0, Math.min(1, elapsed / moveMs));
                promotionProgress = (elapsed - transformationStart) / transformationMs;
                repaint();
            }, this::completeMovement);
        }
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
        promotionMotion = null;
        promotionProgress = -1;
        if (movement != null) {
            movement.stop();
            movement = null;
        }
        motion = null;
        magicMotion = null;
        piercingAlly = null;
        expired = List.of();
        Runnable finished = actionFinished;
        actionFinished = null;
        repaint();
        if (finished != null) {
            finished.run();
        }
    }

    private void completeMovement() {
        if (magicMotion != null && magicMotion.abilityAction().filter(cast -> cast.ability() == Ability.FIRE_DASH).isPresent()) {
            stopResidual();
            emberSquare = magicMotion.move().to();
            emberProgress = 0;
            residual = timeline(Duration.millis(135), Interpolator.LINEAR, fraction -> {
                emberProgress = fraction;
                repaint();
            }, () -> {
                stopResidual();
                repaint();
            });
            residual.play();
        }
        finishMovement();
    }

    private void stopResidual() {
        if (residual != null) {
            residual.stop();
            residual = null;
        }
        emberSquare = null;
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
        int square = cellSize(getWidth(), getHeight());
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
        int boardSize = SIZE * square;
        if (theme == null) {
            drawFrame(graphics, boardSize);
            drawSquares(graphics, square);
        } else {
            VisualAssets.drawFrame(graphics, theme.frame(), GUTTER, GUTTER, boardSize, Math.min(24, square * 0.30));
            graphics.drawImage(theme.board(), GUTTER, GUTTER, boardSize, boardSize);
        }
        drawCoordinates(graphics, square);
        drawHighlights(graphics, square);
        for (Square mark : annotations.marks()) {
            BoardAnnotations.drawSeal(graphics, canvasPoint(boardCenter(mark)), square,
                    position != null && position.pieces().containsKey(mark));
        }
        if (position != null) {
            position.pieces().forEach((location, piece) -> {
                if (!hidden(location)) {
                    int x = squareX(location, square);
                    int y = squareY(location, square);
                    var mark = magic.pieces().get(location);
                    if (mark != null) {
                        for (Kind kind : mark.effects()) {
                            BoardMagic.effectBehind(graphics, kind, x, y, square, statusOpacity(kind, location));
                        }
                    }
                    PieceSprites.drawOnBoard(graphics, piece, x, y,
                            square, lightSquare(location.file(), SIZE - 1 - location.rank()));
                }
            });
        }
        drawMotion(graphics);
        drawMagic(graphics, square);
        drawPromotion(graphics, square);
        drawTargets(graphics, square);
        drawMagicTargets(graphics, square);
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
        if (magicMotion != null && magicMotion.movement().filter(move -> move.to().equals(square)).isPresent()) {
            return true;
        }
        if (magicMotion != null && magicMotion.movement().isEmpty() && magicMotion.origin().equals(square)
                && magicMotion.impact().filter(impact -> impact.kind() == MoveRecord.Impact.Kind.COLLISION).isPresent()) {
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
        if (promotionProgress >= 0) return;
        for (Slide slide : motion.slides()) {
            Point2D destination = boardCenter(slide.to());
            Point2D middle = slide.from().add(destination.subtract(slide.from()).multiply(travel));
            drawPieceAt(graphics, slide.piece(), canvasPoint(middle));
        }
    }

    private void drawMagic(GraphicsContext graphics, int square) {
        var cast = magicMotion == null ? null : magicMotion.abilityAction().orElse(null);
        if (emberSquare != null) {
            ElementalEffects.fragments(graphics, canvasPoint(boardCenter(emberSquare)), square,
                    MagicVisuals.color(Ability.FIRE_DASH), 0.48 + emberProgress * 0.52, true);
        }
        for (Square wall : magic.walls()) {
            BoardMagic.wall(graphics, squareX(wall, square), squareY(wall, square), square, 1);
        }
        magic.pieces().forEach((location, mark) -> {
            if (!hidden(location)) {
                int x = squareX(location, square);
                int y = squareY(location, square);
                int position = 0;
                for (var kind : List.of(Kind.SHIELD, Kind.FREEZE, Kind.STUN)) {
                    if (!mark.effects().contains(kind)) continue;
                    double opacity = statusOpacity(kind, location);
                    if (opacity > 0) {
                        BoardMagic.effect(graphics, kind, x, y, square, opacity);
                        if (opacity >= 0.55) {
                            int badge = Math.max(8, square / 7);
                            BoardMagic.duration(graphics, kind, mark.durations().get(kind),
                                    x + 2 + position++ * (badge + 1), y + square - badge - 2, square);
                        }
                    }
                }
                if (mark.cooldown() > 0) {
                    BoardMagic.cooldown(graphics, mark.cooldown(), x, y, square);
                }
            }
        });
        for (var effect : expired) {
            var location = effect.square();
            var center = canvasPoint(boardCenter(location));
            if (effect.kind() == Kind.FREEZE) {
                if (cast != null && cast.ability() == Ability.SELF_THAW && effect.square().equals(magicMotion.origin())) {
                    continue;
                }
                ElementalEffects.cracks(graphics, center, square, 1 - travel);
                ElementalEffects.fragments(graphics, center, square, ElementalEffects.FROST, travel, false);
            }
            double opacity = (1 - travel) * 0.64;
            if (cast != null && cast.ability() == Ability.ICE_FREEZE && cast.target().equals(location)
                    && effect.kind() == Kind.SHIELD) {
                opacity = (1 - ElementalEffects.phase(travel, 0.43, 0.62)) * 0.88;
            }
            if (effect.kind() == Kind.SHIELD && magicMotion != null && magicMotion.impact().filter(impact ->
                    impact.kind() == MoveRecord.Impact.Kind.COLLISION && impact.shieldSquare().equals(location)).isPresent()) {
                double contact = cast != null && cast.ability() == Ability.PIERCING_STRIKE ? 0.70 : 0.50;
                opacity = (1 - ElementalEffects.phase(travel, contact, contact + 0.17)) * 0.88;
            }
            BoardMagic.effect(graphics, effect.kind(), squareX(location, square), squareY(location, square), square,
                    opacity);
            if (effect.kind() == Kind.STONE_WALL) {
                BoardMagic.burst(graphics, canvasPoint(boardCenter(location)), square, MagicVisuals.color(Ability.PIERCING_STRIKE),
                        Math.min(0.99, travel + 0.2));
            }
        }
        if (magicMotion != null && magicMotion.impact()
                .filter(impact -> impact.kind() == MoveRecord.Impact.Kind.COLLISION).isPresent()) {
            drawCollision(graphics, square);
            return;
        }
        if (cast == null) {
            return;
        }
        Point2D from = canvasPoint(boardCenter(magicMotion.origin()));
        Point2D to = canvasPoint(boardCenter(cast.target()));
        Color color = MagicVisuals.color(cast.ability());
        switch (cast.ability()) {
            case FIRE_DASH -> drawFire(graphics, square, from, to, false);
            case SELF_THAW -> drawFire(graphics, square, from, to, true);
            case DOUBLE_JUMP -> {
                Point2D middle = canvasPoint(boardCenter(cast.intermediate().orElseThrow()));
                double first = ElementalEffects.phase(travel, 0.10, 0.44);
                double second = ElementalEffects.phase(travel, 0.49, 0.81);
                Point2D center = travel < 0.49 ? hop(from, middle, first, square) : hop(middle, to, second, square);
                magicMotion.capture().ifPresent(capture -> {
                    if (second < 0.9) drawPieceAt(graphics, capture.piece(), to);
                });
                Point2D trail = second == 0 ? hop(from, middle, Math.max(0, first - 0.19), square)
                        : hop(middle, to, Math.max(0, second - 0.19), square);
                ElementalEffects.wind(graphics, trail.add(0, square * 0.21), square, travel * 1.6, 0.70);
                ElementalEffects.wind(graphics, middle.add(0, square * 0.20), square, (travel - 0.38) / 0.36, 0.85);
                ElementalEffects.wind(graphics, to.add(0, square * 0.20), square, (travel - 0.73) / 0.27,
                        magicMotion.capture().isPresent() ? 1 : 0.67);
                drawPieceAt(graphics, magicMotion.piece(), center);
            }
            case TELEPORTATION -> {
                boolean departure = travel < 0.5;
                graphics.save();
                graphics.setGlobalAlpha(departure ? Math.max(0, 1 - travel * 2.5) : Math.min(1, (travel - 0.5) * 2.5));
                drawPieceAt(graphics, magicMotion.piece(), departure ? from : to);
                graphics.restore();
                BoardMagic.burst(graphics, from, square, color, travel * 1.35);
                BoardMagic.burst(graphics, to, square, color, (travel - 0.38) * 1.5);
                BoardMagic.wave(graphics, from, square, color, travel * 2);
                BoardMagic.wave(graphics, to, square, color, (travel - 0.45) * 1.8);
                ElementalEffects.lightning(graphics, departure ? from : to, square,
                        departure ? 1 - travel * 2 : 2 - travel * 2, color);
            }
            case PIERCING_STRIKE -> {
                double advance = ElementalEffects.phase(travel, 0.18, 0.78);
                magicMotion.capture().ifPresent(capture -> {
                    if (advance < 0.93) drawPieceAt(graphics, capture.piece(), to);
                });
                spectralRook(graphics, from, to, advance);
                BoardMagic.wave(graphics, to, square, color, (travel - 0.73) / 0.27);
                ElementalEffects.fragments(graphics, to, square, ElementalEffects.ETHER, (travel - 0.74) / 0.25, false);
            }
            case ICE_FREEZE -> {
                double flight = Math.min(1, travel / 0.43);
                ElementalEffects.projectile(graphics, from, to, square, flight);
                BoardMagic.wave(graphics, to, square, color, (travel - 0.41) / 0.59);
                ElementalEffects.fragments(graphics, to, square, color, (travel - 0.43) / 0.55, false);
                if (magicMotion.impact().isPresent()) {
                    ElementalEffects.fragments(graphics, to, square, ElementalEffects.GOLD, (travel - 0.49) / 0.48, false);
                }
                magicMotion.movement().ifPresent(move -> {
                    var destination = canvasPoint(boardCenter(move.to()));
                    double slide = Math.clamp((travel - 0.42) / 0.55, 0, 1);
                    magicMotion.capture().ifPresent(capture -> {
                        if (slide < 0.92) drawPieceAt(graphics, capture.piece(), destination);
                    });
                    drawPieceAt(graphics, magicMotion.piece(), between(from, destination, slide));
                });
            }
            case ROYAL_SHIELD -> {
                double crownOffset = square * (PieceSprites.silhouette(magicMotion.piece()).top() - 0.5);
                ElementalEffects.spellbook(graphics, from.add(0, crownOffset - square * 0.145), square, travel);
                BoardMagic.burst(graphics, to, square, color, (travel - 0.16) / 0.83);
                BoardMagic.wave(graphics, to, square, color, (travel - 0.17) / 0.74);
            }
        }
    }

    private void drawFire(GraphicsContext graphics, int square, Point2D from, Point2D to, boolean thaw) {
        double movement = ElementalEffects.phase(travel, thaw ? 0.48 : 0.17, thaw ? 0.94 : 0.73);
        var center = between(from, to, movement);
        double baseOffset = square * (PieceSprites.silhouette(magicMotion.piece()).base() - 0.5);
        var feet = center.add(0, baseOffset);
        var origin = from.add(0, baseOffset);
        ElementalEffects.flame(graphics, origin, square, 1 - ElementalEffects.phase(travel, 0.12, 0.40));
        if (thaw) {
            double melt = 1 - ElementalEffects.phase(travel, 0.12, 0.59);
            BoardMagic.effect(graphics, Kind.FREEZE, (int) (from.getX() - square / 2.0),
                    (int) (from.getY() - square / 2.0), square, melt);
        } else {
            var direction = to.subtract(from).normalize();
            var trail = center.add(0, baseOffset * 0.65).subtract(direction.multiply(square * 0.20));
            ElementalEffects.fireTrail(graphics, trail, direction, square, travel);
            ElementalEffects.fragments(graphics, feet, square, MagicVisuals.color(Ability.FIRE_DASH),
                    (travel - 0.55) / 0.55, true);
        }
        if (magicMotion.movement().isPresent() && promotionProgress < 0) {
            var piece = movement >= 1 && promotionMotion == null
                    ? position.pieces().get(magicMotion.move().to()) : magicMotion.piece();
            drawPieceAt(graphics, piece, center);
        }
        if (thaw) {
            ElementalEffects.cracks(graphics, from, square, 1 - ElementalEffects.phase(travel, 0.23, 0.52));
            ElementalEffects.fragments(graphics, from, square, ElementalEffects.FROST, (travel - 0.16) / 0.50, false);
            ElementalEffects.fragments(graphics, from, square / 2, ElementalEffects.ICE_LIGHT, (travel - 0.28) / 0.72, true);
        }
        if (!thaw && travel < 0.9) {
            ElementalEffects.flame(graphics, feet.add(-square * 0.21, 0), square / 2, Math.sin(Math.PI * travel));
            ElementalEffects.flame(graphics, feet.add(square * 0.21, 0), square / 2, Math.sin(Math.PI * travel));
        }
        ElementalEffects.flame(graphics, feet, square / 2, Math.sin(Math.PI * travel));
    }

    private double statusOpacity(Kind kind, Square location) {
        var cast = magicMotion == null ? null : magicMotion.abilityAction().orElse(null);
        if (cast != null && cast.target().equals(location)) {
            if (kind == Kind.FREEZE && cast.ability() == Ability.ICE_FREEZE) {
                return 0.88 * ElementalEffects.phase(travel, 0.43, 0.68);
            }
            if (kind == Kind.SHIELD && cast.ability() == Ability.ROYAL_SHIELD) {
                return 0.88 * ElementalEffects.phase(travel, 0.17, 0.76);
            }
        }
        return 0.88;
    }

    private void drawPromotion(GraphicsContext graphics, int square) {
        if (promotionMotion == null || promotionProgress < 0) return;
        var center = canvasPoint(boardCenter(promotionMotion.destination()));
        double progress = Math.clamp(promotionProgress, 0, 1);
        graphics.save();
        graphics.setGlobalAlpha(1 - ElementalEffects.phase(progress, 0.06, 0.49));
        drawPieceAt(graphics, promotionMotion.pawn(), center);
        graphics.setGlobalAlpha(ElementalEffects.phase(progress, 0.30, 0.84));
        drawPieceAt(graphics, promotionMotion.promoted(), center);
        graphics.restore();
        double energy = Math.sin(Math.PI * progress);
        switch (promotionMotion.promoted().type()) {
            case QUEEN -> ElementalEffects.lightning(graphics, center, square, energy,
                    MagicVisuals.color(Ability.TELEPORTATION));
            case ROOK -> {
                graphics.save();
                graphics.setGlobalAlpha(0.65 * energy);
                PieceSprites.drawRookOutline(graphics, promotionMotion.promoted().color(),
                        center.getX() - square / 2.0, center.getY() - square / 2.0, square);
                graphics.restore();
                BoardMagic.wave(graphics, center, square, ElementalEffects.ETHER, progress);
            }
            case BISHOP -> {
                ElementalEffects.fragments(graphics, center, square, ElementalEffects.FROST, progress, false);
                BoardMagic.effect(graphics, Kind.FREEZE, (int) (center.getX() - square / 2.0),
                        (int) (center.getY() - square / 2.0), square, energy * 0.8);
            }
            case KNIGHT -> ElementalEffects.wind(graphics, center, square, progress, 1);
            default -> throw new IllegalStateException("Unsupported promotion: " + promotionMotion.promoted());
        }
    }

    private void spectralRook(GraphicsContext graphics, Point2D from, Point2D to, double advance) {
        var center = between(from, to, advance);
        double allyAt = piercingAlly == null ? 0.5 : fractionAlong(from, to, canvasPoint(boardCenter(piercingAlly)));
        double materialize = Math.min(0.94, Math.max(0.67, allyAt + 0.04));
        double spectral = ElementalEffects.phase(travel, 0, 0.13)
                * (1 - ElementalEffects.phase(advance, materialize, 1));
        if (spectral > 0) {
            graphics.save();
            for (int echo = 3; echo >= 1; echo--) {
                if (advance <= 0) break;
                graphics.setGlobalAlpha(spectral * (0.35 - echo * 0.08));
                drawSpectralAt(graphics, between(from, to, Math.max(0, advance - echo * 0.06)));
            }
            graphics.setGlobalAlpha(spectral * 0.48);
            drawSpectralAt(graphics, center);
            graphics.setGlobalAlpha(1 - spectral * 0.64);
            drawPieceAt(graphics, magicMotion.piece(), center);
            graphics.restore();
        } else {
            drawPieceAt(graphics, magicMotion.piece(), center);
        }
        BoardMagic.wave(graphics, from, squareSize, ElementalEffects.ETHER, travel / 0.32);
        if (piercingAlly != null) {
            var ally = canvasPoint(boardCenter(piercingAlly));
            BoardMagic.wave(graphics, ally, squareSize, ElementalEffects.ETHER, (advance - allyAt + 0.07) / 0.27);
        }
    }

    private void drawSpectralAt(GraphicsContext graphics, Point2D center) {
        int x = (int) Math.round(center.getX() - squareSize / 2.0);
        int y = (int) Math.round(center.getY() - squareSize / 2.0);
        PieceSprites.drawRookOutline(graphics, magicMotion.piece().color(), x, y, squareSize);
    }

    private static double fractionAlong(Point2D from, Point2D to, Point2D point) {
        return Math.min(1, from.distance(point) / from.distance(to));
    }

    private static Square allyOnPath(GameState before, MoveRecord played, Square to) {
        var from = played.origin();
        int stepFile = Integer.compare(to.file(), from.file());
        int stepRank = Integer.compare(to.rank(), from.rank());
        for (int file = from.file() + stepFile, rank = from.rank() + stepRank;
                file != to.file() || rank != to.rank(); file += stepFile, rank += stepRank) {
            var cell = new Square(file, rank);
            var piece = before.position().pieces().get(cell);
            if (piece != null && piece.color() == played.piece().color()) return cell;
        }
        return null;
    }

    private void drawCollision(GraphicsContext graphics, int square) {
        var impact = magicMotion.impact().orElseThrow();
        var color = MagicVisuals.color(Ability.ROYAL_SHIELD);
        Point2D from = canvasPoint(boardCenter(magicMotion.origin()));
        Point2D shield = canvasPoint(boardCenter(impact.shieldSquare()));
        Point2D landing = canvasPoint(boardCenter(magicMotion.movement().map(Move::to).orElse(magicMotion.origin())));
        var cast = magicMotion.abilityAction().orElse(null);
        boolean piercing = cast != null && cast.ability() == Ability.PIERCING_STRIKE;
        double hitAt = piercing ? 0.70 : 0.50;
        boolean approaching = travel < hitAt;
        Point2D middle = magicMotion.abilityAction().flatMap(action -> action.intermediate())
                .map(cell -> canvasPoint(boardCenter(cell))).orElse(from);
        Point2D contact = between(middle, shield, 0.87);
        Point2D piece = travel < 0.23 && !middle.equals(from) ? hop(from, middle, travel / 0.23, square)
                : approaching ? between(middle, contact, Math.min(1, middle.equals(from) ? travel * 2 : (travel - 0.23) / 0.27))
                        : between(contact, landing, ElementalEffects.phase(travel, hitAt, 0.92));
        if (piercing && approaching) {
            spectralRook(graphics, from, contact, ElementalEffects.phase(travel, 0.16, hitAt));
        } else {
            drawPieceAt(graphics, magicMotion.piece(), piece);
        }
        if (piercing) {
            ElementalEffects.fragments(graphics, shield, square, ElementalEffects.ETHER, (travel - hitAt) / (1 - hitAt), false);
        }
        if (cast != null && cast.ability() == Ability.DOUBLE_JUMP) {
            ElementalEffects.wind(graphics, piece.add(0, square * 0.2), square / 2, travel, 0.7);
            ElementalEffects.wind(graphics, shield, square, (travel - 0.48) / 0.52, 1);
        }
        ElementalEffects.fragments(graphics, shield, square, color, (travel - hitAt) / (1 - hitAt), false);
        BoardMagic.wave(graphics, shield, square, color, (travel - hitAt) / (1 - hitAt));
    }

    private static Point2D hop(Point2D from, Point2D to, double fraction, int square) {
        return between(from, to, fraction).subtract(0, Math.sin(Math.PI * fraction) * square * 0.28);
    }

    private static Point2D between(Point2D from, Point2D to, double fraction) {
        return from.add(to.subtract(from).multiply(fraction));
    }

    private void drawPieceAt(GraphicsContext graphics, Piece piece, Point2D center) {
        int x = (int) Math.round(center.getX() - squareSize / 2.0);
        int y = (int) Math.round(center.getY() - squareSize / 2.0);
        int file = (int) Math.floor((center.getX() - GUTTER) / squareSize);
        int row = (int) Math.floor((center.getY() - GUTTER) / squareSize);
        PieceSprites.drawOnBoard(graphics, piece, x, y, squareSize, lightSquare(file, row));
    }

    private void drawFloating() {
        floating.setWidth(squareSize);
        floating.setHeight(squareSize);
        var graphics = floating.getGraphicsContext2D();
        graphics.clearRect(0, 0, squareSize, squareSize);
        var origin = held.from();
        PieceSprites.drawOnBoard(graphics, held.piece(), 0, 0, squareSize,
                lightSquare(origin.file(), SIZE - 1 - origin.rank()));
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
        if (lastRecord != null && previous == null && lastRecord.abilityAction().isPresent()) {
            var cast = lastRecord.abilityAction().orElseThrow();
            var accent = MagicVisuals.color(cast.ability()).deriveColor(0, 1, 1, 0.27);
            paintSquare(graphics, lastRecord.origin(), square, accent);
            paintSquare(graphics, cast.target(), square, accent);
        }
        if (lastRecord != null) {
            lastRecord.impact().ifPresent(impact -> {
                var accent = MagicVisuals.color(Ability.ROYAL_SHIELD).deriveColor(0, 1, 1, 0.22);
                paintSquare(graphics, impact.shieldSquare(), square, accent);
                if (previous == null && lastRecord.abilityAction().isEmpty()) {
                    paintSquare(graphics, lastRecord.origin(), square, accent);
                }
            });
        }
        if (checkedKing != null) {
            paintSquare(graphics, checkedKing, square, CHECK.deriveColor(0, 1, 1, 0.40 + checkIntensity * 0.30));
            outlineSquare(graphics, checkedKing, square, CHECK);
        }
    }

    private void drawMagicTargets(GraphicsContext graphics, int square) {
        if (targetingAbility == null) {
            return;
        }
        Color color = MagicVisuals.color(targetingAbility);
        if (firstLanding != null) {
            outlineSquare(graphics, firstLanding, square, color);
        }
        for (var location : magicTargets) {
            int x = squareX(location, square);
            int y = squareY(location, square);
            int pixel = Math.max(3, square / 10);
            graphics.setStroke(Color.web("#17191E", 0.68));
            graphics.setLineWidth(1);
            graphics.strokeRect(x + 4, y + 4, square - 8, square - 8);
            graphics.setStroke(color);
            graphics.strokeRect(x + 5, y + 5, square - 10, square - 10);
            graphics.setFill(color);
            graphics.fillRect(x + square - pixel - 5, y + square - pixel - 5, pixel, pixel);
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
                graphics.setFill(lightSquare(file, row) ? LIGHT_SQUARE : DARK_SQUARE);
                graphics.fillRect(GUTTER + file * square, GUTTER + row * square, square, square);
            }
        }
    }

    private static boolean lightSquare(int file, int row) {
        return (file + row) % 2 == 0;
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

    private record PromotionMotion(Square destination, Piece pawn, Piece promoted, boolean fireDash) { }

    private record HeldPiece(Square from, Piece piece, Point2D pointer) {
    }

    private record Slide(Piece piece, Point2D from, Square to) {
    }

    private record Motion(List<Slide> slides, Optional<Capture> capture) {
    }
}
