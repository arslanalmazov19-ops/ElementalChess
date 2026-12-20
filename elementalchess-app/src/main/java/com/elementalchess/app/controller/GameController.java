package com.elementalchess.app.controller;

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
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class GameController {
    private static final PseudoClass CHECK = PseudoClass.getPseudoClass("check");
    private static final PseudoClass DRAW = PseudoClass.getPseudoClass("draw");
    private static final PseudoClass MATE = PseudoClass.getPseudoClass("mate");

    private final GameSession session = new GameSession();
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
    @FXML private Label modeSubtitle;
    @FXML private HBox manaPanel;
    @FXML private ManaMeter whiteMana;
    @FXML private ManaMeter blackMana;
    @FXML private VBox gamePanel;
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
    @FXML private CheckBox highlights;

    @FXML
    private void initialize() {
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
                setText(empty ? null : item);
            }
        });
        refreshBoard(false);
    }

    @FXML
    private void restart() {
        var dialog = new Dialog<GameMode>();
        dialog.setTitle("Новая партия");
        dialog.setHeaderText("Выберите режим игры");
        if (unfinished()) {
            dialog.setContentText("Выбор режима завершит текущую партию.");
        }
        var classic = new ButtonType("Classic Chess", ButtonData.OTHER);
        var magic = new ButtonType("Elemental Chess", ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(classic, magic, ButtonType.CANCEL);
        dialog.setResultConverter(button -> button == classic ? GameMode.CLASSIC : button == magic ? GameMode.MAGIC : null);
        style(dialog);
        dialog.showAndWait().ifPresent(this::startGame);
    }

    public void startGame(GameMode mode) {
        board.resetBoardEffects();
        session.restart(mode);
        feedback = "";
        resetStatusFade();
        history.getItems().clear();
        refreshBoard(false);
    }

    public void setTheme(com.elementalchess.app.view.VisualAssets.Theme theme) {
        board.setTheme(theme);
    }

    public void dispose() {
        board.resetBoardEffects();
        resetStatusFade();
    }

    @FXML
    private void resign() {
        if (!session.canInteract()) {
            return;
        }
        ButtonType confirm = new ButtonType("Сдаться", ButtonData.OK_DONE);
        var dialog = new Alert(Alert.AlertType.CONFIRMATION,
                "Игрок, чей ход, сдаёт партию. Победа будет присуждена сопернику.", confirm, ButtonType.CANCEL);
        dialog.setTitle("Сдача партии");
        dialog.setHeaderText("Подтвердить сдачу партии?");
        style(dialog);
        if (dialog.showAndWait().filter(confirm::equals).isPresent()) {
            session.resign();
            feedback = "";
            var state = session.state();
            history.getItems().add("Сдача партии · " + resultScore(state));
            refreshBoard();
            Platform.runLater(() -> {
                if (session.state() == state) {
                    history.scrollTo(history.getItems().size() - 1);
                }
            });
            animateStatus();
        }
    }

    public boolean confirmDiscard(String title) {
        if (!unfinished()) {
            return true;
        }
        ButtonType confirm = new ButtonType("Подтвердить", ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Отмена", ButtonData.CANCEL_CLOSE);
        var dialog = new Alert(Alert.AlertType.CONFIRMATION, "Текущая партия будет завершена.", confirm, cancel);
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
            session.cancelAbility();
            feedback = "";
            board.clearAnnotations();
            refreshBoard();
            event.consume();
        } else if (event.getCode() == KeyCode.Q && !event.isAltDown() && !event.isShiftDown()
                && !event.isControlDown() && !event.isMetaDown() && session.canInteract()
                && session.state().mode() == GameMode.MAGIC) {
            if (!session.casting()) {
                toggleAbility();
            }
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
            dialog.setTitle("Заявить ничью");
            dialog.setHeaderText("Выберите ход, который повторил бы позицию в третий раз");
            dialog.setContentText("Ход не будет сделан.");
            style(dialog);
            intended = dialog.showAndWait().map(choices::get);
            if (intended.isEmpty()) {
                return;
            }
        }
        if (session.claimDraw(intended)) {
            feedback = "";
            history.getItems().add("Ничья по заявлению" + intended.map(move ->
                    " (" + move.from().notation() + "–" + move.to().notation() + ")").orElse("") + " · ½–½");
            history.scrollTo(history.getItems().size() - 1);
            refreshBoard();
            animateStatus();
        }
    }

    @FXML
    private void offerDraw() {
        var before = session.state();
        session.offerDraw();
        if (session.state() != before) {
            appendDrawEvents(before, session.state());
            refreshControls(false);
        }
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
            String text = switch (event.kind()) {
                case OFFERED -> sideName(event.sender()) + " предложили ничью";
                case DECLINED -> sideName(event.sender().opponent()) + " отклонили ничью";
                case DECLINED_BY_MOVE -> sideName(event.sender().opponent()) + " отклонили ничью ходом";
                case ACCEPTED -> "Ничья по взаимному согласию · ½–½";
            };
            history.getItems().add(text);
        }
        if (!history.getItems().isEmpty()) {
            history.scrollTo(history.getItems().size() - 1);
        }
    }

    @FXML
    private void changeHighlights() {
        refreshBoard();
    }

    private void selectSquare(Square square) {
        if (!session.canInteract()) {
            return;
        }
        if (session.casting()) {
            boolean valid = session.abilityTargets().contains(square);
            var actions = session.chooseAbilityTarget(square);
            feedback = valid ? "" : "Недопустимая цель. Выберите другую клетку или нажмите Esc.";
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
        if (!session.selectForDrag(from)) {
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
        var dialog = new Dialog<Action>();
        dialog.setTitle("Превращение пешки");
        dialog.setHeaderText("Выберите фигуру");
        var choices = new LinkedHashMap<ButtonType, Action>();
        var pane = dialog.getDialogPane();
        var side = before.position().activeColor();
        for (Action action : actions) {
            Type promotion = switch (action) {
                case Move move -> move.promotion().orElseThrow();
                case AbilityAction cast -> cast.promotion().orElseThrow();
            };
            var choice = new ButtonType(pieceName(promotion));
            choices.put(choice, action);
            pane.getButtonTypes().add(choice);
            ((Button) pane.lookupButton(choice)).setGraphic(PieceSprites.icon(new Piece(promotion, side), 30));
        }
        pane.getButtonTypes().add(new ButtonType("Отмена", ButtonData.CANCEL_CLOSE));
        dialog.setResultConverter(choices::get);
        style(dialog);
        var picked = dialog.showAndWait();
        if (picked.isPresent() && session.state() == before) {
            play(picked.orElseThrow());
        } else {
            session.cancelAbility();
            feedback = "";
            board.returnHeldPiece();
            refreshBoard();
        }
    }

    private void style(Dialog<?> dialog) {
        dialog.initOwner(board.getScene().getWindow());
        var pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(board.getScene().getRoot().getStylesheets());
        pane.getStyleClass().add("game-dialog");
    }

    private void play(Action action) {
        var before = session.state();
        var result = session.submitAnimated(action);
        if (!result.accepted()) {
            board.returnHeldPiece();
            feedback = "Действие отклонено. Выберите другую клетку.";
            refreshBoard();
            return;
        }
        feedback = "";
        var moves = result.state().history();
        MoveRecord played = moves.getLast();
        board.clearAnnotations();
        appendDrawEvents(before, result.state());
        history.getItems().add(formatMove(played, result.state()));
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
        Map<Square, Boolean> targets = new LinkedHashMap<>();
        if (highlights.isSelected()) {
            for (MoveOption option : session.selectedMoves()) {
                targets.put(option.move().to(), option.capture());
            }
        }
        board.show(state, session.selected(), targets, session.targetingAbility(),
                highlights.isSelected() ? session.abilityTargets() : Set.of(), session.firstLanding().orElse(null));
        refreshControls(animateMana);
    }

    private void refreshControls(boolean animateMana) {
        var state = session.state();
        boolean magic = state.mode() == GameMode.MAGIC;
        visible(manaPanel, magic);
        visible(abilityPanel, magic);
        visible(claimDraw, !magic);
        claimDraw.setDisable(!session.canClaimCurrentDraw() && session.prospectiveDrawMoves().isEmpty());
        gamePanel.pseudoClassStateChanged(PseudoClass.getPseudoClass("magical"), magic);
        modeSubtitle.setText("Локальная партия · " + (magic ? "Elemental Chess" : "Classic Chess"));
        resignGame.setDisable(!session.canInteract());
        refreshDrawOffer(state);
        if (magic) {
            Color active = state.position().activeColor();
            whiteMana.show("Белые", state.mana(Color.WHITE), active == Color.WHITE, animateMana);
            blackMana.show("Чёрные", state.mana(Color.BLACK), active == Color.BLACK, animateMana);
            refreshAbilityPanel();
        }
        Outcome outcome = state.outcome();
        boolean finished = outcome != Outcome.ONGOING;
        var winner = state.winner();
        statusPanel.pseudoClassStateChanged(CHECK, !finished && state.checkedKing().isPresent());
        statusPanel.pseudoClassStateChanged(DRAW, finished && winner.isEmpty());
        statusPanel.pseudoClassStateChanged(MATE, winner.isPresent());
        status.setText(switch (outcome) {
            case ONGOING -> "Ходят " + sideName(state.position().activeColor())
                    + (state.checkedKing().isPresent() ? "\nШах!" : "");
            case CHECKMATE -> "Мат. Победили " + sideName(winner.orElseThrow());
            case RESIGNATION -> "Сдача партии. Победили " + sideName(winner.orElseThrow());
            case STALEMATE -> "Пат — ничья";
            case BARE_KINGS -> "Ничья · два короля";
            case REPETITION -> "Ничья · пятикратное повторение";
            case THREEFOLD_REPETITION -> "Draw — Threefold Repetition";
            case CLAIMED_REPETITION -> "Ничья по заявлению · троекратное повторение";
            case MUTUAL_AGREEMENT -> "Draw — Mutual Agreement";
            case QUIET_LIMIT -> "Ничья · 150 полуходов";
        });
        score.setText(finished ? resultScore(state) : "");
        visible(score, finished);
    }

    private void refreshDrawOffer(GameState state) {
        var active = state.position().activeColor();
        var pending = state.drawOffers().pending();
        int remaining = state.drawOffers().remaining(active);
        offerDraw.setDisable(!session.canOfferDraw());
        boolean blocked = remaining == 0 && state.outcome() == Outcome.ONGOING;
        offerDraw.setText(blocked ? "Лимит ничьих исчерпан"
                : pending.filter(active::equals).isPresent() ? "Предложение отправлено" : "Предложить ничью");
        drawOfferHelp.setText(pending.isPresent() ? "Предложение ничьей уже отправлено"
                : blocked ? "Лимит восстановится, если соперник предложит ничью" : "Осталось предложений: " + remaining);
        offerDraw.setAccessibleHelp(drawOfferHelp.getText());
        boolean offeredToActive = pending.filter(side -> side != active).isPresent();
        drawOfferCard.setVisible(offeredToActive);
        acceptDraw.setDisable(!session.canAnswerDraw());
        declineDraw.setDisable(!session.canAnswerDraw());
        if (offeredToActive) {
            drawOfferText.setText(sideName(pending.orElseThrow()) + " предложили ничью");
        }
    }

    private void refreshAbilityPanel() {
        var status = session.abilityStatus();
        visible(stayAbility, session.stayAction().isPresent());
        stayAbility.setDisable(!session.canInteract());
        visible(abilityHint, status.isEmpty());
        visible(abilityDetails, status.isPresent());
        if (status.isEmpty()) {
            abilityHint.setText(session.state().outcome() == Outcome.ONGOING ? "Выберите свою фигуру" : "Партия завершена");
            return;
        }
        var selected = status.orElseThrow();
        var ability = selected.ability();
        abilityPiece.setText(pieceName(ability.pieceType()));
        abilityName.setText(ability.displayName());
        abilityName.setTextFill(MagicVisuals.color(ability));
        MagicVisuals.drawSymbol(abilityGlyph, ability, session.state().position().activeColor());
        abilityDescription.setText(MagicVisuals.description(ability));
        int balance = session.state().mana(session.state().position().activeColor());
        String preview = selected.available() ? "\nПосле применения: " + (balance - ability.manaCost()) : "";
        String cooldown = selected.remainingCooldown() > 0
                ? selected.remainingCooldown() + " / " + ability.cooldown() : Integer.toString(ability.cooldown());
        abilityResources.setText("Мана " + ability.manaCost() + " · Перезарядка " + cooldown + preview);
        abilityResources.setAccessibleText("Стоимость маны " + ability.manaCost()
                + ". Перезарядка " + ability.cooldown() + " ходов. Осталось " + selected.remainingCooldown() + preview);
        if (!feedback.isEmpty()) {
            abilityStatus.setText(feedback);
        } else if (session.casting()) {
            if (ability == Ability.ICE_FREEZE) {
                abilityStatus.setText(session.firstLanding().map(square -> "Цель " + square.notation()
                        + (session.stayAction().isPresent() ? ". Можно остаться или сходить слоном."
                                : ". Выберите ход этим слоном.")).orElse("Выберите цель для ледяного снаряда"));
            } else if (ability == Ability.SELF_THAW) {
                abilityStatus.setText("Выберите клетку для хода пешки или останьтесь на месте.");
            } else {
                abilityStatus.setText(session.choosingFirstLanding() ? "Выберите первую посадку"
                        : session.firstLanding().isPresent() ? "Первая посадка " + session.firstLanding().orElseThrow().notation()
                                + ". Выберите вторую." : "Выберите цель на доске");
            }
        } else {
            abilityStatus.setText(selected.available() ? "Доступна" : String.join(" · ",
                    selected.reasons().stream().map(GameController::abilityReason).toList()));
        }
        castAbility.setText(session.casting() ? "Отменить · Esc" : "Cast Ability · Q");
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
                case AbilityAction cast -> formatCast(record, cast);
            };
        }
        String impact = record.impact().map(event -> switch (event.kind()) {
            case SHIELD_BROKEN -> " · щит разрушен";
            case COLLISION -> " · щит поглотил удар и исчез · оглушение "
                    + record.movement().map(Move::to).orElse(record.origin()).notation();
        }).orElse("");
        String promotion = record.movement().flatMap(Move::promotion).map(type -> "=" + switch (type) {
            case QUEEN -> "Ф";
            case ROOK -> "Л";
            case BISHOP -> "С";
            case KNIGHT -> "Кн";
            default -> throw new IllegalArgumentException("Invalid promotion: " + type);
        }).orElse("");
        String expiration = record.expiredShields().isEmpty() ? "" : " · щит истёк "
                + String.join(", ", record.expiredShields().stream().map(Square::notation).toList());
        String check = state.outcome() == Outcome.CHECKMATE ? "#" : state.checkedKing().isPresent() ? "+" : "";
        String result = switch (state.outcome()) {
            case ONGOING -> "";
            case STALEMATE -> " · пат " + resultScore(state);
            case THREEFOLD_REPETITION -> " · Draw — Threefold Repetition " + resultScore(state);
            default -> " · " + resultScore(state);
        };
        return prefix + body + promotion + impact + check + expiration + result;
    }

    private static String formatCast(MoveRecord record, AbilityAction cast) {
        String prefix = cast.ability().displayName() + " " + record.origin().notation();
        if (cast.ability() == Ability.SELF_THAW && record.movement().isEmpty()) {
            return prefix + " · на месте";
        }
        String path = cast.intermediate().map(square -> "→" + square.notation()).orElse("")
                + (record.capture().isPresent() && cast.followUp().isEmpty() ? "×" : "→") + cast.target().notation();
        if (cast.ability() == Ability.ICE_FREEZE && record.impact().isEmpty()) {
            return prefix + path + cast.followUp().map(square -> (record.capture().isPresent() ? " · слон ×" : " · слон →")
                    + square.notation()).orElse(" · на месте");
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

    private static String abilityReason(AbilityStatus.Reason reason) {
        return switch (reason) {
            case NOT_IMPLEMENTED -> "Способность отключена в этом режиме";
            case GAME_OVER -> "Партия завершена";
            case WRONG_TURN -> "Ход соперника";
            case INSUFFICIENT_MANA -> "Недостаточно маны";
            case COOLDOWN -> "Идёт перезарядка";
            case FROZEN -> "Фигура заморожена";
            case STUNNED -> "Фигура оглушена";
            case NO_LEGAL_TARGETS -> "Нет допустимых целей";
        };
    }

    private static String pieceName(Type type) {
        return switch (type) {
            case QUEEN -> "Ферзь";
            case ROOK -> "Ладья";
            case BISHOP -> "Слон";
            case KNIGHT -> "Конь";
            case KING -> "Король";
            case PAWN -> "Пешка";
        };
    }

    private static String sideName(Color color) {
        return color == Color.WHITE ? "белые" : "чёрные";
    }
}
