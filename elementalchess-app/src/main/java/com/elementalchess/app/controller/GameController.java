package com.elementalchess.app.controller;

import com.elementalchess.app.session.GameSession;
import com.elementalchess.app.view.BoardView;
import com.elementalchess.engine.api.GameEngine.MoveOption;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position.Square;
import javafx.animation.FadeTransition;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GameController {
    private static final PseudoClass CHECK = PseudoClass.getPseudoClass("check");
    private static final PseudoClass DRAW = PseudoClass.getPseudoClass("draw");
    private static final PseudoClass MATE = PseudoClass.getPseudoClass("mate");

    private final GameSession session = new GameSession();
    private FadeTransition statusFade;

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

    @FXML
    private void initialize() {
        board.setMoveHandlers(this::selectSquare, this::beginDrag, this::drop);
        refreshBoard();
    }

    @FXML
    private void restart() {
        if (confirmDiscard("Начать новую партию?")) {
            session.restart();
            board.resetBoardEffects();
            resetStatusFade();
            history.getItems().clear();
            refreshBoard();
        }
    }

    public boolean confirmDiscard(String title) {
        if (session.state().outcome() != Outcome.ONGOING || session.state().history().isEmpty()) {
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

    private void selectSquare(Square square) {
        if (session.state().outcome() != Outcome.ONGOING) {
            return;
        }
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

    private void playOrPromote(List<Move> options) {
        if (options.size() == 1) {
            play(options.getFirst());
        } else {
            choosePromotion(options);
        }
    }

    private void choosePromotion(List<Move> moves) {
        var dialog = new Dialog<Move>();
        dialog.setTitle("Превращение пешки");
        dialog.setHeaderText("Выберите фигуру");
        var choices = new LinkedHashMap<ButtonType, Move>();
        for (Move move : moves) {
            Type promotion = move.promotion().orElseThrow();
            choices.put(new ButtonType(promotionName(promotion)), move);
        }
        dialog.getDialogPane().getButtonTypes().addAll(choices.keySet());
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Отмена", ButtonData.CANCEL_CLOSE));
        dialog.setResultConverter(choices::get);
        dialog.setOnHidden(event -> {
            Move result = dialog.getResult();
            if (result == null) {
                board.returnHeldPiece();
            } else {
                play(result);
            }
        });
        style(dialog);
        dialog.show();
    }

    private void style(Dialog<?> dialog) {
        dialog.initOwner(board.getScene().getWindow());
        var pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(board.getScene().getRoot().getStylesheets());
        pane.getStyleClass().add("game-dialog");
    }

    private void play(Move move) {
        var result = session.submit(move);
        if (!result.accepted()) {
            board.returnHeldPiece();
            return;
        }
        var moves = result.state().history();
        MoveRecord played = moves.getLast();
        board.clearAnnotations();
        history.getItems().add(formatMove(played, moves.size()));
        history.scrollTo(moves.size() - 1);
        refreshBoard();
        board.animateMove(played);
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
        var state = session.state();
        var moves = state.history();
        Move previous = moves.isEmpty() ? null : moves.getLast().move();
        Map<Square, Boolean> targets = new LinkedHashMap<>();
        for (MoveOption option : session.selectedMoves()) {
            targets.put(option.move().to(), option.capture());
        }
        board.show(state.position(), session.selected(), targets, previous, state.checkedKing().orElse(null));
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
            case STALEMATE -> "Пат — ничья";
            case BARE_KINGS -> "Ничья · два короля";
            case REPETITION -> "Ничья · пятикратное повторение";
            case QUIET_LIMIT -> "Ничья · 150 полуходов";
        });
        score.setText(finished ? winner.map(color -> color == Color.WHITE ? "1–0" : "0–1").orElse("½–½") : "");
        score.setManaged(finished);
        score.setVisible(finished);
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

    private static String formatMove(MoveRecord record, int ply) {
        int number = (ply + 1) / 2;
        String prefix = number + (record.piece().color() == Color.WHITE ? ". " : "… ");
        if (record.castling().isPresent()) {
            int file = record.castling().orElseThrow().kingDestination().file();
            return prefix + (file == 6 ? "0–0" : "0–0–0");
        }
        Move move = record.move();
        String separator = record.capture().isPresent() ? "×" : "–";
        String promotion = move.promotion().map(type -> "=" + promotionName(type).charAt(0)).orElse("");
        return prefix + move.from().notation() + separator + move.to().notation() + promotion;
    }

    private static String promotionName(Type type) {
        return switch (type) {
            case QUEEN -> "Ферзь";
            case ROOK -> "Ладья";
            case BISHOP -> "Слон";
            case KNIGHT -> "Конь";
            default -> throw new IllegalArgumentException("Invalid promotion: " + type);
        };
    }

    private static String sideName(Color color) {
        return color == Color.WHITE ? "белые" : "чёрные";
    }
}
