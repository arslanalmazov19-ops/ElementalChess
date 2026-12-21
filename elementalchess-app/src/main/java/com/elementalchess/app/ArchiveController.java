package com.elementalchess.app;

import com.elementalchess.app.db.GameArchive;
import com.elementalchess.app.db.Session;
import com.elementalchess.app.model.Archive;
import com.elementalchess.app.view.VisualAssets;
import com.elementalchess.engine.model.GameMode;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public final class ArchiveController {
    @FXML private TableView<Archive.Game> archiveTable;
    @FXML private Label archiveHeading;
    @FXML private Label archiveReport;
    @FXML private Label archiveStatus;
    @FXML private TextField archiveSearch;
    @FXML private ComboBox<GameMode> archiveMode;
    @FXML private ComboBox<Archive.Result> archiveResult;
    @FXML private DatePicker archiveFrom;
    @FXML private DatePicker archiveUntil;
    @FXML private Button archiveApply;
    @FXML private Button archiveReset;
    @FXML private Button archiveOpen;
    @FXML private Button archiveDelete;
    @FXML private Button archiveBack;
    private ArchiveText words;
    private GameArchive games;
    private Session session;
    private UiWorker worker;
    private Runnable back;
    private boolean busy;

    void configure(Language language, GameArchive games, Session session, UiWorker worker, Runnable back) {
        words = new ArchiveText(language);
        this.games = games;
        this.session = session;
        this.worker = worker;
        this.back = back;
        archiveHeading.setText(text("Архив партий", "Game Archive"));
        archiveHeading.setFont(VisualAssets.titleFont(38));
        var searchLabel = text("Поиск по названию", "Search by title");
        archiveSearch.setPromptText(searchLabel);
        archiveSearch.setAccessibleText(searchLabel);
        archiveMode.setPromptText(text("Любой режим", "Any mode"));
        archiveMode.setConverter(formatter(words::mode));
        archiveMode.getItems().setAll(GameMode.values());
        archiveResult.setPromptText(text("Любой результат", "Any result"));
        archiveResult.setConverter(formatter(words::result));
        archiveResult.getItems().setAll(Archive.Result.values());
        archiveFrom.setPromptText(text("С даты", "From date"));
        archiveUntil.setPromptText(text("По дату", "Through date"));
        archiveApply.setText(text("Поиск", "Search"));
        archiveReset.setText(text("Сбросить", "Clear filters"));
        archiveOpen.setText(text("Открыть / изменить", "Open / Edit"));
        archiveDelete.setText(text("Удалить", "Delete"));
        archiveBack.setText(text("Главное меню", "Main Menu"));
        archiveTable.getColumns().setAll(List.of(
                column(text("Название", "Title"), Archive.Game::title, 185),
                column(text("Дата", "Date"), game -> game.date().toString(), 108),
                column(text("Режим", "Mode"), game -> words.mode(game.mode()), 125),
                column(text("Результат", "Result"), game -> words.result(game.result()), 135),
                column(text("Ходы", "Moves"), game -> Integer.toString(game.plies()), 65)));
        archiveTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        archiveTable.getSelectionModel().selectedItemProperty().addListener((property, old, next) -> controls());
        filter();
    }

    @FXML private void filter() {
        if (busy) return;
        Archive.Filter filter;
        try {
            filter = new Archive.Filter(archiveSearch.getText(), archiveMode.getValue(), archiveResult.getValue(),
                    archiveFrom.getValue(), archiveUntil.getValue());
        } catch (IllegalArgumentException exception) {
            archiveStatus.setText(text("Начальная дата должна быть не позже конечной.", "The start date must be on or before the end date."));
            return;
        }
        start();
        worker.run(() -> new Results(games.list(session, filter), games.report(session)), this::display, this::failed);
    }

    private void display(Results snapshot) {
        archiveTable.getItems().setAll(snapshot.games());
        var report = snapshot.report();
        String format = text(
                "Всего %d  ·  Классические %d  ·  Стихийные %d%nПобеды белых %d  ·  Победы чёрных %d  ·  Ничьи %d  ·  Среднее число ходов %.1f",
                "Total %d  ·  Classic %d  ·  Elemental %d%nWhite wins %d  ·  Black wins %d  ·  Draws %d  ·  Avg. moves %.1f");
        archiveReport.setText(String.format(Locale.ROOT, format, report.total(), report.classic(), report.elemental(),
                report.white(), report.black(), report.draws(), report.averagePlies()));
        archiveTable.setPlaceholder(new Label(text("Нет подходящих партий.", "No matches found.")));
        archiveStatus.setText("");
        finish();
    }

    @FXML private void reset() {
        archiveSearch.clear();
        archiveMode.setValue(null);
        archiveResult.setValue(null);
        archiveFrom.setValue(null);
        archiveUntil.setValue(null);
        filter();
    }

    @FXML private void open() {
        var selected = archiveTable.getSelectionModel().getSelectedItem();
        if (busy || selected == null) return;
        start();
        worker.run(() -> games.details(session, selected.id()), detail -> {
            if (detail.isEmpty()) {
                finish();
                filter();
                return;
            }
            var data = detail.orElseThrow();
            var edits = ArchiveDialog.show(archiveTable.getScene().getWindow(), words, data.fields(), data,
                    words.mode(selected.mode()) + " · " + words.result(selected.result()) + " · " + words.reason(selected.outcome()));
            if (edits.isEmpty()) {
                archiveStatus.setText("");
                finish();
            } else {
                worker.run(() -> games.update(session, selected, edits.orElseThrow()),
                        changed -> { finish(); filter(); }, this::failed);
            }
        }, this::failed);
    }

    @FXML private void delete() {
        var selected = archiveTable.getSelectionModel().getSelectedItem();
        if (busy || selected == null) return;
        var confirm = new ButtonType(text("Удалить", "Delete"), ButtonBar.ButtonData.OK_DONE);
        var cancel = new ButtonType(text("Отмена", "Cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        var dialog = new Alert(Alert.AlertType.CONFIRMATION,
                text("Партия и все её ходы будут удалены.", "The match and all its moves will be deleted."), confirm, cancel);
        dialog.initOwner(archiveTable.getScene().getWindow());
        dialog.setTitle(text("Удаление партии", "Delete match"));
        dialog.setHeaderText(selected.title());
        dialog.getDialogPane().lookupButton(confirm).setId("archiveConfirmDelete");
        dialog.getDialogPane().lookupButton(cancel).setId("archiveCancelDelete");
        if (dialog.showAndWait().orElse(cancel) != confirm) return;
        start();
        worker.run(() -> games.delete(session, selected), changed -> { finish(); filter(); }, this::failed);
    }

    @FXML private void back() { if (!busy) back.run(); }

    private void start() {
        busy = true;
        controls();
        archiveStatus.setText(text("Подождите…", "Please wait…"));
    }

    private void finish() {
        busy = false;
        controls();
    }

    private void failed() {
        finish();
        archiveStatus.setText(text("Не удалось выполнить операцию. Проверьте доступ к локальному архиву.",
                "The operation failed. Check that the local archive is accessible."));
    }

    private void controls() {
        archiveApply.setDisable(busy);
        archiveReset.setDisable(busy);
        archiveBack.setDisable(busy);
        boolean noSelection = busy || archiveTable.getSelectionModel().getSelectedItem() == null;
        archiveOpen.setDisable(noSelection);
        archiveDelete.setDisable(noSelection);
    }

    private String text(String ru, String en) { return words.text(ru, en); }

    private static TableColumn<Archive.Game, String> column(String label, Function<Archive.Game, String> getter, int width) {
        var column = new TableColumn<Archive.Game, String>(label);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(getter.apply(cell.getValue())));
        return column;
    }

    private static <T> StringConverter<T> formatter(Function<T, String> toText) {
        return new StringConverter<>() {
            @Override public String toString(T item) { return item == null ? "" : toText.apply(item); }
            @Override public T fromString(String text) { return null; }
        };
    }

    private record Results(List<Archive.Game> games, Archive.Report report) { }
}
