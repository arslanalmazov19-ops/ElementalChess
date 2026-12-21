package com.elementalchess.app;

import javafx.application.Platform;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

final class UiWorker {
    private final ExecutorService queue = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("elementalchess-storage").factory());
    private boolean closed;

    <T> void run(Operation<T> work, Consumer<T> success, Runnable failure) {
        queue.execute(() -> {
            try {
                T result = work.perform();
                Platform.runLater(() -> {
                    if (!closed) success.accept(result);
                });
            } catch (Exception exception) {
                Platform.runLater(() -> {
                    if (!closed) failure.run();
                });
            }
        });
    }

    void close(Operation<Void> cleanup) {
        if (closed) return;
        closed = true;
        queue.execute(() -> {
            try {
                cleanup.perform();
            } catch (Exception exception) {
                // The profile is also released by the OS when the application exits.
            }
        });
        queue.shutdown();
    }

    @FunctionalInterface
    interface Operation<T> {
        T perform() throws Exception;
    }
}
