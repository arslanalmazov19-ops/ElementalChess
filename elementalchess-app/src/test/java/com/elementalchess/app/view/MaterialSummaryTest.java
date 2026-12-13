package com.elementalchess.app.view;

import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;

import static com.elementalchess.app.MagicUiScenario.at;
import static com.elementalchess.engine.model.Piece.Color.*;
import static com.elementalchess.engine.model.Piece.Type.*;
import static org.junit.jupiter.api.Assertions.*;

class MaterialSummaryTest {
    private final GameEngine engine = new GameEngine();

    @ParameterizedTest
    @EnumSource(GameMode.class)
    void equalMaterialAndCaptureAreCorrectForBothModes(GameMode mode) {
        var start = engine.newGame(mode);
        var equal = MaterialSummary.from(start);
        assertEquals(0, equal.white().advantage());
        assertEquals(0, equal.black().advantage());
        var captured = play(play(play(start, "e2e4"), "d7d5"), "e4d5");
        var lead = MaterialSummary.from(captured);
        assertEquals(1, lead.white().advantage());
        assertEquals(0, lead.black().advantage());
        assertEquals(Map.of(PAWN, 1), lead.white().captures());
        assertTrue(lead.black().captures().isEmpty());
        var recaptured = MaterialSummary.from(play(captured, "d8d5"));
        assertEquals(0, recaptured.white().advantage());
        assertEquals(0, recaptured.black().advantage());
        assertEquals(Map.of(PAWN, 1), recaptured.white().captures());
        assertEquals(Map.of(PAWN, 1), recaptured.black().captures());
    }

    @ParameterizedTest
    @CsvSource({"PAWN,1","KNIGHT,3","BISHOP,3","ROOK,5","QUEEN,9"})
    void usesStandardValuesAndAwardsOnlyTheSideInFront(Type type, int expected) throws Exception {
        var initial = fixture(Map.of(at("a1"), new Piece(KING, WHITE), at("h8"), new Piece(KING, BLACK),
                at("c5"), new Piece(type, BLACK)));
        var result = MaterialSummary.from(initial);
        assertEquals(expected, result.black().advantage());
        assertEquals(0, result.white().advantage());
        assertTrue(result.black().captures().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"KNIGHT,3","BISHOP,3","ROOK,5","QUEEN,9"})
    void promotionChangesMaterialWithoutRecordingACapture(Type type, int expected) throws Exception {
        var initial = fixture(Map.of(at("a1"), new Piece(KING, WHITE), at("h8"), new Piece(KING, BLACK),
                at("a7"), new Piece(PAWN, WHITE)));
        assertEquals(1, MaterialSummary.from(initial).white().advantage());
        var result = engine.submit(initial, new Move(at("a7"), at("a8"), type));
        assertTrue(result.accepted());
        assertEquals(expected, MaterialSummary.from(result.state()).white().advantage());
        assertTrue(MaterialSummary.from(result.state()).white().captures().isEmpty());
    }

    @Test
    void capturedPromotedPieceIsReportedAsItsCurrentType() throws Exception {
        var initial = fixture(Map.of(at("a1"), new Piece(KING, WHITE), at("h8"), new Piece(KING, BLACK),
                at("a7"), new Piece(PAWN, WHITE), at("b8"), new Piece(ROOK, BLACK)));
        var promoted = engine.submit(initial, new Move(at("a7"), at("a8"), KNIGHT)).state();
        var result = MaterialSummary.from(play(promoted, "b8a8"));
        assertEquals(Map.of(KNIGHT, 1), result.black().captures());
        assertEquals(5, result.black().advantage());
    }

    private GameState fixture(Map<Position.Square, Piece> pieces) throws Exception {
        var seed = GameEngine.class.getDeclaredMethod("newGame", Position.class);
        seed.setAccessible(true);
        return (GameState) seed.invoke(engine, new Position(pieces));
    }

    private GameState play(GameState state, String move) {
        var result = engine.submit(state, new Move(at(move.substring(0, 2)), at(move.substring(2))));
        assertTrue(result.accepted(), move);
        return result.state();
    }
}
