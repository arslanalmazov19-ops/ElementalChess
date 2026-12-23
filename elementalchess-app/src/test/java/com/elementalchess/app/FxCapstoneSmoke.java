package com.elementalchess.app;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import static com.elementalchess.app.FxScenario.*;

/** Runs real FXML views with throwaway credentials and a caller-provided evidence directory. */
public final class FxCapstoneSmoke {
    public static void main(String[] args) throws Exception {
        Path output = Files.createDirectories(Path.of(args[0]));
        Path profile = Files.createTempDirectory("elementalchess-capstone-").resolve("demo.db");
        Path backup = profile.resolveSibling("Demo backup Арxив.ecbackup");
        Path invalid = Files.writeString(profile.resolveSibling("invalid.ecbackup"), "Smoke fixture");
        var choice = new AtomicReference<Path>();
        var navigation = new AtomicReference<Navigation>();
        var preferences = Preferences.userNodeForPackage(FxCapstoneSmoke.class).node("smoke-" + UUID.randomUUID());
        new UiPreferences(Language.EN, true, UiPreferences.DEFAULT.theme()).save(preferences);
        Platform.startup(() -> Platform.setImplicitExit(false));
        try {
            Stage stage = fx(() -> {
                var window = new Stage();
                var application = new Navigation(window, preferences, 1280, 720, profile,
                        (owner, language, restore) -> choice.get());
                navigation.set(application);
                window.setOnHidden(event -> application.close());
                window.show();
                return window;
            });
            Scene scene = fx(stage::getScene);
            await(scene, "accountSubmit");
            shot(scene, output, "01-create-account");
            createAndLogin(scene);
            logout(scene, navigation.get());
            shot(scene, output, "02-log-in");
            fx(() -> {
                input(scene, "accountUsername", "SmokeUser");
                input(scene, "accountPassword", "Wrong disposable");
                click(scene, "accountSubmit");
                return null;
            });
            until(() -> ((Label) scene.lookup("#accountStatus")).getText().equals("Invalid username or password."));
            shot(scene, output, "03-invalid-login");
            login(scene);
            shot(scene, output, "04-main-menu");

            fire(scene, "playClassic");
            fire(scene, "resignGame");
            fire(scene, "confirmAction");
            shot(scene, output, "05-finished-match");
            modal(scene, "resultArchive");
            var save = awaitDialog("archiveSaveFields");
            fx(() -> {
                input(save, "archiveTitle", "Demo match");
                input(save, "archiveNotes", "Illustrative private note");
                input(save, "archiveAnalysis", "Illustrative private analysis");
                return null;
            });
            shot(save, output, "06-save-archive");
            fire(save, "archiveSaveFields");
            until(() -> scene.lookup("#resultArchive").isDisabled());
            fire(scene, "resultMenu");
            fire(scene, "gameArchive");
            until(() -> rows(scene) == 1);
            shot(scene, output, "07-game-archive");
            selectFirst(scene);
            modal(scene, "archiveOpen");
            Scene edit = awaitDialog("archiveSaveFields");
            fx(() -> { input(edit, "archiveTitle", "Updated match"); return null; });
            fire(edit, "archiveSaveFields");
            until(() -> rows(scene) == 1 && table(scene).getItems().getFirst().title().equals("Updated match"));
            fx(() -> {
                input(scene, "archiveSearch", "unmatched");
                click(scene, "archiveApply");
                return null;
            });
            until(() -> rows(scene) == 0);
            shot(scene, output, "08-filtered-archive");
            fire(scene, "archiveReset");
            until(() -> rows(scene) == 1);
            fire(scene, "archiveBack");
            openData(scene);
            shot(scene, output, "09-backup-and-restore");
            fire(scene, "createBackup");
            if (Files.exists(backup)) throw new AssertionError("Cancelled chooser created a backup");
            choice.set(backup);
            fire(scene, "createBackup");
            until(() -> ((Label) scene.lookup("#backupStatus")).getText().equals("Backup saved."));
            fire(scene, "backSettings");
            fire(scene, "gameArchive");
            until(() -> rows(scene) == 1);
            selectFirst(scene);
            modal(scene, "archiveDelete");
            fire(awaitDialog("archiveCancelDelete"), "archiveCancelDelete");
            until(() -> rows(scene) == 1);
            selectFirst(scene);
            modal(scene, "archiveDelete");
            fire(awaitDialog("archiveConfirmDelete"), "archiveConfirmDelete");
            until(() -> rows(scene) == 0);
            fire(scene, "archiveBack");
            openData(scene);
            choice.set(null);
            fire(scene, "restoreBackup");
            await(scene, "backSettings");
            choice.set(invalid);
            modal(scene, "restoreBackup");
            fire(awaitDialog("backupConfirm"), "backupConfirm");
            until(() -> ((Label) scene.lookup("#backupStatus")).getText().startsWith("Restore failed."));
            fire(scene, "backSettings");
            fire(scene, "gameArchive");
            until(() -> rows(scene) == 0 &&
                    ((Label) scene.lookup("#archiveReport")).getText().contains("Total 0"));
            fire(scene, "archiveBack");
            openData(scene);
            choice.set(backup);
            modal(scene, "restoreBackup");
            fire(awaitDialog("backupCancel"), "backupCancel");
            await(scene, "restoreBackup");
            modal(scene, "restoreBackup");
            Scene confirmation = awaitDialog("backupConfirm");
            shot(confirmation, output, "10-confirm-restore");
            fire(confirmation, "backupConfirm");
            await(scene, "accountSubmit");
            shot(scene, output, "11-login-after-restore");
            login(scene);
            fire(scene, "gameArchive");
            until(() -> rows(scene) == 1 && table(scene).getItems().getFirst().title().equals("Updated match"));
            shot(scene, output, "12-restored-archive");
            fire(scene, "archiveBack");
            logout(scene, navigation.get());
            login(scene);
            fx(() -> { stage.close(); return null; });
            System.out.println("Capstone desktop: account, actual archive CRUD, report, backup/cancel/restore and re-login passed.");
        } finally {
            Platform.exit();
            preferences.removeNode();
        }
    }

    private static void login(Scene scene) throws Exception {
        fx(() -> {
            input(scene, "accountUsername", "SmokeUser");
            input(scene, "accountPassword", "DisposableSm0ke!");
            click(scene, "accountSubmit");
            return null;
        });
        await(scene, "playClassic");
    }

    private static void logout(Scene scene, Navigation navigation) throws Exception {
        fx(() -> {
            var account = (MenuButton) scene.lookup("#accountMenu");
            account.show();
            var item = account.getItems().stream().filter(entry -> "logout".equals(entry.getId())).findFirst().orElseThrow();
            account.hide();
            item.fire();
            navigation.showMenu();
            navigation.showSettings();
            if (scene.lookup("#accountSubmit") == null || scene.lookup("#gameArchive") != null
                    || scene.lookup("#playClassic") != null || scene.lookup("#settingsTabs") != null) {
                throw new AssertionError("Logout must return to login and block protected routes");
            }
            return null;
        });
    }

    private static void openData(Scene scene) throws Exception {
        fx(() -> {
            click(scene, "settings");
            var tabs = (TabPane) scene.lookup("#settingsTabs");
            var data = tabs.getTabs().stream().filter(tab -> "settingsData".equals(tab.getId())).findFirst().orElseThrow();
            tabs.getSelectionModel().select(data);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            if (scene.lookup("#applySettings").isVisible() || scene.lookup("#resetSettings").isVisible()) {
                throw new AssertionError("Data operations must be independent of Apply and Reset");
            }
            return null;
        });
    }

    static void fire(Scene scene, String id) throws Exception {
        fx(() -> { click(scene, id); return null; });
    }

    static void modal(Scene scene, String id) {
        Platform.runLater(() -> click(scene, id));
    }

    static Scene awaitDialog(String id) throws Exception {
        for (int attempt = 0; attempt < 200; attempt++) {
            Scene dialog = fx(() -> Window.getWindows().stream().filter(Window::isShowing).map(Window::getScene)
                    .filter(scene -> scene.lookup("#" + id) != null).findFirst().orElse(null));
            if (dialog != null) return dialog;
            Thread.sleep(50);
        }
        throw new AssertionError("Dialog did not open: " + id);
    }

    static void until(Callable<Boolean> condition) throws Exception {
        for (int attempt = 0; attempt < 200; attempt++) {
            if (fx(condition)) return;
            Thread.sleep(50);
        }
        throw new AssertionError("Condition was not reached");
    }

    @SuppressWarnings("unchecked")
    static TableView<com.elementalchess.app.model.Archive.Game> table(Scene scene) {
        return (TableView<com.elementalchess.app.model.Archive.Game>) scene.lookup("#archiveTable");
    }

    private static int rows(Scene scene) { return table(scene).getItems().size(); }

    private static void selectFirst(Scene scene) throws Exception {
        fx(() -> { table(scene).getSelectionModel().selectFirst(); return null; });
    }

    private static void shot(Scene scene, Path output, String name) throws Exception {
        fx(() -> { FxDesignSmoke.shot(scene, output, name); return null; });
    }
}
