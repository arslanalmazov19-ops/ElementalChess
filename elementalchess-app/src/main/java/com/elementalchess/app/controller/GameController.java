package com.elementalchess.app.controller;

import com.elementalchess.app.Language;
import com.elementalchess.app.session.GameSession;
import com.elementalchess.app.view.BoardView;
import com.elementalchess.app.view.MagicVisuals;
import com.elementalchess.app.view.ManaMeter;
import com.elementalchess.app.view.MaterialDisplay;
import com.elementalchess.app.view.PieceSprites;
import com.elementalchess.engine.api.AbilityStatus;
import com.elementalchess.engine.api.GameEngine.MoveOption;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position.Square;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class GameController {
    private static final PseudoClass CHECK = PseudoClass.getPseudoClass("check");
    private static final PseudoClass DRAW = PseudoClass.getPseudoClass("draw");
    private static final PseudoClass MATE = PseudoClass.getPseudoClass("mate");

    private final GameSession session = new GameSession();
    private Language language = Language.RU;
    private final List<HistoryText> historyText = new ArrayList<>();
    private FadeTransition statusFade;
    private String feedback = "";

    @FXML
    private BoardView board;
    @FXML
    private Label status;
    @FXML
    private Label score;
    @FXML
    private VBox statusPanel;
    @FXML
    private ListView<String> history;
    @FXML private HBox manaPanel;
    @FXML private HBox blackManaPanel;
    @FXML private ManaMeter whiteMana;
    @FXML private ManaMeter blackMana;
    @FXML private VBox abilityPanel;
    @FXML private VBox abilityDetails;
    @FXML private Label abilityHint;
    @FXML private Label abilityPiece;
    @FXML private Label abilityName;
    @FXML private Label abilityDescription;
    @FXML private Label abilityResources;
    @FXML private Label abilityStatus;
    @FXML private Canvas abilityGlyph;
    @FXML private Button castAbility;
    @FXML private Button stayAbility;
    @FXML private Button claimDraw;
    @FXML private Button offerDraw;
    @FXML private Node drawOfferControl;
    @FXML private VBox drawOfferCard;
    @FXML private Label drawOfferText;
    @FXML private Button acceptDraw;
    @FXML private Button declineDraw;
    @FXML private MaterialDisplay materialDisplay;
    private final Tooltip drawOfferHelp = new Tooltip();
    @FXML private Button resignGame;
    private boolean showLegalDots = true;
    @FXML private Label historyHeading;
    @FXML private Label historyEmpty;
    @FXML private Button newGame;
    @FXML private StackPane gameRoot;
    @FXML private StackPane abilityColumn;
    @FXML private ScrollPane abilityScroll;
    @FXML private HBox whiteBar;
    @FXML private HBox blackBar;
    @FXML private Label whitePlayer;
    @FXML private Label blackPlayer;
    @FXML private Label elementName;
    @FXML private HBox historyColumns;
    @FXML private MaterialDisplay blackMaterial;
    @FXML private VBox confirmationCard;
    @FXML private Label confirmationTitle;
    @FXML private Label confirmationText;
    @FXML private Button confirmAction;
    @FXML private Button cancelAction;
    @FXML private StackPane resultOverlay;
    @FXML private Label resultTitle;
    @FXML private Label resultReason;
    @FXML private Button resultMenu;
    @FXML private Button resultSettings;
    @FXML private Button resultArchive;
    private Runnable pendingConfirmation;
    private Popup promotionPopup;
    private Runnable menu = () -> { };
    private Runnable settings = () -> { };
    private BiConsumer<UUID, GameState> archive;
    private UUID matchId;
    private boolean savedToArchive;

    @FXML
    private void initialize() {
        materialDisplay.setPlayer(Color.WHITE);
        blackMaterial.setPlayer(Color.BLACK);
        materialDisplay.widthProperty().bind(whiteBar.widthProperty().map(width ->
                Math.clamp(width.doubleValue() - 152, 45, 110)));
        blackMaterial.widthProperty().bind(blackBar.widthProperty().map(width ->
                Math.clamp(width.doubleValue() - 152, 45, 110)));
        whitePlayer.setMinWidth(Region.USE_PREF_SIZE);
        blackPlayer.setMinWidth(Region.USE_PREF_SIZE);
        abilityScroll.maxHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> Math.min(abilityColumn.getHeight(), abilityDetails.isManaged() ? 370 : 50),
                abilityColumn.heightProperty(), abilityDetails.managedProperty()));
        gameRoot.widthProperty().addListener((observable, before, after) -> layoutResult());
        gameRoot.heightProperty().addListener((observable, before, after) -> layoutResult());
        abilityScroll.setPrefViewportHeight(320);
        Tooltip.install(drawOfferControl, drawOfferHelp);
        board.setMoveHandlers(this::selectSquare, this::beginDrag, this::drop);
        EventHandler<KeyEvent> keyboard = this::handleKey;
        board.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (oldScene != null) oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyboard);
            if (newScene != null) newScene.addEventFilter(KeyEvent.KEY_PRESSED, keyboard);
        });
        history.setCellFactory(list -> new ListCell<>() {
            {
                setWrapText(true);
                prefWidthProperty().bind(list.widthProperty().subtract(28));
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                String[] columns = item.split("\t", -1);
                if (columns.length == 3) {
                    setText(null);
                    setGraphic(historyRow(columns[0], columns[1], columns[2]));
                } else {
                    setGraphic(null);
                    setText(item);
                }
            }
        });
        setPreferences(Language.RU, true);
        visible(resultArchive, false);
    }

    private void layoutResult() {
        resultOverlay.resizeRelocate(0, 0, gameRoot.getWidth(), gameRoot.getHeight());
    }

    private static HBox historyRow(String number, String white, String black) {
        var index = new Label(number);
        index.setMinWidth(21);
        var first = new Label(white);
        var second = new Label(black);
        for (var label : List.of(first, second)) {
            label.setMinWidth(0);
            label.setPrefWidth(0);
            label.setMaxWidth(Double.MAX_VALUE);
            label.setWrapText(true);
            HBox.setHgrow(label, Priority.ALWAYS);
        }
        var row = new HBox(5, index, first, second);
        first.prefWidthProperty().bind(row.widthProperty().subtract(31).divide(2));
        second.prefWidthProperty().bind(first.prefWidthProperty());
        return row;
    }

    public void setPreferences(Language language, boolean dots) {
        this.language = language;
        showLegalDots = dots;
        historyHeading.setText(language.text("История ходов", "Move History"));
        historyEmpty.setText(language.text("Ходов пока нет", "No moves yet"));
        history.setAccessibleText(historyHeading.getText());
        newGame.setText(language.text("Новая партия", "New Game"));
        labelArchiveButton();
        resultMenu.setText(language.text("Главное меню", "Main Menu"));
        resultSettings.setText(language.text("Настройки", "Settings"));
        cancelAction.setText(language.text("Отмена", "Cancel"));
        whitePlayer.setText(language.side(Color.WHITE));
        blackPlayer.setText(language.side(Color.BLACK));
        historyColumns.getChildren().setAll(historyRow("#", language.side(Color.WHITE), language.side(Color.BLACK)));
        HBox.setHgrow(historyColumns.getChildren().getFirst(), Priority.ALWAYS);
        resignGame.setText(language.text("Сдаться", "Resign"));
        claimDraw.setText(language.text("Заявить ничью", "Claim Draw"));
        stayAbility.setText(language.text("Применить без хода", "Cast without moving"));
        acceptDraw.setText(language.text("Принять", "Accept"));
        declineDraw.setText(language.text("Отказ", "Decline"));
        materialDisplay.setLanguage(language);
        blackMaterial.setLanguage(language);
        whiteMana.setLanguage(language);
        blackMana.setLanguage(language);
        board.setLanguage(language);
        history.getItems().clear();
        historyText.forEach(item -> appendHistoryRow(language == Language.EN ? item.en() : item.ru()));
        refreshBoard(false);
    }

    private void addHistory(Function<Language, String> text) {
        var entry = new HistoryText(text.apply(Language.RU), text.apply(Language.EN));
        historyText.add(entry);
        appendHistoryRow(language == Language.EN ? entry.en() : entry.ru());
    }

    private void appendHistoryRow(String item) {
        var items = history.getItems();
        int separator = item.indexOf(' ');
        if (separator <= 1 || !Character.isDigit(item.charAt(0))
                || (item.charAt(separator - 1) != '.' && item.charAt(separator - 1) != '…')) {
            items.add(item);
            return;
        }
        String number = item.substring(0, separator - 1);
        String move = item.substring(separator + 1);
        if (item.charAt(separator - 1) == '.') {
            items.add(number + "\t" + move + "\t");
            return;
        }
        String preceding = items.isEmpty() ? "" : items.getLast();
        if (preceding.startsWith(number + "\t") && preceding.endsWith("\t")) {
            items.set(items.size() - 1, preceding + move);
        } else {
            items.add(number + "\t\t" + move);
        }
    }

    private record HistoryText(String ru, String en) { }

    @FXML
    private void restart() {
        if (session.state().outcome() != Outcome.ONGOING) startGame(session.state().mode());
    }

    public void setNavigation(Runnable menu, Runnable settings) {
        this.menu = menu;
        this.settings = settings;
    }

    public void setArchiveAction(BiConsumer<UUID, GameState> archive) {
        this.archive = archive;
        visible(resultArchive, true);
    }

    @FXML private void archiveMatch() {
        if (archive != null && !savedToArchive && session.state().outcome() != Outcome.ONGOING) {
            archive.accept(matchId, session.state());
        }
    }

    public void markArchived(UUID savedMatch) {
        if (savedMatch.equals(matchId)) {
            savedToArchive = true;
            resultArchive.setDisable(true);
            labelArchiveButton();
        }
    }

    private void labelArchiveButton() {
        resultArchive.setText(savedToArchive ? language.text("Сохранено в архиве", "Saved to Archive")
                : language.text("Сохранить в архив", "Save to Archive"));
    }

    @FXML private void goToMenu() { menu.run(); }
    @FXML private void goToSettings() { settings.run(); }

    @FXML private void cancelAction() {
        pendingConfirmation = null;
        confirmationCard.setVisible(false);
    }

    @FXML private void confirmAction() {
        var action = pendingConfirmation;
        cancelAction();
        if (action != null) action.run();
    }

    private void confirm(String heading, String description, String accept, Runnable action) {
        var before = session.state();
        confirmationTitle.setText(heading);
        confirmationText.setText(description);
        confirmAction.setText(accept);
        pendingConfirmation = () -> {
            if (session.state() == before && session.canInteract()) action.run();
        };
        confirmationCard.setVisible(true);
        cancelAction.requestFocus();
    }

    public void startGame(GameMode mode) {
        closePromotion();
        cancelAction();
        board.resetBoardEffects();
        session.restart(mode);
        matchId = UUID.randomUUID();
        savedToArchive = false;
        resultArchive.setDisable(false);
        labelArchiveButton();
        feedback = "";
        resetStatusFade();
        historyText.clear();
        history.getItems().clear();
        refreshBoard(false);
    }

    public void setTheme(com.elementalchess.app.view.VisualAssets.Theme theme) {
        board.setTheme(theme);
    }

    public void dispose() {
        closePromotion();
        cancelAction();
        board.resetBoardEffects();
        resetStatusFade();
    }

    @FXML
    private void resign() {
        if (!session.canInteract()) return;
        confirm(language.text("Сдаться?", "Resign this match?"),
                language.text("Победа будет присуждена сопернику.", "The opponent wins."),
                language.text("Сдаться", "Resign"), () -> {
            session.resign();
            feedback = "";
            var state = session.state();
            addHistory(locale -> locale.text("Сдача партии · ", "Resignation · ") + resultScore(state));
            refreshBoard();
            Platform.runLater(() -> {
                if (session.state() == state) {
                    history.scrollTo(history.getItems().size() - 1);
                }
            });
            animateStatus();
        });
    }

    public boolean confirmDiscard(String title) {
        if (!unfinished()) {
            return true;
        }
        ButtonType confirm = new ButtonType(language.text("Подтвердить", "Confirm"), ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(language.text("Отмена", "Cancel"), ButtonData.CANCEL_CLOSE);
        var dialog = new Alert(Alert.AlertType.CONFIRMATION, language.text("Текущая партия будет завершена.", "This ends the current match."), confirm, cancel);
        dialog.setTitle("ElementalChess");
        dialog.setHeaderText(title);
        style(dialog);
        return dialog.showAndWait().filter(confirm::equals).isPresent();
    }

    private boolean unfinished() {
        return session.state().outcome() == Outcome.ONGOING && !session.state().history().isEmpty();
    }

    private void handleKey(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE) {
            if (promotionPopup != null) {
                promotionPopup.hide();
                event.consume();
                return;
            }
            if (pendingConfirmation != null) {
                cancelAction();
                event.consume();
                return;
            }
            session.cancelAbility();
            feedback = "";
            board.clearAnnotations();
            refreshBoard();
            event.consume();
        } else if (event.getCode() == KeyCode.Q && !event.isAltDown() && !event.isShiftDown()
                && !event.isControlDown() && !event.isMetaDown() && session.canInteract()
                && session.state().mode() == GameMode.MAGIC && promotionPopup == null) {
            toggleAbility();
            event.consume();
        }
    }

    @FXML
    private void toggleAbility() {
        if (!session.canInteract()) {
            return;
        }
        if (!session.cancelAbility()) {
            session.beginAbility();
        }
        feedback = "";
        refreshBoard();
    }

    @FXML
    private void castWithoutMoving() {
        if (session.canInteract()) {
            session.stayAction().ifPresent(this::play);
        }
    }

    @FXML
    private void claimDraw() {
        Optional<Move> intended = Optional.empty();
        if (!session.canClaimCurrentDraw()) {
            var choices = new LinkedHashMap<String, Move>();
            for (var move : session.prospectiveDrawMoves()) {
                String label = move.from().notation() + "–" + move.to().notation()
                        + move.promotion().map(type -> "=" + pieceName(type)).orElse("");
                choices.put(label, move);
            }
            if (choices.isEmpty()) {
                return;
            }
            var dialog = new ChoiceDialog<>(choices.keySet().iterator().next(), choices.keySet());
            dialog.setTitle(language.text("Заявить ничью", "Claim Draw"));
            dialog.setHeaderText(language.text("Выберите ход, который повторил бы позицию в третий раз", "Choose a move that would repeat the position for the third time"));
            dialog.setContentText(language.text("Ход не будет сделан.", "The move will remain unplayed."));
            style(dialog);
            ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK))
                    .setText(language.text("Заявить", "Claim"));
            ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL))
                    .setText(language.text("Отмена", "Cancel"));
            intended = dialog.showAndWait().map(choices::get);
            if (intended.isEmpty()) {
                return;
            }
        }
        if (session.claimDraw(intended)) {
            feedback = "";
            String moveText = intended.map(move -> " (" + move.from().notation() + "–" + move.to().notation() + ")")
                    .orElse("");
            addHistory(locale -> locale.text("Ничья по заявлению", "Draw claim") + moveText + " · ½–½");
            history.scrollTo(history.getItems().size() - 1);
            refreshBoard();
            animateStatus();
        }
    }

    @FXML
    private void offerDraw() {
        if (!session.canOfferDraw()) return;
        confirm(language.text("Предложить ничью?", "Offer a draw?"),
                language.text("Соперник получит предложение в свой ход.", "The opponent receives the offer on their turn."),
                language.text("Предложить", "Offer"), () -> {
                    var before = session.state();
                    session.offerDraw();
                    if (session.state() != before) {
                        appendDrawEvents(before, session.state());
                        refreshControls(false);
                    }
                });
    }

    @FXML
    private void acceptDraw() {
        answerDraw(true);
    }

    @FXML
    private void declineDraw() {
        answerDraw(false);
    }

    private void answerDraw(boolean accept) {
        var before = session.state();
        session.answerDraw(accept);
        if (session.state() != before) {
            appendDrawEvents(before, session.state());
            refreshBoard(false);
            if (session.state().outcome() == Outcome.MUTUAL_AGREEMENT) {
                animateStatus();
            }
        }
    }

    private void appendDrawEvents(GameState before, GameState after) {
        var events = after.drawOffers().events();
        int first = before.drawOffers().events().size();
        if (first == events.size()) return;
        for (int index = first; index < events.size(); index++) {
            var event = events.get(index);
            addHistory(locale -> switch (event.kind()) {
                case OFFERED -> locale.side(event.sender()) + locale.text(" предложили ничью", " offered a draw");
                case DECLINED -> locale.side(event.sender().opponent()) + locale.text(" отклонили ничью", " declined the draw");
                case DECLINED_BY_MOVE -> locale.side(event.sender().opponent())
                        + locale.text(" отклонили ничью ходом", " declined the draw by playing");
                case ACCEPTED -> locale.text("Ничья по взаимному согласию", "Draw by agreement") + " · ½–½";
            });
        }
        if (!history.getItems().isEmpty()) {
            history.scrollTo(history.getItems().size() - 1);
        }
    }

    private void selectSquare(Square square) {
        if (!session.canInteract() || promotionPopup != null) {
            return;
        }
        if (session.casting()) {
            boolean valid = session.abilityTargets().contains(square);
            var actions = session.chooseAbilityTarget(square);
            feedback = valid ? "" : language.text("Недопустимая цель. Выберите другую клетку или нажмите Esc.", "Illegal target. Choose another square or press Esc.");
            if (actions.isEmpty()) {
                refreshBoard();
            } else {
                playOrPromote(actions);
            }
            return;
        }
        feedback = "";
        List<Move> options = movesTo(square);
        if (options.isEmpty()) {
            session.select(square);
            refreshBoard();
        } else {
            playOrPromote(options);
        }
    }

    private boolean beginDrag(Square from) {
        if (promotionPopup != null || !session.selectForDrag(from)) {
            return false;
        }
        refreshBoard();
        return true;
    }

    private void drop(Square from, Square to) {
        List<Move> options = from.equals(session.selected()) ? movesTo(to) : List.of();
        if (options.isEmpty()) {
            board.returnHeldPiece();
        } else {
            playOrPromote(options);
        }
    }

    private List<Move> movesTo(Square target) {
        return session.selectedMoves().stream()
                .map(MoveOption::move)
                .filter(move -> move.to().equals(target))
                .toList();
    }

    private void playOrPromote(List<? extends Action> options) {
        if (options.size() == 1) {
            play(options.getFirst());
        } else {
            choosePromotion(options);
        }
    }

    private void choosePromotion(List<? extends Action> actions) {
        var before = session.state();
        var side = before.position().activeColor();
        Square destination = switch (actions.getFirst()) {
            case Move move -> move.to();
            case AbilityAction cast -> cast.target();
        };
        var cell = board.squareOnScreen(destination);
        var footprint = board.boardOnScreen();
        if (cell == null || footprint == null) {
            session.cancelAbility();
            board.returnHeldPiece();
            refreshBoard();
            return;
        }

        var popup = new Popup();
        promotionPopup = popup;
        popup.setAutoFix(true);
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        var strip = new HBox(3);
        strip.setId("promotionChooser");
        strip.getStyleClass().add("promotion-chooser");
        strip.getStylesheets().setAll(GameController.class.getResource("/com/elementalchess/app/v4.css").toExternalForm());
        double buttonSize = Math.max(33, cell.getWidth() * 0.86);
        for (Action action : actions) {
            Type promotion = switch (action) {
                case Move move -> move.promotion().orElseThrow();
                case AbilityAction cast -> cast.promotion().orElseThrow();
            };
            var option = new Button();
            option.setId("promote-" + promotion.name().toLowerCase(java.util.Locale.ROOT));
            option.setAccessibleText(pieceName(promotion));
            option.setTooltip(new Tooltip(pieceName(promotion)));
            option.setGraphic(PieceSprites.icon(new Piece(promotion, side), buttonSize - 6));
            option.setMinSize(buttonSize, buttonSize);
            option.setPrefSize(buttonSize, buttonSize);
            option.setOnAction(event -> {
                closePromotion();
                if (session.state() == before && session.canInteract()) play(action);
            });
            strip.getChildren().add(option);
        }
        strip.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                popup.hide();
                event.consume();
                return;
            }
            if (event.getCode() != KeyCode.LEFT && event.getCode() != KeyCode.RIGHT) return;
            var children = strip.getChildren();
            for (int index = 0; index < children.size(); index++) {
                if (children.get(index).isFocused()) {
                    int step = event.getCode() == KeyCode.RIGHT ? 1 : -1;
                    children.get(Math.floorMod(index + step, children.size())).requestFocus();
                    event.consume();
                    break;
                }
            }
        });
        popup.getContent().add(strip);
        popup.setOnHidden(event -> {
            if (promotionPopup != popup) return;
            promotionPopup = null;
            session.cancelAbility();
            feedback = "";
            board.returnHeldPiece();
            refreshBoard();
        });
        double width = buttonSize * actions.size() + (actions.size() - 1) * 3 + 10;
        double x = Math.clamp(cell.getCenterX() - width / 2, footprint.getMinX(),
                Math.max(footprint.getMinX(), footprint.getMaxX() - width));
        double y = side == Color.WHITE ? cell.getMaxY() + 2 : cell.getMinY() - buttonSize - 12;
        popup.show(board, x, Math.clamp(y, footprint.getMinY(),
                Math.max(footprint.getMinY(), footprint.getMaxY() - buttonSize - 10)));
        strip.getChildren().getFirst().requestFocus();
    }

    private void closePromotion() {
        var popup = promotionPopup;
        promotionPopup = null;
        if (popup != null) popup.hide();
    }

    private void style(Dialog<?> dialog) {
        dialog.initOwner(board.getScene().getWindow());
        var pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(board.getScene().getRoot().getStylesheets());
        pane.getStyleClass().add("game-dialog");
    }

    private void play(Action action) {
        cancelAction();
        var before = session.state();
        var result = session.submitAnimated(action);
        if (!result.accepted()) {
            board.returnHeldPiece();
            feedback = language.text("Действие отклонено. Выберите другую клетку.", "Action rejected. Choose another square.");
            refreshBoard();
            return;
        }
        feedback = "";
        var moves = result.state().history();
        MoveRecord played = moves.getLast();
        board.clearAnnotations();
        appendDrawEvents(before, result.state());
        addHistory(locale -> formatMove(played, result.state(), locale));
        history.scrollTo(history.getItems().size() - 1);
        refreshBoard();
        board.animateAction(before, result.state(), played, () -> {
            if (session.state() == result.state()) {
                session.animationFinished();
                refreshControls(true);
            }
        });
        if (result.state().checkedKing().isPresent()) {
            board.pulseCheck();
        }
        if (result.state().outcome() != Outcome.ONGOING || result.state().checkedKing().isPresent()) {
            animateStatus();
        } else {
            resetStatusFade();
        }
    }

    private void refreshBoard() {
        refreshBoard(true);
    }

    private void refreshBoard(boolean animateMana) {
        var state = session.state();
        materialDisplay.show(state);
        blackMaterial.show(state);
        Map<Square, Boolean> targets = new LinkedHashMap<>();
        if (showLegalDots) {
            for (MoveOption option : session.selectedMoves()) {
                targets.put(option.move().to(), option.capture());
            }
        }
        board.show(state, session.selected(), targets, session.targetingAbility(),
                session.abilityTargets(), session.firstLanding().orElse(null));
        refreshControls(animateMana);
    }

    private void refreshControls(boolean animateMana) {
        var state = session.state();
        boolean magic = state.mode() == GameMode.MAGIC;
        visible(abilityColumn, magic);
        visible(manaPanel, magic);
        visible(blackManaPanel, magic);
        visible(abilityPanel, magic);
        boolean claimAvailable = !magic && (session.canClaimCurrentDraw() || !session.prospectiveDrawMoves().isEmpty());
        claimDraw.setVisible(claimAvailable);
        claimDraw.setDisable(!claimAvailable);
        whiteBar.pseudoClassStateChanged(PseudoClass.getPseudoClass("active"), state.position().activeColor() == Color.WHITE);
        blackBar.pseudoClassStateChanged(PseudoClass.getPseudoClass("active"), state.position().activeColor() == Color.BLACK);
        resignGame.setDisable(!session.canInteract());
        refreshDrawOffer(state);
        if (magic) {
            Color active = state.position().activeColor();
            whiteMana.show(language.side(Color.WHITE), state.mana(Color.WHITE), active == Color.WHITE, animateMana);
            blackMana.show(language.side(Color.BLACK), state.mana(Color.BLACK), active == Color.BLACK, animateMana);
            refreshAbilityPanel();
        }
        Outcome outcome = state.outcome();
        boolean finished = outcome != Outcome.ONGOING;
        var winner = state.winner();
        statusPanel.pseudoClassStateChanged(CHECK, !finished && state.checkedKing().isPresent());
        statusPanel.pseudoClassStateChanged(DRAW, finished && winner.isEmpty());
        statusPanel.pseudoClassStateChanged(MATE, winner.isPresent());
        status.setText(switch (outcome) {
            case ONGOING -> language.text("Ходят ", "To move: ") + sideName(state.position().activeColor())
                    + (state.checkedKing().isPresent() ? language.text("\nШах!", "\nCheck!") : "");
            case CHECKMATE -> language.text("Мат. Победили ", "Checkmate. Winner: ") + sideName(winner.orElseThrow());
            case RESIGNATION -> language.text("Сдача партии. Победили ", "Resignation. Winner: ") + sideName(winner.orElseThrow());
            case STALEMATE -> language.text("Пат — ничья", "Draw — Stalemate");
            case BARE_KINGS -> language.text("Ничья · два короля", "Draw — Bare Kings");
            case REPETITION -> language.text("Ничья · пятикратное повторение", "Draw — Fivefold Repetition");
            case THREEFOLD_REPETITION -> language.text("Ничья — троекратное повторение", "Draw — Threefold Repetition");
            case CLAIMED_REPETITION -> language.text("Ничья по заявлению · троекратное повторение", "Draw claim — Threefold Repetition");
            case MUTUAL_AGREEMENT -> language.text("Ничья по взаимному согласию", "Draw — Mutual Agreement");
            case QUIET_LIMIT -> language.text("Ничья · 150 полуходов", "Draw — 150 Half-Moves");
        });
        score.setText(finished ? resultScore(state) : "");
        visible(score, finished);
        resultOverlay.setVisible(finished && !session.animationInProgress());
        if (finished) {
            resultTitle.setText(winner.map(color -> color == Color.WHITE
                    ? language.text("Победили белые", "White wins") : language.text("Победили чёрные", "Black wins"))
                    .orElse(language.text("Ничья", "Draw")));
            resultReason.setText(switch (outcome) {
                case CHECKMATE -> language.text("Мат", "Checkmate");
                case RESIGNATION -> language.text("Сдача партии", "Resignation");
                default -> status.getText();
            });
        }
    }

    private void refreshDrawOffer(GameState state) {
        var active = state.position().activeColor();
        var pending = state.drawOffers().pending();
        int remaining = state.drawOffers().remaining(active);
        offerDraw.setDisable(!session.canOfferDraw());
        boolean blocked = remaining == 0 && state.outcome() == Outcome.ONGOING;
        offerDraw.setText(blocked ? language.text("Лимит", "Limit")
                : pending.filter(active::equals).isPresent() ? language.text("Отправлено", "Pending")
                : language.text("Ничья", "Draw"));
        offerDraw.setAccessibleText(language.text("Предложить ничью", "Offer Draw"));
        drawOfferHelp.setText(pending.isPresent() ? language.text("Предложение ничьей уже отправлено", "A draw offer is pending")
                : blocked ? language.text("Лимит восстановится, если соперник предложит ничью", "An opposing offer restores your allowance") : language.text("Осталось предложений: ", "Offers remaining: ") + remaining);
        offerDraw.setAccessibleHelp(drawOfferHelp.getText());
        boolean offeredToActive = pending.filter(side -> side != active).isPresent();
        drawOfferCard.setVisible(offeredToActive);
        acceptDraw.setDisable(!session.canAnswerDraw());
        declineDraw.setDisable(!session.canAnswerDraw());
        if (offeredToActive) {
            drawOfferText.setText(sideName(pending.orElseThrow()) + language.text(" предложили ничью", " offered a draw"));
        }
    }

    private void refreshAbilityPanel() {
        var status = session.abilityStatus();
        visible(stayAbility, session.stayAction().isPresent());
        stayAbility.setDisable(!session.canInteract());
        visible(abilityHint, status.isEmpty());
        visible(abilityDetails, status.isPresent());
        if (status.isEmpty()) {
            abilityHint.setText(session.state().outcome() == Outcome.ONGOING ? language.text("Выберите свою фигуру", "Select one of your pieces") : language.text("Партия завершена", "Match finished"));
            return;
        }
        var selected = status.orElseThrow();
        var ability = selected.ability();
        abilityPiece.setText(pieceName(ability.pieceType()));
        elementName.setText(switch (ability.pieceType()) {
            case KING -> language.text("Свет", "Light");
            case QUEEN -> language.text("Молния", "Lightning");
            case ROOK -> language.text("Эфир", "Ether");
            case BISHOP -> language.text("Лёд", "Ice");
            case KNIGHT -> language.text("Воздух", "Air");
            case PAWN -> language.text("Огонь", "Fire");
        });
        abilityName.setText(language.ability(ability));
        abilityName.setTextFill(MagicVisuals.color(ability));
        MagicVisuals.drawSymbol(abilityGlyph, ability, session.state().position().activeColor());
        abilityDescription.setText(MagicVisuals.description(ability, language));
        int balance = session.state().mana(session.state().position().activeColor());
        String preview = selected.available() ? language.text("\nПосле применения: ", "\nAfter casting: ") + (balance - ability.manaCost()) : "";
        String cooldown = selected.remainingCooldown() > 0
                ? selected.remainingCooldown() + " / " + ability.cooldown() : Integer.toString(ability.cooldown());
        abilityResources.setText(language.text("Мана ", "Mana ") + ability.manaCost() + language.text(" · Перезарядка ", " · Cooldown ") + cooldown + preview);
        abilityResources.setAccessibleText(language.text("Стоимость маны ", "Mana cost ") + ability.manaCost()
                + language.text(". Перезарядка ", ". Cooldown ") + ability.cooldown() + language.text(" ходов. Осталось ", " turns. Remaining ") + selected.remainingCooldown() + preview);
        if (!feedback.isEmpty()) {
            abilityStatus.setText(feedback);
        } else if (session.casting()) {
            if (ability == Ability.ICE_FREEZE) {
                abilityStatus.setText(session.firstLanding().map(square -> language.text("Цель ", "Target ") + square.notation()
                        + (session.stayAction().isPresent() ? language.text(". Можно остаться или сходить слоном.", ". Stay or move with the bishop.")
                                : language.text(". Выберите ход этим слоном.", ". Choose a move for this bishop."))).orElse(language.text("Выберите цель для ледяного снаряда", "Select a target for Ice Freeze")));
            } else if (ability == Ability.SELF_THAW) {
                abilityStatus.setText(language.text("Выберите клетку для хода пешки или останьтесь на месте.", "Choose a square for the pawn or stay in place."));
            } else {
                abilityStatus.setText(session.choosingFirstLanding() ? language.text("Выберите первую посадку", "Choose the first landing")
                        : session.firstLanding().isPresent() ? language.text("Первая посадка ", "First landing ") + session.firstLanding().orElseThrow().notation()
                                + language.text(". Выберите вторую.", ". Choose the second.") : language.text("Выберите цель на доске", "Choose a target on the board"));
            }
        } else {
            abilityStatus.setText(selected.available() ? language.text("Доступна", "Ready") : String.join(" · ",
                    selected.reasons().stream().map(this::abilityReason).toList()));
        }
        castAbility.setText(session.casting() ? language.text("Отменить · Esc", "Cancel · Esc") : language.text("Применить · Q", "Cast Ability · Q"));
        castAbility.setDisable(!session.canInteract() || (!selected.available() && !session.casting()));
    }

    private void animateStatus() {
        resetStatusFade();
        statusFade = new FadeTransition(Duration.millis(460), statusPanel);
        statusFade.setFromValue(0.62);
        statusFade.setToValue(1);
        statusFade.play();
    }

    private void resetStatusFade() {
        if (statusFade != null) {
            statusFade.stop();
            statusFade = null;
        }
        statusPanel.setOpacity(1);
    }

    static String formatMove(MoveRecord record, GameState state) {
        return formatMove(record, state, Language.RU);
    }

    static String formatMove(MoveRecord record, GameState state, Language language) {
        int number = (state.history().size() + 1) / 2;
        String prefix = number + (record.piece().color() == Color.WHITE ? ". " : "… ");
        String separator = record.capture().isPresent() ? "×" : "–";
        String body;
        if (record.castling().isPresent()) {
            int file = record.castling().orElseThrow().kingDestination().file();
            body = file == 6 ? "0–0" : "0–0–0";
        } else {
            body = switch (record.action()) {
                case Move move -> move.from().notation() + separator + move.to().notation();
                case AbilityAction cast -> formatCast(record, cast, language);
            };
        }
        String impact = record.impact().map(event -> switch (event.kind()) {
            case SHIELD_BROKEN -> language.text(" · щит разрушен", " · shield shattered");
            case COLLISION -> language.text(" · щит поглотил удар и исчез · оглушение ", " · shield absorbed the strike and shattered · stun ")
                    + record.movement().map(Move::to).orElse(record.origin()).notation();
        }).orElse("");
        String promotion = record.movement().flatMap(Move::promotion).map(type -> "=" + switch (type) {
            case QUEEN -> language.text("Ф", "Q");
            case ROOK -> language.text("Л", "R");
            case BISHOP -> language.text("С", "B");
            case KNIGHT -> language.text("Кн", "N");
            default -> throw new IllegalArgumentException("Invalid promotion: " + type);
        }).orElse("");
        String expiration = record.expiredShields().isEmpty() ? "" : language.text(" · щит истёк ", " · shield expired ")
                + String.join(", ", record.expiredShields().stream().map(Square::notation).toList());
        String passant = record.capture().filter(capture -> record.movement()
                .filter(move -> !move.to().equals(capture.square())).isPresent())
                .map(capture -> language.text(" · взятие на проходе", " · en passant")).orElse("");
        String check = state.outcome() == Outcome.CHECKMATE ? "#" : state.checkedKing().isPresent() ? "+" : "";
        String result = switch (state.outcome()) {
            case ONGOING -> "";
            case STALEMATE -> language.text(" · пат ", " · stalemate ") + resultScore(state);
            case THREEFOLD_REPETITION -> language.text(" · ничья — троекратное повторение ", " · Draw — Threefold Repetition ") + resultScore(state);
            default -> " · " + resultScore(state);
        };
        return prefix + body + promotion + passant + impact + check + expiration + result;
    }

    private static String formatCast(MoveRecord record, AbilityAction cast, Language language) {
        String prefix = language.ability(cast.ability()) + " " + record.origin().notation();
        if (cast.ability() == Ability.SELF_THAW && record.movement().isEmpty()) {
            return prefix + language.text(" · на месте", " · stationary");
        }
        String path = cast.intermediate().map(square -> "→" + square.notation()).orElse("")
                + (record.capture().isPresent() && cast.followUp().isEmpty() ? "×" : "→") + cast.target().notation();
        if (cast.ability() == Ability.ICE_FREEZE && record.impact().isEmpty()) {
            return prefix + path + cast.followUp().map(square -> (record.capture().isPresent() ? language.text(" · слон ×", " · bishop ×") : language.text(" · слон →", " · bishop →"))
                    + square.notation()).orElse(language.text(" · на месте", " · stationary"));
        }
        return prefix + path;
    }

    private static String resultScore(GameState state) {
        return state.winner().map(color -> color == Color.WHITE ? "1–0" : "0–1").orElse("½–½");
    }

    private static void visible(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    private String abilityReason(AbilityStatus.Reason reason) {
        return switch (reason) {
            case NOT_IMPLEMENTED -> language.text("Способность отключена в этом режиме", "Ability unavailable in this mode");
            case GAME_OVER -> language.text("Партия завершена", "Match finished");
            case WRONG_TURN -> language.text("Ход соперника", "Opposing side to move");
            case INSUFFICIENT_MANA -> language.text("Недостаточно маны", "Insufficient mana");
            case COOLDOWN -> language.text("Идёт перезарядка", "On cooldown");
            case FROZEN -> language.text("Фигура заморожена", "Piece is frozen");
            case STUNNED -> language.text("Фигура оглушена", "Piece is stunned");
            case NO_LEGAL_TARGETS -> language.text("Нет допустимых целей", "No legal targets");
        };
    }

    private String pieceName(Type type) {
        return language.piece(type);
    }

    private String sideName(Color color) {
        return language.side(color);
    }
}
