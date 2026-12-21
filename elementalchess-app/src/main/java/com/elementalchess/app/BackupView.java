package com.elementalchess.app;

import com.elementalchess.app.db.ProfileBackup;
import com.elementalchess.app.db.Session;
import com.elementalchess.app.view.VisualAssets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

final class BackupView extends VBox {
    private final Language language;
    private final Window window;
    private final Session session;
    private final ProfileBackup profiles;
    private final UiWorker worker;
    private final Runnable restored;
    private final Picker picker;
    private final Label status = new Label();
    private final Button backup;
    private final Button restore;
    private final Button back;

    BackupView(Language language, Window window, Session session, ProfileBackup profiles, UiWorker worker,
               Runnable menu, Runnable restored, Picker picker) {
        super(15);
        this.language = language;
        this.window = window;
        this.session = session;
        this.profiles = profiles;
        this.worker = worker;
        this.restored = restored;
        this.picker = picker;
        setMaxSize(620, USE_PREF_SIZE);
        getStyleClass().addAll("settings-panel", "backup-form");
        var title = new Label(text("Копирование и восстановление", "Backup & Restore"));
        title.setFont(VisualAssets.titleFont(35));
        var summary = new Label(text("Копия включает аккаунт и архив партий. Для доступа после восстановления нужен пароль из копии.",
                "The backup contains the account and game archive. To sign in after restoring, use the password for that backup."));
        summary.setWrapText(true);
        status.setId("backupStatus");
        status.setWrapText(true);
        status.setMinHeight(44);
        backup = button("createBackup", text("Создать копию", "Create Backup"), this::backup);
        restore = button("restoreBackup", text("Восстановить", "Restore Backup"), this::restore);
        back = button("backupBack", text("Главное меню", "Main Menu"), menu);
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        getChildren().setAll(title, summary, new HBox(8, backup, restore, spacer, back), status);
    }

    private void backup() {
        Path destination = picker.choose(window, language, false);
        if (destination == null) return;
        boolean replace = Files.exists(destination);
        if (replace && !confirm(text("Заменить этот файл резервной копии?", "Replace this backup file?"),
                destination.getFileName().toString(), text("Заменить", "Replace"))) return;
        busy(true);
        worker.run(() -> {
            profiles.backup(session, destination, replace);
            return null;
        }, done -> {
            busy(false);
            status.setText(text("Резервная копия создана.", "Backup saved."));
        }, () -> failed(text("Не удалось создать копию. Проверьте доступ к выбранному файлу.",
                "Backup failed. Check access to the selected file.")));
    }

    private void restore() {
        Path source = picker.choose(window, language, true);
        if (source == null) return;
        if (!confirm(text("Заменить текущий аккаунт и архив?", "Replace the current account and archive?"),
                text("Для входа потребуется пароль из копии. Текущие данные будут заменены.",
                        "Current data will be replaced. You will need the password for this backup."),
                text("Восстановить", "Restore"))) return;
        busy(true);
        worker.run(() -> {
            profiles.restore(session, source);
            return null;
        }, done -> restored.run(), () -> failed(text(
                "Восстановление не удалось. Проверьте, что файл — действующая копия ElementalChess и не открыт другой программой.",
                "Restore failed. Check that the file is a valid ElementalChess backup and is not open in another program.")));
    }

    private boolean confirm(String heading, String message, String action) {
        var accept = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        var cancel = new ButtonType(text("Отмена", "Cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        var dialog = new Alert(Alert.AlertType.CONFIRMATION, message, accept, cancel);
        dialog.initOwner(window);
        dialog.setTitle(text("Копирование и восстановление", "Backup & Restore"));
        dialog.setHeaderText(heading);
        dialog.getDialogPane().lookupButton(accept).setId("backupConfirm");
        dialog.getDialogPane().lookupButton(cancel).setId("backupCancel");
        return dialog.showAndWait().orElse(cancel) == accept;
    }

    private void failed(String message) {
        busy(false);
        status.setText(message);
    }

    private void busy(boolean busy) {
        backup.setDisable(busy);
        restore.setDisable(busy);
        back.setDisable(busy);
        if (busy) status.setText(text("Подождите…", "Please wait…"));
    }

    private static Button button(String id, String text, Runnable action) {
        var button = new Button(text);
        button.setId(id);
        button.setOnAction(event -> action.run());
        return button;
    }

    private String text(String ru, String en) { return language.text(ru, en); }

    static Path chooseFile(Window owner, Language language, boolean restore) {
        var chooser = new FileChooser();
        chooser.setTitle(restore ? language.text("Выберите резервную копию", "Choose a backup")
                : language.text("Сохранить резервную копию", "Save a backup"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                language.text("Копия ElementalChess", "ElementalChess backup"), "*.ecbackup", "*.db", "*.sqlite"));
        if (!restore) chooser.setInitialFileName("ElementalChess-" + LocalDate.now() + ".ecbackup");
        var file = restore ? chooser.showOpenDialog(owner) : chooser.showSaveDialog(owner);
        return file == null ? null : file.toPath();
    }

    @FunctionalInterface
    interface Picker {
        Path choose(Window owner, Language language, boolean restore);
    }
}
