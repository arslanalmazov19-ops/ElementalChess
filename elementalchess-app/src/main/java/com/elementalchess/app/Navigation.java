package com.elementalchess.app;

import com.elementalchess.app.controller.GameController;
import com.elementalchess.app.db.Database;
import com.elementalchess.app.db.GameArchive;
import com.elementalchess.app.db.LocalAccounts;
import com.elementalchess.app.db.ProfileBackup;
import com.elementalchess.app.db.Session;
import com.elementalchess.app.model.Archive;
import com.elementalchess.app.view.VisualAssets;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.GameMode;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

final class Navigation {
    private final Scene scene;
    private final Preferences store;
    private final UiWorker worker = new UiWorker();
    private final BackupView.Picker backupPicker;
    private UiPreferences settings = UiPreferences.DEFAULT;
    private GameController game;
    private Database database;
    private LocalAccounts accounts;
    private Session session;
    private GameArchive archive;
    private AccountController accountView;
    private boolean closed;

    Navigation(Stage stage) {
        this(stage, systemStore(), 1100, 760, Database.defaultPath());
    }

    private static Preferences systemStore() {
        try {
            return Preferences.userNodeForPackage(Navigation.class).node("interface-v4");
        } catch (SecurityException exception) {
            return null;
        }
    }

    Navigation(Stage stage, Preferences store, double width, double height, Path profile) {
        this(stage, store, width, height, profile, BackupView::chooseFile);
    }

    Navigation(Stage stage, Preferences store, double width, double height, Path profile, BackupView.Picker backupPicker) {
        this.store = store;
        this.backupPicker = backupPicker;
        if (store != null) settings = UiPreferences.load(store);
        VisualAssets.loadFonts();
        scene = new Scene(new StackPane(), width, height);
        scene.getStylesheets().add(Navigation.class.getResource("v4.css").toExternalForm());
        stage.setTitle("ElementalChess");
        stage.setMinWidth(826);
        stage.setMinHeight(630);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            if (game != null && !game.confirmDiscard(language().text("Закрыть игру?", "Exit the game?"))) event.consume();
            else close();
        });
        showAccountLoading(language().text("Открытие локального аккаунта…", "Opening the local account…"));
        worker.run(() -> {
            database = new Database(profile);
            accounts = new LocalAccounts(database, Clock.systemUTC());
            archive = new GameArchive(database);
            return accounts.needsSetup();
        }, this::showAccount, () -> showAccountLoading(language().text(
                "Не удалось открыть локальный профиль. Закройте другие окна ElementalChess и повторите запуск.",
                "The local profile could not be opened. Close other ElementalChess windows and try again.")));
    }

    void showMenu() {
        if (session == null) return;
        if (game != null) game.dispose();
        game = null;
        var title = new Label("ElementalChess");
        title.getStyleClass().add("menu-title");
        title.setFont(VisualAssets.titleFont(48));
        var ornament = new ImageView(VisualAssets.image("menu/title-ornament.png"));
        ornament.setFitWidth(280);
        ornament.setPreserveRatio(true);
        var magic = menuButton("playElemental", language().text("Стихийные шахматы", "Elemental Chess"), () -> showGame(GameMode.MAGIC));
        var classic = menuButton("playClassic", language().text("Классические шахматы", "Classic Chess"), () -> showGame(GameMode.CLASSIC));
        var multiplayer = menuButton("multiplayer", language().text("Сетевая игра · скоро", "Multiplayer · Soon"), () -> { });
        multiplayer.setDisable(true);
        var savedMatches = menuButton("gameArchive", language().text("Архив партий", "Game Archive"), this::showArchive);
        var backup = menuButton("backupRestore", language().text("Копирование и восстановление", "Backup & Restore"), this::showBackup);
        var prefs = menuButton("settings", language().text("Настройки", "Settings"), this::showSettings);
        var logout = menuButton("logout", language().text("Выйти из аккаунта", "Log out"), this::logout);
        var exit = menuButton("exit", language().text("Выход", "Exit"), Platform::exit);
        var group = new VBox(7, title, ornament, magic, classic, multiplayer, savedMatches, backup, prefs, logout, exit);
        group.setAlignment(Pos.CENTER);
        VBox.setMargin(ornament, new Insets(0, 0, 12, 0));
        VBox.setMargin(multiplayer, new Insets(10, 0, 0, 0));
        scene.setRoot(backdrop("menu/background.jpg", group, 0.36));
        magic.requestFocus();
    }

    private Language language() {
        return settings.language();
    }

    void showSettings() {
        if (session == null) return;
        var retained = game;
        var match = retained == null ? null : (Backdrop) scene.getRoot();
        Runnable back = () -> {
            if (retained == null) showMenu();
            else {
                retained.setPreferences(language(), settings.dots());
                retained.setTheme(settings.theme());
                match.setImage(settings.theme().background());
                scene.setRoot(match);
            }
        };
        showSettingsForm(back, 0);
    }

    private void showSettingsForm(Runnable back, int tab) {
        var view = new SettingsView(settings, draft -> {
            var tabs = (javafx.scene.control.TabPane) scene.lookup("#settingsTabs");
            int selectedTab = tabs.getSelectionModel().getSelectedIndex();
            settings = draft;
            try {
                if (store != null) draft.save(store);
            } catch (BackingStoreException | SecurityException exception) {
                var notice = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING,
                        language().text("Настройки применены на время этого запуска.", "Settings apply for this session."));
                notice.initOwner(scene.getWindow());
                notice.show();
            }
            showSettingsForm(back, selectedTab);
        }, back);
        var form = backdrop("menu/background.jpg", view.root(), 0.48);
        StackPane.setMargin(view.root(), new Insets(16));
        scene.setRoot(form);
        view.selectTab(tab);
    }

    private void showGame(GameMode mode) {
        if (session == null) return;
        try {
            var loader = new FXMLLoader(Navigation.class.getResource("game.fxml"));
            Parent view = loader.load();
            game = loader.getController();
            game.setNavigation(this::showMenu, this::showSettings);
            game.setArchiveAction(this::saveMatch);
            game.setTheme(settings.theme());
            game.setPreferences(language(), settings.dots());
            game.startGame(mode);
            scene.setRoot(backdrop(settings.theme().background(), view, 0.48));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not load the game view", exception);
        }
    }

    private void showArchive() {
        if (session == null) return;
        try {
            var loader = new FXMLLoader(Navigation.class.getResource("archive.fxml"));
            Parent content = loader.load();
            var controller = (ArchiveController) loader.getController();
            controller.configure(language(), archive, session, worker, this::showMenu);
            StackPane.setMargin(content, new Insets(16));
            scene.setRoot(backdrop("menu/background.jpg", content, 0.48));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not load the game archive", exception);
        }
    }

    private void showBackup() {
        if (session == null) return;
        var view = new BackupView(language(), scene.getWindow(), session, new ProfileBackup(database), worker,
                this::showMenu, this::finishSession, backupPicker);
        StackPane.setMargin(view, new Insets(16));
        scene.setRoot(backdrop("menu/background.jpg", view, 0.48));
    }

    private void saveMatch(UUID matchId, GameState state) {
        if (session == null || game == null) return;
        var owner = session;
        var controller = game;
        var words = new ArchiveText(language());
        var date = LocalDate.now();
        var result = state.winner().map(color -> Archive.Result.valueOf(color.name())).orElse(Archive.Result.DRAW);
        ArchiveDialog.show(scene.getWindow(), words, new Archive.Fields(words.mode(state.mode()) + " · " + date, "", ""),
                null, words.result(result) + " · " + words.reason(state.outcome())).ifPresent(fields ->
                worker.run(() -> archive.save(owner, matchId, date, state, fields),
                        saved -> controller.markArchived(matchId), () -> notice(Alert.AlertType.ERROR, language().text(
                                "Не удалось сохранить партию.", "The match could not be saved."))));
    }

    private void notice(Alert.AlertType type, String message) {
        var alert = new Alert(type, message);
        alert.initOwner(scene.getWindow());
        alert.show();
    }

    private void showAccountLoading(String message) {
        var status = new Label(message);
        status.setWrapText(true);
        var panel = new VBox(status);
        panel.getStyleClass().add("settings-panel");
        panel.setMaxSize(490, javafx.scene.layout.Region.USE_PREF_SIZE);
        scene.setRoot(backdrop("menu/background.jpg", panel, 0.48));
    }

    private void showAccount(boolean setup) {
        try {
            var loader = new FXMLLoader(Navigation.class.getResource("account.fxml"));
            Parent view = loader.load();
            accountView = loader.getController();
            accountView.configure(language(), setup, accounts, worker, signedIn -> {
                accountView = null;
                session = signedIn;
                showMenu();
            });
            scene.setRoot(backdrop("menu/background.jpg", view, 0.48));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not load the local account form", exception);
        }
    }

    private void logout() {
        if (session == null) return;
        if (game != null && !game.confirmDiscard(language().text("Выйти из аккаунта?", "Log out?"))) return;
        finishSession();
    }

    private void finishSession() {
        if (game != null) game.dispose();
        game = null;
        session.close();
        session = null;
        accounts.logout();
        showAccount(false);
    }

    void close() {
        if (closed) return;
        closed = true;
        if (accountView != null) accountView.dispose();
        if (game != null) game.dispose();
        if (session != null) session.close();
        session = null;
        worker.close(() -> {
            if (accounts != null) accounts.logout();
            if (database != null) database.close();
            return null;
        });
    }

    static Backdrop backdrop(String image, Parent content, double opacity) {
        return backdrop(VisualAssets.image(image), content, opacity);
    }

    static Backdrop backdrop(Image image, Parent content, double opacity) {
        return new Backdrop(image, content, opacity);
    }

    static final class Backdrop extends StackPane {
        private final ImageView scenery = new ImageView();

        Backdrop(Image image, Parent content, double opacity) {
            var shade = new Pane();
            shade.setStyle("-fx-background-color: rgba(10, 8, 17, " + opacity + ");");
            shade.setMouseTransparent(true);
            scenery.setMouseTransparent(true);
            scenery.setManaged(false);
            scenery.setSmooth(true);
            getChildren().addAll(scenery, shade, content);
            setImage(image);
        }

        void setImage(Image image) {
            scenery.setImage(image);
            requestLayout();
        }

        @Override protected void layoutChildren() {
            super.layoutChildren();
            double width = getWidth(), height = getHeight();
            if (width <= 0 || height <= 0) return;
            var image = scenery.getImage();
            double scale = Math.max(width / image.getWidth(), height / image.getHeight());
            double cropWidth = width / scale, cropHeight = height / scale;
            scenery.setViewport(new Rectangle2D((image.getWidth() - cropWidth) / 2,
                    (image.getHeight() - cropHeight) / 2, cropWidth, cropHeight));
            scenery.setFitWidth(width);
            scenery.setFitHeight(height);
        }
    }

    static Button menuButton(String id, String name, Runnable action) {
        var button = new Button(name);
        button.setId(id);
        button.getStyleClass().add("arcane-button");
        button.setOnAction(event -> action.run());
        return button;
    }
}
