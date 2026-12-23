package com.elementalchess.app;

import com.elementalchess.app.controller.GameController;
import com.elementalchess.app.session.GameSession;
import com.elementalchess.app.view.BoardView;
import com.elementalchess.app.view.PieceSprites;
import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.ReadyPosition;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.stage.Stage;
import javafx.stage.Window;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.elementalchess.app.MagicUiScenario.*;
import static com.elementalchess.engine.model.Ability.*;
import static com.elementalchess.engine.model.Piece.Color.*;
import static com.elementalchess.engine.model.Piece.Type.*;

/** Opt-in integration and timing harness for the real FXML scene on a JavaFX runtime. */
public final class FxMagicSmoke {
    private static final int SAMPLES = 20;
    private static final int WARMUP = 4;

    private final Stage stage;
    private final Scene scene;
    private final BoardView board;
    private final Canvas canvas;
    private final GameController controller;
    private final GameSession session;

    private FxMagicSmoke() throws Exception {
        var loader = new FXMLLoader(ElementalChessApplication.class.getResource("game.fxml"));
        scene = new Scene(loader.load(), 826, 630);
        controller = loader.getController();
        var field = GameController.class.getDeclaredField("session");
        field.setAccessible(true);
        session = (GameSession) field.get(controller);
        stage = new Stage();
        stage.setTitle("ElementalChess UI verification");
        stage.setScene(scene);
        stage.setMinWidth(600);
        stage.setMinHeight(490);
        stage.show();
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        board = (BoardView) scene.lookup("#board");
        canvas = (Canvas) board.getChildrenUnmodifiable().getFirst();
    }

    public static void main(String[] args) throws Exception {
        Path screenshots = Path.of(args[0]);
        Files.createDirectories(screenshots);
        Platform.startup(() -> Platform.setImplicitExit(false));
        try {
            var ui = fx(FxMagicSmoke::new);
            ui.verifyOpening(screenshots);
            ui.playFullGame(screenshots);
            ui.verifyClassicTransitions(screenshots);
            ui.legalDotsAndEnPassant();
            ui.shieldInteractions(screenshots);
            ui.refinedChoicesAndDraws(screenshots);
            ui.mutualDraw(screenshots);
            ui.promotion(screenshots);
            ui.useThemeForEffectScreenshots();
            ui.captureEffects(screenshots.resolve("sequences"));
            ui.capturePromotions(screenshots.resolve("promotions"));
            ui.captureStackedEffects(screenshots);
            if (args.length == 1) ui.benchmark();
            fx(() -> { ui.stage.close(); return null; });
        } finally {
            Platform.exit();
        }
    }

    private void useThemeForEffectScreenshots() throws Exception {
        fx(() -> {
            var theme = com.elementalchess.app.view.VisualAssets.Theme.ENCHANTED_MARBLE;
            var view = scene.getRoot();
            scene.setRoot(new javafx.scene.layout.StackPane());
            scene.setRoot(Navigation.backdrop(theme.background(), view, 0.48));
            controller.setTheme(theme);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            return null;
        });
    }

    private void verifyOpening(Path screenshots) throws Exception {
        fx(() -> {
            require(session.state().position().pieces().size() == 32, "opening contains 32 pieces");
            assertOpeningSprites();
            return null;
        });
        shot(screenshots.resolve("initial-board.png"));
        var frameInsets = fx(() -> new Point2D(stage.getWidth() - scene.getWidth(),
                stage.getHeight() - scene.getHeight()));
        var originalWidth = fx(canvas::getWidth);
        fx(() -> {
            stage.setWidth(stage.getMinWidth());
            stage.setHeight(stage.getMinHeight());
            return null;
        });
        awaitBoardWidth(originalWidth, false);
        fx(() -> {
            require(stage.getWidth() == 600 && stage.getHeight() == 490, "minimum window dimensions");
            assertOpeningSprites();
            return null;
        });
        shot(screenshots.resolve("minimum-window.png"));
        fx(() -> {
            controller.startGame(GameMode.MAGIC);
            require(scene.lookup("#manaPanel").isVisible(), "magic mode at minimum size");
            scene.getRoot().layout();
            assertOpeningSprites();
            return null;
        });
        shot(screenshots.resolve("minimum-window-elemental.png"));
        fx(() -> {
            controller.startGame(GameMode.CLASSIC);
            // Keep the existing interaction and timing scenarios at their standard test viewport.
            stage.setWidth(1280 + frameInsets.getX());
            stage.setHeight(720 + frameInsets.getY());
            return null;
        });
        awaitBoardWidth(originalWidth, true);
        System.out.println("All 32 packaged opening sprites match at normal and minimum window sizes.");
    }

    private void awaitBoardWidth(double previous, boolean growing) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (!fx(() -> growing ? canvas.getWidth() > previous : canvas.getWidth() < previous)) {
            require(System.nanoTime() < deadline, "board layout after resizing");
            Thread.sleep(8);
        }
    }

    private void assertOpeningSprites() {
        var frame = canvas.snapshot(null, null);
        session.state().position().pieces().forEach((square, piece) -> {
            int size = boardSquareSize();
            int left = 28 + square.file() * size;
            int top = 28 + (7 - square.rank()) * size;
            assertSprite(frame, piece, left, top, size);
            var pixels = frame.getPixelReader();
            int y = top + (int) (size * 0.958);
            int background = pixels.getArgb(left + size / 10, y) & 255;
            int contact = pixels.getArgb(left + size / 2, y) & 255;
            require(background - contact >= 4 && background - contact <= 65,
                    "subtle contact shadow beneath " + square.notation());
        });
    }

    private int boardSquareSize() {
        return ((int) canvas.getWidth() - 56) / 8;
    }

    private static void assertSprite(WritableImage frame, Piece piece, int left, int top, int size) {
        var reference = new Canvas(size, size);
        reference.getGraphicsContext2D().drawImage(PieceSprites.icon(piece, size).getImage(), 0, 0, size, size);
        var parameters = new SnapshotParameters();
        parameters.setFill(javafx.scene.paint.Color.TRANSPARENT);
        var expected = reference.snapshot(parameters, null).getPixelReader();
        var actual = frame.getPixelReader();
        int compared = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int pixel = expected.getArgb(x, y);
                int alpha = pixel >>> 24;
                if (alpha >= 240) {
                    int rendered = actual.getArgb(left + x, top + y);
                    // Allow the contribution of the background and rounding during compositing.
                    if (!similarColor(rendered, pixel, 255 - alpha + 2)) {
                        throw new AssertionError("Rendered sprite %s at (%d, %d): %08x instead of %08x"
                                .formatted(piece, left + x, top + y, rendered, pixel));
                    }
                    compared++;
                }
            }
        }
        require(compared >= size * size / 8, "visible sprite " + piece);
    }

    private static boolean similarColor(int actual, int expected, int tolerance) {
        return Math.abs((actual & 255) - (expected & 255)) <= tolerance
                && Math.abs((actual >>> 8 & 255) - (expected >>> 8 & 255)) <= tolerance
                && Math.abs((actual >>> 16 & 255) - (expected >>> 16 & 255)) <= tolerance;
    }

    private void verifyClassicTransitions(Path screenshots) throws Exception {
        var engine = new GameEngine();
        fx(() -> {
            loadFixture(engine.newGame());
            var before = session.state();
            drag("e2", "e5");
            require(session.state() == before, "illegal drop preserves the game");
            var returning = timeline("movement");
            require(returning != null, "illegal drop plays the return animation");
            var frame = canvas.snapshot(null, null);
            var landing = at("e5");
            assertSlide(frame, new Piece(PAWN, WHITE), landing, landing);
            assertClearSquare(frame, at("e2"));
            return null;
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (fx(() -> timeline("movement") != null)) {
            require(System.nanoTime() < deadline, "return animation completes");
            Thread.sleep(8);
        }
        fx(() -> {
            var origin = at("e2");
            assertSlide(canvas.snapshot(null, null), new Piece(PAWN, WHITE), origin, origin);
            return null;
        });
        verifyAnnotations(screenshots);
        fx(() -> {
            mouse(MouseEvent.MOUSE_PRESSED, "e2");
            mouse(MouseEvent.MOUSE_DRAGGED, "e4");
            var floating = (Canvas) board.getChildrenUnmodifiable().getLast();
            require(floating.isVisible(), "drag preview visible");
            assertSprite(floating.snapshot(null, null), new Piece(PAWN, WHITE), 0, 0, boardSquareSize());
            assertClearSquare(canvas.snapshot(null, null), at("e2"));
            mouse(MouseEvent.MOUSE_RELEASED, "e4");
            require(!floating.isVisible() && timeline("movement") != null, "drag hands off to movement");
            var frame = canvas.snapshot(null, null);
            var landing = at("e4");
            assertSlide(frame, new Piece(PAWN, WHITE), landing, landing);
            assertClearSquare(frame, at("e2"));
            return null;
        });
        awaitUnlocked();
        for (var move : List.of("d7d5", "e4d5")) {
            fx(() -> {
                click(move.substring(0, 2)); click(move.substring(2));
                require(timeline("movement") != null, "ordinary movement or capture animation");
                return null;
            });
            awaitUnlocked();
        }
        fx(() -> {
            require(scene.lookup("#materialDisplay").getAccessibleText().contains("пешка ×1, преимущество +1"),
                    "ordinary capture and material display");
            return null;
        });
        for (var right : CastlingRight.values()) {
            var otherKing = new Position.Square(4, right.color().opponent().homeRank());
            var king = new Piece(KING, right.color());
            var rook = new Piece(ROOK, right.color());
            var position = new Position(Map.of(right.kingHome(), king, right.rookHome(), rook,
                    otherKing, new Piece(KING, right.color().opponent())),
                    right.color(), Set.of(right), Optional.empty(), 0);
            fx(() -> {
                loadFixture(classicFixture(position));
                click(right.kingHome().notation()); click(right.kingDestination().notation());
                require(session.state().history().getLast().castling().orElseThrow() == right, "castling " + right);
                var movement = timeline("movement");
                movement.pause();
                movement.jumpTo(movement.getTotalDuration().divide(2));
                var frame = canvas.snapshot(null, null);
                assertSlide(frame, king, right.kingHome(), right.kingDestination());
                assertSlide(frame, rook, right.rookHome(), right.rookDestination());
                movement.play();
                return null;
            });
            awaitUnlocked();
            fx(() -> {
                var frame = canvas.snapshot(null, null);
                assertSlide(frame, king, right.kingDestination(), right.kingDestination());
                assertSlide(frame, rook, right.rookDestination(), right.rookDestination());
                assertClearSquare(frame, right.kingHome());
                assertClearSquare(frame, right.rookHome());
                return null;
            });
        }
        shot(screenshots.resolve("castling.png"));
        fx(() -> {
            var position = new Position(Map.of(at("a8"), new Piece(KING, BLACK), at("c6"), new Piece(KING, WHITE),
                    at("b6"), new Piece(QUEEN, WHITE)), BLACK, Set.of(), Optional.empty(), 0);
            loadFixture(classicFixture(position));
            require(label("status").getText().contains("Пат"), "stalemate display");
            require(button("resignGame").isDisabled(), "stalemate locks input");
            var check = new Position(Map.of(at("a8"), new Piece(KING, BLACK), at("c6"), new Piece(KING, WHITE),
                    at("a6"), new Piece(QUEEN, WHITE)), BLACK, Set.of(), Optional.empty(), 0);
            loadFixture(classicFixture(check));
            require(label("status").getText().contains("Шах!") && !button("resignGame").isDisabled(), "check display");
            loadFixture(engine.newGame());
            return null;
        });
        for (var move : List.of("f2f3", "e7e5", "g2g4", "d8h4")) {
            fx(() -> { click(move.substring(0, 2)); click(move.substring(2)); return null; });
            if (!move.equals("d8h4")) awaitUnlocked();
        }
        fx(() -> {
            require(session.state().checkedKing().orElseThrow().equals(at("e1")), "checked king");
            require(label("status").getText().contains("Мат") && button("resignGame").isDisabled(), "checkmate display");
            return null;
        });
        System.out.println("Classic drag, invalid-drop return, annotations, capture, four castlings, check, mate and stalemate passed.");
    }

    private void verifyAnnotations(Path screenshots) throws Exception {
        fx(() -> {
            int size = boardSquareSize();
            int markX = 28 + 4 * size + size / 2;
            int markY = 28 + 5 * size + size / 2;
            int arrowX = 28 + size;
            int arrowY = 28 + 4 * size + size / 2;
            var baseline = canvas.snapshot(null, null).getPixelReader();
            mouse(MouseEvent.MOUSE_PRESSED, "e3", MouseButton.SECONDARY);
            mouse(MouseEvent.MOUSE_RELEASED, "e3", MouseButton.SECONDARY);
            mouse(MouseEvent.MOUSE_PRESSED, "a4", MouseButton.SECONDARY);
            mouse(MouseEvent.MOUSE_DRAGGED, "b4", MouseButton.SECONDARY);
            mouse(MouseEvent.MOUSE_RELEASED, "b4", MouseButton.SECONDARY);
            var annotated = canvas.snapshot(null, null).getPixelReader();
            require(annotated.getArgb(markX, markY) != baseline.getArgb(markX, markY), "visible square marker");
            require(annotated.getArgb(arrowX, arrowY) != baseline.getArgb(arrowX, arrowY), "visible Pixel Arrow");
            return null;
        });
        shot(screenshots.resolve("annotations.png"));
    }

    private void legalDotsAndEnPassant() throws Exception {
        fx(() -> {
            controller.startGame(GameMode.CLASSIC);
            controller.setPreferences(Language.RU, false);
            click("e2");
            var targetsField = BoardView.class.getDeclaredField("targets");
            targetsField.setAccessible(true);
            require(((Map<?, ?>) targetsField.get(board)).isEmpty() && session.selected().equals(at("e2")),
                    "Disabling legal dots does not remove selection");
            click("e4");
            return null;
        });
        awaitUnlocked();
        for (String move : List.of("a7a6", "e4e5", "d7d5", "e5d6")) {
            fx(() -> { click(move.substring(0, 2)); click(move.substring(2)); return null; });
            awaitUnlocked();
        }
        fx(() -> {
            var state = session.state();
            require(state.history().getLast().capture().orElseThrow().square().equals(at("d5"))
                    && state.position().pieceAt(at("d5")).isEmpty(), "en passant with legal dots disabled");
            require(history().getItems().getLast().toString().contains("взятие на проходе"), "en passant history");
            controller.startGame(GameMode.MAGIC);
            click("e2");
            key(KeyCode.Q);
            var targeting = BoardView.class.getDeclaredField("magicTargets");
            targeting.setAccessible(true);
            require(((Set<?>) targeting.get(board)).contains(at("e4")), "Spell targets remain visible without ordinary dots");
            key(KeyCode.ESCAPE);
            controller.setPreferences(Language.RU, true);
            return null;
        });
    }

    private void assertSlide(WritableImage frame, Piece piece, Position.Square from, Position.Square to) {
        int size = boardSquareSize();
        int left = (int) Math.round(28 + (from.file() + to.file()) * size / 2.0);
        assertSprite(frame, piece, left, 28 + (7 - from.rank()) * size, size);
    }

    private void assertClearSquare(WritableImage frame, Position.Square square) {
        int size = boardSquareSize();
        int left = 28 + square.file() * size;
        int top = 28 + (7 - square.rank()) * size;
        var pixels = frame.getPixelReader();
        int background = pixels.getArgb(left + 4, top + 4);
        for (int y = 4; y < size - 4; y++) {
            for (int x = 4; x < size - 4; x++) {
                require(pixels.getArgb(left + x, top + y) == background, "vacated square " + square.notation());
            }
        }
    }

    private static GameState classicFixture(Position position) throws ReflectiveOperationException {
        return fixture(position, GameMode.CLASSIC);
    }

    private static GameState fixture(Position position, GameMode mode) throws ReflectiveOperationException {
        var seed = GameEngine.class.getDeclaredMethod("newGame", ReadyPosition.class, GameMode.class);
        seed.setAccessible(true);
        return (GameState) seed.invoke(new GameEngine(), ReadyPosition.start(position, mode), mode);
    }

    private void playFullGame(Path screenshots) throws Exception {
        fx(() -> {
            require(!scene.lookup("#manaPanel").isVisible(), "classic UI hides mana");
            controller.startGame(GameMode.MAGIC);
            require(scene.lookup("#whiteMana").getAccessibleText().contains("2 / 6"), "initial mana display");
            require(scene.lookup("#blackMana").getAccessibleText().contains("2 / 6"), "black initial mana display");
            key(KeyCode.Q);
            require(!session.casting(), "keyboard needs a selected piece");
            return null;
        });
        for (Turn turn : TURNS) {
            var start = fx(() -> {
                long beforeDispatch = System.nanoTime();
                int size = session.state().history().size();
                if (turn.ability() == null) {
                    if (turn.from().equals("h2")) drag(turn.from(), turn.to());
                    else { click(turn.from()); click(turn.to()); }
                } else {
                    click(turn.from());
                    if (turn.ability() == DOUBLE_JUMP) {
                        var snapshot = session.state();
                        key(KeyCode.Q);
                        key(KeyCode.Q);
                        require(!session.casting() && session.state() == snapshot, "Q toggles first-stage targeting");
                        key(KeyCode.Q);
                        key(KeyCode.ESCAPE);
                        require(!session.casting(), "cancel before first landing");
                        key(KeyCode.Q);
                        click(turn.firstLanding());
                        key(KeyCode.Q);
                        require(!session.casting() && session.firstLanding().isEmpty() && session.state() == snapshot,
                                "Q cancels the first landing without committing");
                        key(KeyCode.Q);
                        click(turn.firstLanding());
                        key(KeyCode.ESCAPE);
                        require(session.firstLanding().isEmpty() && !session.casting()
                                && session.state().history().size() == size, "cancel after first landing");
                    }
                    if (turn.ability() == FIRE_DASH) {
                        button("castAbility").fire();
                        click("h8");
                        require(label("abilityStatus").getText().contains("Недопустимая"), "invalid target feedback");
                    } else {
                        key(KeyCode.Q);
                    }
                    require(label("abilityName").getText().equals(Language.RU.ability(turn.ability())), "selected spell label");
                    require(label("abilityResources").getText().contains("После применения:"), "remaining mana preview");
                    if (turn.ability() == DOUBLE_JUMP) {
                        require(label("abilityResources").getText().contains("Мана 4 · Перезарядка 4"), "knight balance");
                    }
                    if (turn.firstLanding() != null) click(turn.firstLanding());
                    if (turn.followUp() != null) {
                        var snapshot = session.state();
                        click(turn.to());
                        require(label("abilityStatus").getText().contains("сходить слоном")
                                && button("stayAbility").isVisible(), "Ice Freeze follow-up choices");
                        key(KeyCode.Q);
                        require(!session.casting() && session.state() == snapshot, "Q cancels Ice Freeze follow-up");
                        key(KeyCode.Q);
                        click(turn.to());
                        key(KeyCode.ESCAPE);
                        require(!session.casting() && session.state() == snapshot, "Escape cancels Ice Freeze follow-up");
                        key(KeyCode.Q);
                        click(turn.to());
                    }
                }
                return new Step(size, beforeDispatch);
            });
            if (turn.ability() == DOUBLE_JUMP) shot(screenshots.resolve("double-jump.png"));
            var timing = fx(() -> {
                long now = System.nanoTime();
                if (turn.ability() != null) click(turn.finalCell());
                require(session.state().history().size() == start.historySize() + 1, "committed " + turn);
                require(button("resignGame").isDisabled(), "input lock " + turn);
                if (turn.ability() == FIRE_DASH) {
                    click("e7"); click("e5");
                    require(session.state().history().size() == start.historySize() + 1, "blocked extra input");
                    require(scene.lookup("#whiteMana").getAccessibleText().contains("0 / 6"), "paid mana display");
                    require(board.getAccessibleText().contains("e4 — перезарядка 3"), "cooldown display");
                }
                return observeTiming(turn.ability() == null ? start.dispatched() : now);
            });
            awaitUnlocked();
            if (turn.ability() != null) {
                reportTiming(turn.ability().name(), timing);
                switch (turn.ability()) {
                    case PIERCING_STRIKE -> {
                        fx(() -> {
                            require(history().getItems().getLast().toString().contains("×a3"), "visible piercing capture");
                            var material = scene.lookup("#materialDisplay").getAccessibleText();
                            require(material.contains("Чёрные — пешка ×1, преимущество +1") && !material.contains("+0"),
                                    "material and capture display");
                            return null;
                        });
                        shot(screenshots.resolve("piercing-strike.png"));
                        shot(screenshots.resolve("material.png"));
                    }
                    case ROYAL_SHIELD -> {
                        fx(() -> {
                            require(board.getAccessibleText().contains("e4 — щит: 2"), "shield duration");
                            return null;
                        });
                        shot(screenshots.resolve("royal-shield.png"));
                    }
                    case ICE_FREEZE -> {
                        fx(() -> {
                            require(board.getAccessibleText().contains("b5 — заморозка: 1"), "freeze duration");
                            return null;
                        });
                        shot(screenshots.resolve("ice-freeze.png"));
                    }
                    default -> { }
                }
            } else if (turn.from().equals("h2")) {
                reportTiming("ORDINARY_DRAG", timing);
            }
            if (turn.from().equals("c7")) {
                fx(() -> {
                    require(!board.getAccessibleText().contains("e4 — щит"), "expired shield gone");
                    require(history().getItems().getLast().toString().contains("щит истёк e4"), "shield expiry history");
                    return null;
                });
            }
        }
        fx(() -> {
            require(session.state().history().size() == TURNS.size()
                    && history().getItems().size() == (TURNS.size() + 1) / 2, "full history in paired columns");
            var before = session.state();
            button("resignGame").fire(); button("cancelAction").fire();
            require(session.state() == before, "cancel resignation");
            button("resignGame").fire(); button("confirmAction").fire();
            require(label("score").getText().equals("1–0") && button("resignGame").isDisabled(), "resigned outcome");
            require(label("status").getText().contains("Сдача партии"), "resigned text");
            return null;
        });
        Thread.sleep(500);
        shot(screenshots.resolve("resignation.png"));
        System.out.println("All six abilities, ordinary drag, target validation, effect expiry, cancellation and resignation passed.");
    }

    private void mutualDraw(Path screenshots) throws Exception {
        fx(() -> {
            stage.setWidth(826 + stage.getWidth() - scene.getWidth());
            stage.setHeight(630 + stage.getHeight() - scene.getHeight());
            return null;
        });
        long resizeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (fx(() -> Math.abs(scene.getWidth() - 826) > 1 || Math.abs(scene.getHeight() - 630) > 1)) {
            require(System.nanoTime() < resizeDeadline, "the standard viewport reaches 826 × 630");
            Thread.sleep(12);
        }
        Thread.sleep(100);
        var before = fx(() -> {
            controller.startGame(GameMode.CLASSIC);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            require(!scene.lookup("#drawOfferCard").isVisible(), "clean draw offer card");
            var initial = session.state();
            var size = chessboardBounds();
            sendDrawOffer();
            require(session.state().readyPosition() == initial.readyPosition()
                    && button("offerDraw").isDisabled(), "offer is free and cannot be duplicated");
            require(!scene.lookup("#drawOfferCard").isVisible(), "offer waits for opponent turn");
            click("e2"); click("e4");
            return size;
        });
        awaitUnlocked();
        fx(() -> {
            require(scene.lookup("#drawOfferCard").isVisible() && !button("acceptDraw").isDisabled(), "compact offer");
            require(before.equals(chessboardBounds()), "offer changed board from " + before + " to " + chessboardBounds());
            return null;
        });
        shot(screenshots.resolve("draw-offer.png"));
        fx(() -> {
            click("d7"); click("d5");
            require(!scene.lookup("#drawOfferCard").isVisible(), "ordinary reply declines");
            require(history().getItems().stream().anyMatch(text -> text.toString().contains("отклонили ничью ходом")),
                    "implicit decline history");
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            sendDrawOffer(); click("g1"); click("f3");
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            button("declineDraw").fire();
            require(!scene.lookup("#drawOfferCard").isVisible(), "explicit decline removes card");
            click("g8"); click("f6");
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            require(button("offerDraw").isDisabled() && button("offerDraw").getText().contains("Лимит"),
                    "exhausted offers are disabled and explained");
            click("a2"); click("a3");
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            sendDrawOffer(); click("a7"); click("a6");
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            require(session.state().drawOffers().remaining(WHITE) == 2, "opposing offer resets exhausted allowance");
            button("acceptDraw").fire();
            require(session.state().outcome() == Outcome.MUTUAL_AGREEMENT
                    && label("status").getText().equals("Ничья по взаимному согласию") && label("score").getText().equals("½–½"),
                    "mutual draw result");
            require(history().getItems().getLast().toString().contains("по взаимному согласию"), "mutual draw history");
            require(!scene.lookup("#drawOfferCard").isVisible(), "end removes offer card");
            require(before.equals(chessboardBounds()), "result changed board from " + before + " to " + chessboardBounds());
            require(scene.lookup("#resultOverlay").isVisible(), "game-over actions appear");
            return null;
        });
        shot(screenshots.resolve("mutual-result.png"));
        System.out.println("Mutual draw card, no board resize, automatic decline, explicit decline and acceptance passed.");
    }

    private Rectangle2D chessboardBounds() {
        var origin = canvas.localToScene(Point2D.ZERO);
        return new Rectangle2D(origin.getX(), origin.getY(), canvas.getWidth(), canvas.getHeight());
    }

    private void refinedChoicesAndDraws(Path screenshots) throws Exception {
        var thaw = frozenPawn();
        var timing = fx(() -> {
            loadFixture(thaw);
            click("e2"); key(KeyCode.Q);
            require(button("stayAbility").isVisible() && label("abilityName").getText().equals("Самооттаивание"), "thaw choices");
            key(KeyCode.ESCAPE);
            require(session.state() == thaw, "cancel thaw");
            key(KeyCode.Q);
            long dispatched = System.nanoTime();
            button("stayAbility").fire();
            require(history().getItems().getLast().toString().contains("Самооттаивание e2 · на месте"), "stationary thaw history");
            require(session.state().readyPosition().magic().effects().isEmpty(), "thaw consumes shield and own ice");
            return observeTiming(dispatched);
        });
        awaitUnlocked();
        reportTiming("SELF_THAW", timing);
        shot(screenshots.resolve("self-thaw.png"));
        var dimensions = fx(() -> new Point2D(stage.getWidth(), stage.getHeight()));
        var canvasWidth = fx(canvas::getWidth);
        fx(() -> {
            var before = shieldedBishop();
            loadFixture(before);
            click("c1"); key(KeyCode.Q); click("f4");
            click("a1");
            require(session.state() == before && session.selected().equals(at("c1")), "cannot choose another piece");
            key(KeyCode.ESCAPE);
            require(session.state() == before, "cancel staged ice");
            key(KeyCode.Q); click("f4");
            button("stayAbility").fire();
            require(history().getItems().getLast().toString().contains("Ледяная заморозка c1→f4 · на месте"), "stationary ice history");
            require(!board.getAccessibleText().contains("c1 — щит"), "casting consumed shield");
            stage.setWidth(660);
            stage.setHeight(530);
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            require(canvas.getWidth() < canvasWidth && canvas.getWidth() > 0, "board resizes during an animation");
            stage.setWidth(dimensions.getX());
            stage.setHeight(dimensions.getY());
            return null;
        });
        fx(() -> {
            loadFixture(thaw);
            click("e2"); key(KeyCode.Q); click("e4");
            require(history().getItems().getLast().toString().contains("Самооттаивание e2→e4"), "moving thaw history");
            require(timeline("movement") != null, "movement active before restart");
            controller.startGame(GameMode.CLASSIC);
            require(timeline("movement") == null && timeline("residual") == null, "restart cancels running effects");
            require(!button("resignGame").isDisabled() && button("claimDraw").isDisabled(), "fresh classic controls");
            return null;
        });
        var engine = new GameEngine();
        var classic = engine.newGame();
        var magic = engine.newGame(GameMode.MAGIC);
        List<String> cycle = List.of("g1f3", "g8f6", "f3g1", "f6g8");
        for (int i = 0; i < 17; i++) {
            var notation = cycle.get(i % cycle.size());
            var move = new Move(at(notation.substring(0, 2)), at(notation.substring(2)));
            if (i < 7) classic = engine.submit(classic, move).state();
            magic = engine.submit(magic, move).state();
        }
        var prospective = classic;
        fx(() -> {
            loadFixture(prospective);
            require(!button("claimDraw").isDisabled(), "prospective claim control");
            dialog(() -> button("claimDraw").fire(), null);
            require(session.state() == prospective, "cancel prospective claim");
            dialog(() -> button("claimDraw").fire(), ButtonType.OK.getText());
            require(session.state().outcome() == Outcome.CLAIMED_REPETITION
                    && session.state().position().equals(prospective.position()), "claim without playing intended move");
            require(history().getItems().getLast().toString().contains("Ничья по заявлению"), "claimed draw history");
            return null;
        });
        var terminal = magic;
        fx(() -> {
            loadFixture(terminal);
            require(label("status").getText().equals("Ничья — троекратное повторение")
                    && !button("claimDraw").isVisible(), "automatic magical repetition display");
            require(board.getChildrenUnmodifiable().size() == 2, "effects reuse the board and drag canvases");
            return null;
        });
        System.out.println("Self Thaw, stationary Freeze, animation restart, classic claim and automatic magical draw passed.");
    }

    private void captureEffects(Path folder) throws Exception {
        Files.createDirectories(folder);
        var engine = new GameEngine();
        var state = engine.newGame(GameMode.MAGIC);
        for (Turn turn : TURNS) {
            var current = state;
            if (turn.ability() == null) {
                state = engine.submit(current, new Move(at(turn.from()), at(turn.to()))).state();
                continue;
            }
            var actor = current.readyPosition().pieceIdAt(at(turn.from())).orElseThrow();
            var action = engine.legalAbilityActions(current, actor).stream()
                    .filter(cast -> cast.target().equals(at(turn.to()))
                            && cast.intermediate().map(Position.Square::notation).equals(Optional.ofNullable(turn.firstLanding()))
                            && cast.followUp().map(Position.Square::notation).equals(Optional.ofNullable(turn.followUp())))
                    .findFirst().orElseThrow();
            fx(() -> {
                loadFixture(current);
                click(turn.from()); key(KeyCode.Q);
                engine.abilitySelectionPrefix(current, action).ifPresent(cell -> click(cell.notation()));
                click(turn.finalCell());
                timeline("movement").pause();
                return null;
            });
            captureFrames(folder, turn.ability().name());
            state = engine.submit(current, action).state();
        }
        fx(() -> {
            loadFixture(frozenPawn());
            click("e2"); key(KeyCode.Q); click("e4");
            timeline("movement").pause();
            return null;
        });
        captureFrames(folder, SELF_THAW.name());
        fx(() -> { board.resetBoardEffects(); return null; });
    }

    private void captureFrames(Path folder, String name) throws Exception {
        for (int percent : new int[]{15, 38, 58, 82, 97}) {
            WritableImage image = fx(() -> {
                var animation = timeline("movement");
                animation.pause();
                animation.jumpTo(animation.getTotalDuration().multiply(percent / 100.0));
                return scene.snapshot(null);
            });
            writeImage(folder.resolve(name + "-" + percent + ".png"), image);
        }
    }

    private void capturePromotions(Path folder) throws Exception {
        Files.createDirectories(folder);
        for (var side : Piece.Color.values()) {
            for (var type : List.of(QUEEN, ROOK, BISHOP, KNIGHT)) {
                var source = at(side == WHITE ? "a7" : "a2");
                var destination = at(side == WHITE ? "a8" : "a1");
                var position = new Position(Map.of(at("h1"), new Piece(KING, WHITE),
                        at("h8"), new Piece(KING, BLACK), source, new Piece(PAWN, side)),
                        side, Set.of(), Optional.empty(), 0);
                fx(() -> {
                    var before = fixture(position, GameMode.MAGIC);
                    loadFixture(before);
                    click(source.notation());
                    promotion(() -> click(destination.notation()), Language.RU.piece(type), () -> { });
                    require(session.state().position().pieceAt(destination).orElseThrow().type() == type, "promoted type");
                    var identity = before.readyPosition().pieceIdAt(source).orElseThrow();
                    require(session.state().cooldown(identity) == 1, "promotion minimum from actual game state");
                    var animation = timeline("movement");
                    require(animation.getTotalDuration().toMillis() == 420, "promotion combines move and transformation");
                    animation.pause();
                    return null;
                });
                captureFrames(folder, side.name() + "-" + type.name());
            }
        }
        fx(() -> {
            var position = new Position(Map.of(at("h1"), new Piece(KING, WHITE), at("h8"), new Piece(KING, BLACK),
                    at("a2"), new Piece(PAWN, BLACK), at("b1"), new Piece(ROOK, WHITE)), BLACK, Set.of(),
                    Optional.empty(), 0);
            loadFixture(fixture(position, GameMode.CLASSIC));
            click("a2");
            promotion(() -> click("b1"), Language.RU.piece(QUEEN), () -> { });
            require(timeline("movement").getTotalDuration().toMillis() == 150, "Classic promotion retains ordinary timing");
            require(session.state().readyPosition().magic().cooldowns().isEmpty(), "Classic has no promotion cooldown");
            return null;
        });
        awaitUnlocked();
        shot(folder.resolve("classic-capture.png"));
        System.out.println("Both promotion ends and four Elemental transformations, plus Classic capture promotion, passed.");
    }

    private void captureStackedEffects(Path folder) throws Exception {
        fx(() -> {
            var engine = new GameEngine();
            var ready = engine.newGame(GameMode.MAGIC).readyPosition();
            var target = ready.pieceIdAt(at("e2")).orElseThrow();
            var magic = new MagicState(new Mana(4, 4), Map.of(target, 2), Set.of(
                    new Effect(Effect.Kind.SHIELD, WHITE, new Effect.PieceTarget(target), 0),
                    new Effect(Effect.Kind.FREEZE, BLACK, new Effect.PieceTarget(target), 0),
                    new Effect(Effect.Kind.STUN, BLACK, new Effect.PieceTarget(target), 0)));
            var seed = GameEngine.class.getDeclaredMethod("newGame", ReadyPosition.class, GameMode.class);
            seed.setAccessible(true);
            loadFixture((GameState) seed.invoke(engine, new ReadyPosition(ready.board(), ready.pieceIds(),
                    ready.enPassantPawn(), magic, 1), GameMode.MAGIC));
            var accessible = board.getAccessibleText();
            require(accessible.contains("e2 — щит: ") && accessible.contains("e2 — оглушение: ")
                    && accessible.contains("e2 — заморозка: "), "coexisting effect counters");
            return null;
        });
        shot(folder.resolve("stacked-effects.png"));
    }

    private Timeline timeline(String fieldName) throws ReflectiveOperationException {
        var field = BoardView.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return (Timeline) field.get(board);
    }

    private Timing observeTiming(long dispatched) throws ReflectiveOperationException {
        var animation = timeline("movement");
        var firstPulse = new long[]{0};
        var observed = new CompletableFuture<Double>();
        animation.currentTimeProperty().addListener((value, previous, time) -> {
            if (firstPulse[0] == 0 && time.greaterThan(javafx.util.Duration.ZERO)) {
                firstPulse[0] = System.nanoTime() - (long) (time.toMillis() * 1_000_000);
            }
        });
        animation.statusProperty().addListener((value, previous, status) -> {
            if (status == Animation.Status.STOPPED) {
                long start = firstPulse[0] == 0 ? dispatched : firstPulse[0];
                observed.complete((System.nanoTime() - start) / 1_000_000.0);
            }
        });
        return new Timing(dispatched, animation.getTotalDuration().toMillis(), observed);
    }

    private static void reportTiming(String name, Timing timing) throws Exception {
        double unlocked = (System.nanoTime() - timing.dispatched()) / 1_000_000.0;
        System.out.printf(Locale.ROOT, "%s timeline %.0f ms; observed %.1f ms; input unlocked after %.1f ms%n",
                name, timing.timeline(), timing.observed().get(2, TimeUnit.SECONDS), unlocked);
    }

    private void shieldInteractions(Path screenshots) throws Exception {
        var engine = new GameEngine();
        var board = new Position(Map.of(at("h1"), new Piece(KING, WHITE), at("h8"), new Piece(KING, BLACK),
                at("e1"), new Piece(ROOK, WHITE), at("g2"), new Piece(BISHOP, WHITE), at("e4"), new Piece(KNIGHT, BLACK)));
        var ready = ReadyPosition.start(board, GameMode.MAGIC);
        var shield = new Effect(Effect.Kind.SHIELD, BLACK, new Effect.PieceTarget(ready.pieceIdAt(at("e4")).orElseThrow()), 0);
        var position = new ReadyPosition(board, ready.pieceIds(), ready.enPassantPawn(),
                new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1);
        var seed = GameEngine.class.getDeclaredMethod("newGame", ReadyPosition.class, GameMode.class);
        seed.setAccessible(true);
        var fixture = (GameState) seed.invoke(engine, position, GameMode.MAGIC);
        fx(() -> {
            loadFixture(fixture);
            click("e1"); click("e4");
            require(session.state().position().pieceAt(at("e3")).orElseThrow().type() == ROOK, "shield recoil");
            require(history().getItems().getLast().toString().contains("оглушение e3"), "collision history");
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            require(this.board.getAccessibleText().contains("e3 — оглушение: 1")
                    && !this.board.getAccessibleText().contains("e4 — щит"), "stun duration and single-use shield");
            click("h8"); click("h7");
            return null;
        });
        awaitUnlocked();
        shot(screenshots.resolve("shield-collision.png"));
        fx(() -> {
            loadFixture(fixture);
            click("g2"); key(KeyCode.Q); click("e4");
            require(session.state().position().pieceAt(at("g2")).orElseThrow().type() == BISHOP, "stationary shield shatter");
            require(history().getItems().getLast().toString().contains("щит разрушен"), "shatter history");
            return null;
        });
        awaitUnlocked();
        fx(() -> {
            require(!this.board.getAccessibleText().contains("e4 — щит"), "shield removed");
            return null;
        });
        System.out.println("Shield collision, recoil, stun and stationary shield shatter passed.");
    }

    private void promotion(Path screenshots) throws Exception {
        fx(() -> { controller.startGame(GameMode.MAGIC); return null; });
        for (String move : List.of("a2a4", "a7a6", "a4a5", "b7b6", "a5b6", "b8c6")) {
            fx(() -> { click(move.substring(0, 2)); click(move.substring(2)); return null; });
            awaitUnlocked();
        }
        fx(() -> {
            var before = session.state();
            click("b6"); key(KeyCode.Q);
            promotion(() -> click("b8"), null, () -> { });
            require(session.state() == before && !session.casting(), "cancel Fire Dash promotion");
            key(KeyCode.Q);
            promotion(() -> click("b8"), "Конь", () -> { });
            require(session.state().position().pieceAt(at("b8")).orElseThrow().type() == KNIGHT, "Fire Dash promotion");
            return null;
        });
        awaitUnlocked();
        shot(screenshots.resolve("fire-dash-promotion.png"));
        fx(() -> {
            controller.startGame(GameMode.CLASSIC);
            require(history().getItems().isEmpty() && !scene.lookup("#manaPanel").isVisible(), "mode and history reset");
            return null;
        });
    }

    private void benchmark() throws Exception {
        fx(() -> {
            stage.setWidth(1280 + stage.getWidth() - scene.getWidth());
            stage.setHeight(720 + stage.getHeight() - scene.getHeight());
            return null;
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (fx(() -> Math.abs(scene.getWidth() - 1280) > 1 || Math.abs(scene.getHeight() - 720) > 1)) {
            require(System.nanoTime() < deadline, "benchmark viewport settles at 1280 × 720");
            Thread.sleep(12);
        }
        var engine = new GameEngine();
        var opening = engine.newGame(GameMode.MAGIC);
        var shield = opening;
        for (var turn : TURNS.subList(0, 17)) {
            var current = shield;
            Action result = turn.ability() == null ? new Move(at(turn.from()), at(turn.to()))
                    : engine.legalAbilityActions(current).stream()
                    .filter(cast -> cast.ability() == turn.ability() && cast.target().equals(at(turn.to()))
                            && current.readyPosition().pieceIdAt(at(turn.from())).orElseThrow().equals(cast.caster())
                            && cast.intermediate().map(Position.Square::notation).equals(Optional.ofNullable(turn.firstLanding())))
                    .findFirst().orElseThrow();
            shield = engine.submit(shield, result).state();
        }
        var check = opening;
        for (String move : List.of("e2e4", "d7d5", "f1b5")) {
            check = engine.submit(check, new Move(at(move.substring(0, 2)), at(move.substring(2)))).state();
        }
        var seed = GameEngine.class.getDeclaredMethod("newGame", ReadyPosition.class, GameMode.class);
        seed.setAccessible(true);
        var sparse = new Position(Map.of(at("a7"), new Piece(PAWN, WHITE), at("h1"), new Piece(KING, WHITE),
                at("h8"), new Piece(KING, BLACK)));
        var promotion = (GameState) seed.invoke(engine, ReadyPosition.start(sparse), GameMode.MAGIC);
        var middle = shield;
        for (var turn : TURNS.subList(17, 20)) {
            middle = engine.submit(middle, new Move(at(turn.from()), at(turn.to()))).state();
        }
        for (var fixture : List.of(new Fixture("opening", opening), new Fixture("middlegame", middle),
                new Fixture("shield and cooldowns", shield), new Fixture("in check", check), new Fixture("promotion", promotion))) {
            long[] highlighting = new long[SAMPLES];
            long[] action = new long[SAMPLES];
            var legal = engine.allLegalActions(fixture.state());
            var moves = legal.stream().filter(Move.class::isInstance).map(Move.class::cast).toList();
            var ordinary = moves.stream().filter(move -> move.promotion().isPresent()).findFirst()
                    .or(() -> moves.stream().findFirst()).orElse(null);
            var ability = legal.stream().filter(AbilityAction.class::isInstance).map(AbilityAction.class::cast).findFirst().orElse(null);
            require(ordinary != null || ability != null, "fixture actions");
            for (int i = -WARMUP; i < SAMPLES; i++) {
                Action choice = ability != null && (ordinary == null || i % 3 != 0) ? ability : ordinary;
                long hint = measure(fixture.state(), choice, true, false);
                long performed = measure(fixture.state(), choice, false, i % 3 == 2);
                if (i >= 0) { highlighting[i] = hint; action[i] = performed; }
            }
            System.out.println(fixture.name() + " | highlighting " + stats(highlighting) + " | action " + stats(action));
        }
    }

    private long measure(GameState state, Action action, boolean highlight, boolean rejected) throws Exception {
        var observed = new CompletableFuture<Long>();
        fx(() -> {
            loadFixture(state);
            var ability = action instanceof AbilityAction cast ? cast : null;
            String from = ability == null ? ((Move) action).from().notation()
                    : state.readyPosition().squareOf(ability.caster()).orElseThrow().notation();
            String to = ability == null ? ((Move) action).to().notation() : ability.finalSelection().notation();
            if (ability != null || !highlight) click(from);
            if (ability != null && !highlight) {
                key(KeyCode.Q);
                if (session.choosingFirstLanding()) {
                    click(ability.firstSelection().orElse(ability.target()).notation());
                }
            }
            long[] start = {System.nanoTime()};
            if (highlight) {
                if (ability == null) click(from);
                else key(KeyCode.Q);
            } else if (rejected) {
                click(from);
                require(session.state() == state, "invalid benchmark click leaves state unchanged");
            } else if (action instanceof Move move && move.promotion().isPresent()) {
                promotion(() -> click(to), "Ферзь", () -> start[0] = System.nanoTime());
                require(session.state() != state, "benchmark promotion accepted");
            } else {
                if (ability != null && session.stayAction().filter(ability::equals).isPresent()) {
                    button("stayAbility").fire();
                } else {
                    click(to);
                }
                require(session.state() != state, "benchmark action accepted");
            }
            scene.snapshot(frame -> { observed.complete(System.nanoTime() - start[0]); return null; }, null);
            return null;
        });
        return observed.get(15, TimeUnit.SECONDS);
    }

    private void loadFixture(GameState state) throws Exception {
        board.resetBoardEffects();
        var publish = GameSession.class.getDeclaredMethod("publish", GameState.class);
        publish.setAccessible(true);
        publish.invoke(session, state);
        history().getItems().clear();
        var refresh = GameController.class.getDeclaredMethod("refreshBoard", boolean.class);
        refresh.setAccessible(true);
        refresh.invoke(controller, false);
    }

    private void sendDrawOffer() {
        var before = session.state();
        var size = chessboardBounds();
        button("offerDraw").fire();
        require(session.state() == before && scene.lookup("#confirmationCard").isVisible(), "local draw confirmation");
        require(size.equals(chessboardBounds()), "draw confirmation leaves the board stationary");
        button("confirmAction").fire();
    }

    private void promotion(Runnable open, String choice, Runnable beforeConfirm) {
        var before = session.state();
        var size = chessboardBounds();
        open.run();
        var popup = Window.getWindows().stream()
                .filter(window -> window.isShowing() && window != stage)
                .filter(window -> window.getScene().lookup("#promotionChooser") != null)
                .findFirst().orElseThrow();
        require(session.state() == before && size.equals(chessboardBounds()), "promotion preview preserves the board");
        var strip = (javafx.scene.layout.HBox) popup.getScene().lookup("#promotionChooser");
        require(strip.getChildren().size() == 4, "four compact promotion choices");
        for (var node : strip.getChildren()) {
            var button = (Button) node;
            var type = Piece.Type.valueOf(button.getId().substring(8).toUpperCase(Locale.ROOT));
            var icon = (ImageView) button.getGraphic();
            require(icon.getImage() == PieceSprites.imageFor(new Piece(type, before.position().activeColor())),
                    "promotion uses the approved sprite");
        }
        if (choice == null) {
            Event.fireEvent(strip, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                    false, false, false, false));
            require(!popup.isShowing() && session.state() == before, "Escape cancels the uncommitted promotion");
        } else {
            var option = strip.getChildren().stream().map(Button.class::cast)
                    .filter(button -> choice.equals(button.getAccessibleText())).findFirst().orElseThrow();
            beforeConfirm.run();
            option.fire();
        }
    }

    private void dialog(Runnable open, String choice) {
        dialog(open, choice, () -> { });
    }

    private void dialog(Runnable open, String choice, Runnable beforeConfirm) {
        var error = new AtomicReference<RuntimeException>();
        Platform.runLater(() -> {
            var dialog = Window.getWindows().stream().filter(window -> window != stage && window.isShowing())
                    .filter(window -> window.getScene().getRoot() instanceof DialogPane).findFirst().orElseThrow();
            var pane = (DialogPane) dialog.getScene().getRoot();
            try {
                var type = pane.getButtonTypes().stream()
                        .filter(item -> choice == null ? item.getButtonData().isCancelButton() : choice.equals(item.getText()))
                        .findFirst().orElseThrow();
                beforeConfirm.run();
                ((Button) pane.lookupButton(type)).fire();
            } catch (RuntimeException | AssertionError failure) {
                error.set(new IllegalStateException("Dialog verification failed", failure));
                dialog.hide();
            }
        });
        open.run();
        if (error.get() != null) throw error.get();
    }

    private void awaitUnlocked() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (fx(() -> button("resignGame").isDisabled())) {
            require(System.nanoTime() < deadline, "animation unlock deadline");
            Thread.sleep(8);
        }
    }

    private void click(String cell) {
        mouse(MouseEvent.MOUSE_PRESSED, cell);
        mouse(MouseEvent.MOUSE_RELEASED, cell);
    }

    private void drag(String from, String to) {
        mouse(MouseEvent.MOUSE_PRESSED, from);
        mouse(MouseEvent.MOUSE_DRAGGED, to);
        mouse(MouseEvent.MOUSE_RELEASED, to);
    }

    private void mouse(EventType<MouseEvent> event, String cell) {
        mouse(event, cell, MouseButton.PRIMARY);
    }

    private void mouse(EventType<MouseEvent> event, String cell, MouseButton button) {
        var square = at(cell);
        double padding = 28;
        double size = (canvas.getWidth() - 2 * padding) / 8;
        Point2D point = canvas.localToScene(padding + (square.file() + 0.5) * size,
                padding + (7.5 - square.rank()) * size);
        boolean down = event != MouseEvent.MOUSE_RELEASED;
        Event.fireEvent(canvas, new MouseEvent(event, point.getX(), point.getY(), 0, 0, button, 1,
                false, false, false, false, down && button == MouseButton.PRIMARY, false,
                down && button == MouseButton.SECONDARY,
                false, false, event != MouseEvent.MOUSE_DRAGGED, new PickResult(canvas, point.getX(), point.getY())));
    }

    private void key(KeyCode key) {
        Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
    }

    private void shot(Path path) throws Exception {
        WritableImage image = fx(() -> scene.snapshot(null));
        writeImage(path, image);
    }

    private static void writeImage(Path path, WritableImage image) throws Exception {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        int[] pixels = new int[width * height];
        image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        var buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        buffered.setRGB(0, 0, width, height, pixels, 0, width);
        ImageIO.write(buffered, "png", path.toFile());
    }

    private Button button(String id) { return (Button) scene.lookup("#" + id); }
    private Label label(String id) { return (Label) scene.lookup("#" + id); }
    private ListView<?> history() { return (ListView<?>) scene.lookup("#history"); }

    private static String stats(long[] samples) {
        Arrays.sort(samples);
        return String.format(Locale.ROOT, "n=%d p95=%.2f ms max=%.2f ms", samples.length,
                samples[(int) Math.ceil(samples.length * 0.95) - 1] / 1_000_000.0, samples[samples.length - 1] / 1_000_000.0);
    }

    private static <T> T fx(Callable<T> work) throws Exception {
        var task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }

    private static void require(boolean condition, String step) {
        if (!condition) throw new AssertionError(step);
    }

    private record Step(int historySize, long dispatched) { }
    private record Timing(long dispatched, double timeline, CompletableFuture<Double> observed) { }
    private record Fixture(String name, GameState state) { }
}
