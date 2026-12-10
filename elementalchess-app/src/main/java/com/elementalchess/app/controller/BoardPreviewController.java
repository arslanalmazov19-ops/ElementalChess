package com.elementalchess.app.controller;

import com.elementalchess.app.view.BoardView;
import com.elementalchess.engine.api.GameEngine;
import javafx.fxml.FXML;

public final class BoardPreviewController {
    @FXML
    private BoardView board;

    @FXML
    private void initialize() {
        board.setPosition(new GameEngine().initialPosition());
    }
}
