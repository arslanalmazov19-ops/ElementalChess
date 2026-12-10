package com.elementalchess.app.view;

import com.elementalchess.engine.model.Position.Square;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardAnnotationsTest {
    private static final Square E2 = new Square(4, 1);
    private static final Square E4 = new Square(4, 3);
    private static final Square G3 = new Square(6, 2);

    @Test
    void keepsMultipleArrowsAndTogglesOnlyTheSameDirection() {
        var annotations = new BoardAnnotations();
        annotations.toggleArrow(E2, E4);
        annotations.toggleArrow(E2, G3);
        annotations.toggleArrow(E4, E2);
        annotations.toggleArrow(E2, E4);

        assertEquals(List.of(new BoardAnnotations.Arrow(E2, G3), new BoardAnnotations.Arrow(E4, E2)),
                annotations.arrows());
    }

    @Test
    void marksAndArrowsAreIndependentAndClearTogether() {
        var annotations = new BoardAnnotations();
        annotations.toggleMark(E2);
        annotations.toggleMark(E4);
        annotations.toggleArrow(E2, E4);
        annotations.toggleMark(E2);
        assertEquals(List.of(E4), annotations.marks());
        assertEquals(List.of(new BoardAnnotations.Arrow(E2, E4)), annotations.arrows());

        annotations.clear();
        assertTrue(annotations.marks().isEmpty());
        assertTrue(annotations.arrows().isEmpty());
    }

    @Test
    void sameSquareNeverCreatesAnArrow() {
        var annotations = new BoardAnnotations();
        annotations.toggleArrow(E2, E2);
        assertTrue(annotations.arrows().isEmpty());
    }

    @Test
    void knightShapesBendAfterTheLongSideAndStraightOrDiagonalArrowsDoNotBend() {
        var horizontalKnight = new BoardAnnotations.Arrow(E2, G3);
        var verticalKnight = new BoardAnnotations.Arrow(E2, new Square(5, 3));
        assertEquals(new Square(6, 1), horizontalKnight.bend());
        assertEquals(E4, verticalKnight.bend());
        assertNull(new BoardAnnotations.Arrow(E2, E4).bend());
        assertNull(new BoardAnnotations.Arrow(E2, new Square(6, 3)).bend());
    }

    @Test
    void aShortGestureAcrossAnEdgeCanToggleTheSameCellsAtADifferentSize() {
        var annotations = new BoardAnnotations();
        for (int size : new int[]{35, 56}) {
            double boundary = 28 + 5 * size;
            double y = 28 + 6.5 * size;
            Square from = BoardView.squareAtCanvas(boundary - 1, y, size);
            Square to = BoardView.squareAtCanvas(boundary + 1, y, size);
            assertEquals(E2, from);
            assertEquals(new Square(5, 1), to);
            annotations.toggleArrow(from, to);
            assertEquals(size == 35 ? 1 : 0, annotations.arrows().size());
        }
    }

    @ParameterizedTest
    @CsvSource({"35", "56"})
    void coordinatesAndFrameAreNotBoardCells(int size) {
        double farEdge = 28 + 8 * size;
        assertEquals(new Square(0, 7), BoardView.squareAtCanvas(28, 28, size));
        assertEquals(new Square(7, 0), BoardView.squareAtCanvas(farEdge - 0.01, farEdge - 0.01, size));
        assertNull(BoardView.squareAtCanvas(farEdge, 50, size));
        assertNull(BoardView.squareAtCanvas(50, farEdge, size));
        assertNull(BoardView.squareAtCanvas(27.99, 50, size));
        assertNull(BoardView.squareAtCanvas(50, 27.99, size));
        assertNull(BoardView.squareAtCanvas(50, 50, 0));
    }

    @Test
    void rasterizedDiagonalHasSolidStepsAndAPixelHead() {
        var ink = BoardAnnotations.arrowPixels(new Point2D(30, 30), null, new Point2D(130, 130), 56, 3);
        assertTrue(ink.contains(new BoardAnnotations.Pixel(20, 20)));
        assertTrue(ink.contains(new BoardAnnotations.Pixel(21, 20)));
        assertTrue(ink.contains(new BoardAnnotations.Pixel(21, 21)));
        assertTrue(ink.contains(new BoardAnnotations.Pixel(41, 41)));
        assertTrue(ink.stream().anyMatch(pixel -> pixel.x() - pixel.y() >= 2));
    }
}
