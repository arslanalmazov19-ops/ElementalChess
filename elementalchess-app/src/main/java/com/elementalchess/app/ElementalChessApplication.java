package com.elementalchess.app;

import com.elementalchess.app.controller.GameController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public final class ElementalChessApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("game.fxml"));
        stage.setTitle("ElementalChess");
        stage.setScene(new Scene(loader.load(), 826, 630));
        stage.setMinWidth(600);
        stage.setMinHeight(490);
        GameController controller = loader.getController();
        stage.setOnCloseRequest(event -> {
            if (!controller.confirmDiscard("Закрыть игру?")) {
                event.consume();
            }
        });
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
