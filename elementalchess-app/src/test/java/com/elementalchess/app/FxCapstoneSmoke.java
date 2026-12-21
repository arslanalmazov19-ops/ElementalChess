package com.elementalchess.app;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.prefs.Preferences;

import static com.elementalchess.app.FxScenario.*;

/** Runs real FXML views with throwaway credentials and a caller-provided evidence directory. */
public final class FxCapstoneSmoke {
    public static void main(String[] args) throws Exception {
        Path output = Files.createDirectories(Path.of(args[0]));
        Path profile = Files.createTempDirectory("elementalchess-capstone-").resolve("demo.db");
        var preferences = Preferences.userNodeForPackage(FxCapstoneSmoke.class).node("smoke-" + UUID.randomUUID());
        new UiPreferences(Language.EN, true, UiPreferences.DEFAULT.theme()).save(preferences);
        Platform.startup(() -> Platform.setImplicitExit(false));
        try {
            Stage stage = fx(() -> {
                var window = new Stage();
                var navigation = new Navigation(window, preferences, 1280, 720, profile);
                window.setOnHidden(event -> navigation.close());
                window.show();
                return window;
            });
            Scene scene = fx(stage::getScene);
            await(scene, "accountSubmit");
            shot(scene, output, "01-create-account");
            createAndLogin(scene);
            fire(scene, "logout");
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
            selectFirst(scene);
            modal(scene, "archiveDelete");
            fire(awaitDialog("archiveCancelDelete"), "archiveCancelDelete");
            until(() -> rows(scene) == 1);
            selectFirst(scene);
            modal(scene, "archiveDelete");
            fire(awaitDialog("archiveConfirmDelete"), "archiveConfirmDelete");
            until(() -> rows(scene) == 0);
            fire(scene, "archiveBack");
            fire(scene, "logout");
            login(scene);
            fx(() -> { stage.close(); return null; });
            System.out.println("Capstone desktop: create, login, invalid credentials, save, read, edit, search, report, cancel/delete and logout passed.");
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
