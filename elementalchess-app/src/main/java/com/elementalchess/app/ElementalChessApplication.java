package com.elementalchess.app;

import javafx.application.Application;
import javafx.stage.Stage;

public final class ElementalChessApplication extends Application {
    private Navigation navigation;

    @Override
    public void start(Stage stage) {
        navigation = new Navigation(stage);
        stage.show();
    }

    @Override public void stop() {
        if (navigation != null) navigation.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
