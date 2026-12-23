package com.elementalchess.app;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.TextInputControl;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

final class FxScenario {
    private FxScenario() { }

    static <T> T fx(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(120, TimeUnit.SECONDS);
    }

    static void await(Scene scene, String id) throws Exception {
        for (int attempt = 0; attempt < 200; attempt++) {
            if (fx(() -> scene.lookup("#" + id) != null)) return;
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out awaiting " + id);
    }

    static void input(Scene scene, String id, String value) {
        ((TextInputControl) scene.lookup("#" + id)).setText(value);
    }

    static void click(Scene scene, String id) {
        var button = (ButtonBase) scene.lookup("#" + id);
        if (button == null || button.isDisabled()) throw new AssertionError("Button unavailable: " + id);
        button.fire();
    }

    static void createAndLogin(Scene scene) throws Exception {
        await(scene, "accountConfirmation");
        fx(() -> {
            if (scene.lookup("#playClassic") != null) throw new AssertionError("Authentication was bypassed");
            input(scene, "accountUsername", "SmokeUser");
            input(scene, "accountPassword", "DisposableSm0ke!");
            input(scene, "accountConfirmation", "DisposableSm0ke!");
            click(scene, "accountSubmit");
            return null;
        });
        for (int attempt = 0; ; attempt++) {
            if (fx(() -> !scene.lookup("#accountConfirmation").isVisible())) break;
            if (attempt == 199) throw new AssertionError("Account creation did not finish");
            Thread.sleep(50);
        }
        fx(() -> {
            input(scene, "accountPassword", "DisposableSm0ke!");
            click(scene, "accountSubmit");
            return null;
        });
        await(scene, "playClassic");
    }
}
