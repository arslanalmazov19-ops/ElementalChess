package com.elementalchess.app;

import com.elementalchess.app.model.Archive;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

final class ArchiveDialog {
    private ArchiveDialog() { }

    static Optional<Archive.Fields> show(Window owner, ArchiveText words, Archive.Fields initial,
                                         Archive.Details details, String header) {
        var dialog = new Dialog<Archive.Fields>();
        dialog.initOwner(owner);
        dialog.setTitle(details == null ? words.text("Сохранить в архив", "Save to Archive")
                : words.text("Архивная партия", "Archived match"));
        dialog.setHeaderText(header);
        var pane = dialog.getDialogPane();
        pane.getStylesheets().add(ArchiveDialog.class.getResource("v4.css").toExternalForm());
        pane.setPrefWidth(545);
        var title = new TextField(initial.title());
        title.setId("archiveTitle");
        var notes = field("archiveNotes", initial.notes());
        var analysis = field("archiveAnalysis", initial.analysis());
        var status = new Label();
        status.setWrapText(true);
        var fields = new VBox(7, label(words.text("Название", "Title"), title), title,
                label(words.text("Личные заметки", "Private notes"), notes), notes,
                label(words.text("Личный анализ", "Private analysis"), analysis), analysis, status);
        if (details == null) {
            pane.setContent(fields);
        } else {
            var history = field("archiveMoveHistory", words.history(details));
            history.setEditable(false);
            history.setPrefRowCount(12);
            var tabs = new TabPane(new Tab(words.text("Сведения", "Details"), fields),
                    new Tab(words.text("Ходы", "Moves"), history));
            tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
            pane.setContent(tabs);
        }
        var save = new ButtonType(words.text("Сохранить", "Save"), ButtonBar.ButtonData.OK_DONE);
        var cancel = new ButtonType(words.text("Закрыть", "Close"), ButtonBar.ButtonData.CANCEL_CLOSE);
        pane.getButtonTypes().setAll(save, cancel);
        var saveButton = (Button) pane.lookupButton(save);
        saveButton.setId("archiveSaveFields");
        pane.lookupButton(cancel).setId("archiveCloseFields");
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                values(title, notes, analysis);
            } catch (IllegalArgumentException exception) {
                status.setText(words.text("Название: 1–120 символов. Заметки и анализ: до 16 000 символов каждое.",
                        "Title: 1–120 characters. Notes and analysis: up to 16,000 characters each."));
                event.consume();
            }
        });
        dialog.setResultConverter(button -> button == save ? values(title, notes, analysis) : null);
        try {
            return dialog.showAndWait();
        } finally {
            notes.clear();
            analysis.clear();
        }
    }

    private static TextArea field(String id, String content) {
        var field = new TextArea(content);
        field.setId(id);
        field.setWrapText(true);
        field.setPrefRowCount(3);
        return field;
    }

    private static Label label(String text, javafx.scene.Node control) {
        var label = new Label(text);
        label.setLabelFor(control);
        return label;
    }

    private static Archive.Fields values(TextField title, TextArea notes, TextArea analysis) {
        return new Archive.Fields(title.getText(), notes.getText(), analysis.getText());
    }
}
