package com.elementalchess.app;

import com.elementalchess.app.db.LocalAccounts;
import com.elementalchess.app.db.Session;
import com.elementalchess.app.view.VisualAssets;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.util.Duration;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class AccountController {
    @FXML private Label accountHeading;
    @FXML private Label accountSubheading;
    @FXML private Label usernameLabel;
    @FXML private Label passwordLabel;
    @FXML private Label confirmationLabel;
    @FXML private TextField accountUsername;
    @FXML private PasswordField accountPassword;
    @FXML private PasswordField accountConfirmation;
    @FXML private Label accountStatus;
    @FXML private Button accountSubmit;
    private Language language;
    private LocalAccounts accounts;
    private UiWorker worker;
    private Consumer<Session> onLogin;
    private boolean setup;
    private final Timeline countdown = new Timeline();

    void configure(Language language, boolean setup, LocalAccounts accounts, UiWorker worker, Consumer<Session> onLogin) {
        this.language = language;
        this.accounts = accounts;
        this.worker = worker;
        this.onLogin = onLogin;
        usernameLabel.setText(text("Имя пользователя", "Username"));
        passwordLabel.setText(text("Пароль", "Password"));
        confirmationLabel.setText(text("Повторите пароль", "Confirm password"));
        usernameLabel.setLabelFor(accountUsername);
        passwordLabel.setLabelFor(accountPassword);
        confirmationLabel.setLabelFor(accountConfirmation);
        accountHeading.setFont(VisualAssets.titleFont(38));
        showForm(setup);
    }

    private void showForm(boolean creation) {
        setup = creation;
        accountHeading.setText(creation ? text("Создать аккаунт", "Create account") : text("Вход", "Log in"));
        accountSubheading.setText(creation
                ? text("Локальный аккаунт • пароль от 8 символов", "Local account • password of at least 8 characters")
                : text("Войдите в локальный аккаунт ElementalChess", "Sign in to your ElementalChess local account"));
        accountConfirmation.setManaged(creation);
        accountConfirmation.setVisible(creation);
        confirmationLabel.setManaged(creation);
        confirmationLabel.setVisible(creation);
        accountSubmit.setText(creation ? text("Создать аккаунт", "Create account") : text("Войти", "Log in"));
    }

    @FXML private void submit() {
        if (accountSubmit.isDisabled()) return;
        String username = accountUsername.getText();
        char[] password = accountPassword.getText().toCharArray();
        char[] confirmation = accountConfirmation.getText().toCharArray();
        boolean creating = setup;
        accountPassword.clear();
        accountConfirmation.clear();
        accountSubmit.setDisable(true);
        accountStatus.setText(text("Подождите…", "Please wait…"));
        worker.run(() -> creating ? accounts.create(username, password, confirmation) : accounts.login(username, password),
                this::complete, () -> {
                    accountStatus.setText(text("Не удалось открыть локальный аккаунт.", "The local account could not be opened."));
                    accountSubmit.setDisable(false);
                });
    }

    private void complete(LocalAccounts.Reply reply) {
        accountSubmit.setDisable(false);
        switch (reply.status()) {
            case CREATED -> {
                showForm(false);
                accountPassword.requestFocus();
                accountStatus.setText(text("Аккаунт создан. Войдите с вашим паролем.", "Account created. Log in with your password."));
            }
            case ALREADY_CREATED -> {
                showForm(false);
                accountStatus.setText(text("Локальный аккаунт уже существует.", "A local account already exists."));
            }
            case USERNAME -> accountStatus.setText(text("Введите имя пользователя до 80 символов.", "Enter a username of up to 80 characters."));
            case PASSWORD_LENGTH -> accountStatus.setText(text("Введите пароль от 8 символов.", "Enter a password of at least 8 characters."));
            case PASSWORD_MISMATCH -> accountStatus.setText(text("Пароли не совпадают.", "The passwords do not match."));
            case INVALID -> accountStatus.setText(text("Неверное имя пользователя или пароль.", "Invalid username or password."));
            case AUTHENTICATED -> {
                dispose();
                onLogin.accept(reply.session());
            }
            case LOCKED -> showCountdown(reply.remainingMs());
        }
    }

    private void showCountdown(long remainingMs) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(remainingMs);
        countdown.stop();
        countdown.getKeyFrames().setAll(new KeyFrame(Duration.millis(200), event -> refreshCountdown(deadline)));
        countdown.setCycleCount(Timeline.INDEFINITE);
        refreshCountdown(deadline);
        countdown.playFromStart();
    }

    private void refreshCountdown(long deadline) {
        long nanos = deadline - System.nanoTime();
        if (nanos <= 0) {
            countdown.stop();
            accountSubmit.setDisable(false);
            accountStatus.setText(text("Можно повторить вход.", "You can try logging in again."));
        } else {
            accountSubmit.setDisable(true);
            long seconds = TimeUnit.NANOSECONDS.toSeconds(nanos - 1) + 1;
            accountStatus.setText(text("Вход заблокирован. Осталось секунд: ", "Login locked. Seconds remaining: ") + seconds);
        }
    }

    void dispose() {
        countdown.stop();
        accountPassword.clear();
        accountConfirmation.clear();
    }

    private String text(String ru, String en) {
        return language.text(ru, en);
    }
}
