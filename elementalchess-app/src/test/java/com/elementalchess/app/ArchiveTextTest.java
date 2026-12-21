package com.elementalchess.app;

import com.elementalchess.app.model.Archive;
import com.elementalchess.engine.model.Piece.Color;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchiveTextTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            WHITE_SHORT | WHITE | Короткая, белые | White kingside
            WHITE_LONG  | WHITE | Длинная, белые  | White queenside
            BLACK_SHORT | BLACK | Короткая, чёрные | Black kingside
            BLACK_LONG  | BLACK | Длинная, чёрные  | Black queenside
            """)
    void describesCastlingWingAndSideInBothLanguages(String right, Color side, String russian, String english) {
        var move = new Archive.Ply(1, side, Archive.ActionType.MOVE, "castling=" + right);
        var details = new Archive.Details(null, null, List.of(move), "");

        assertTrue(new ArchiveText(Language.RU).history(details).contains("Рокировка: " + russian));
        assertTrue(new ArchiveText(Language.EN).history(details).contains("Castling: " + english));
    }
}
