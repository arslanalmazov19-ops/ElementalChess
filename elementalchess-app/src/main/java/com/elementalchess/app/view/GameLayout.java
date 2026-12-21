package com.elementalchess.app.view;

import javafx.scene.layout.Pane;
import javafx.css.PseudoClass;

/** Keeps the playing area fixed while the side panels update their contents. */
public final class GameLayout extends Pane {
    private static final PseudoClass COMPACT = PseudoClass.getPseudoClass("compact");

    @Override
    protected void layoutChildren() {
        int width = (int) Math.floor(getWidth());
        int height = (int) Math.floor(getHeight());
        boolean compact = width < 960 || height < 585;
        pseudoClassStateChanged(COMPACT, compact);
        int playerBar = compact ? 35 : 43;
        var ability = getChildren().get(0);
        var center = (Pane) getChildren().get(1);
        var upper = center.getChildren().get(0);
        var board = (BoardView) center.getChildren().get(1);
        var lower = center.getChildren().get(2);
        var history = getChildren().get(2);
        int historyWidth = (int) Math.clamp(width * 0.245, 142, 330);
        int abilityWidth = ability.isManaged() ? (int) Math.clamp(width * 0.207, 127, 275) : 0;
        int boardX = abilityWidth == 0 ? 0 : abilityWidth + 10;
        int historyX = width - historyWidth;
        ability.resizeRelocate(0, 0, abilityWidth, height);
        int boardWidth = Math.max(0, historyX - 10 - boardX);
        int boardHeight = Math.max(0, height - 2 * playerBar);
        int extent = Math.min(boardHeight, BoardView.canvasExtent(boardWidth, boardHeight));
        int top = Math.floorDiv(height - extent - 2 * playerBar, 2);
        center.resizeRelocate(boardX, 0, boardWidth, height);
        board.resizeRelocate(0, top + playerBar, boardWidth, extent);
        double barWidth = BoardView.frameWidth(boardWidth, boardHeight);
        double barX = Math.floor((boardWidth - barWidth) / 2);
        upper.resizeRelocate(barX, top, barWidth, playerBar);
        lower.resizeRelocate(barX, top + playerBar + extent, barWidth, playerBar);
        history.resizeRelocate(historyX, 0, historyWidth, height);
    }

    @Override protected double computeMinWidth(double height) { return 0; }
    @Override protected double computeMinHeight(double width) { return 0; }
}
