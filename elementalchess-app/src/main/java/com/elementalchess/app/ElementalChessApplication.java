package com.elementalchess.app;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public final class ElementalChessApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("board-preview.fxml"));
        stage.setTitle("ElementalChess");
        stage.setScene(new Scene(loader.load(), 640, 630));
        stage.setMinWidth(420);
        stage.setMinHeight(450);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
