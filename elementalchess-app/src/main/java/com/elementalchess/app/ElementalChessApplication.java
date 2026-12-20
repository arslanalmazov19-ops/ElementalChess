package com.elementalchess.app;

import javafx.application.Application;
import javafx.stage.Stage;

public final class ElementalChessApplication extends Application {
    @Override
    public void start(Stage stage) {
        new Navigation(stage);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
