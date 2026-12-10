package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.rules.OrdinaryMoves;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.elementalchess.engine.api.ChessFixtures.ENGINE;
import static com.elementalchess.engine.api.ChessFixtures.game;
import static com.elementalchess.engine.api.ChessFixtures.position;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerftTest {
    private static final String KIWIPETE =
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";

    @ParameterizedTest(name = "initial depth {0}: {1}")
    @CsvSource({"1, 20", "2, 400", "3, 8902", "4, 197281", "5, 4865609"})
    void initialPosition(int depth, long expected) {
        assertEquals(expected, perft(ENGINE.initialPosition(), depth));
    }

    @ParameterizedTest(name = "Kiwipete depth {0}: {1}")
    @CsvSource({"1, 48", "2, 2039", "3, 97862", "4, 4085603"})
    void kiwipete(int depth, long expected) {
        assertEquals(expected, perft(position(KIWIPETE), depth));
    }

    @Test
    void perftIgnoresAutomaticDraws() {
        var drawn = game("4k3/8/8/8/8/8/8/4K3 w - - 0 1");
        assertEquals(Outcome.BARE_KINGS, drawn.outcome());
        assertTrue(ENGINE.legalActions(drawn).isEmpty());
        assertEquals(5, perft(drawn.position(), 1));
    }

    private static long perft(Position position, int depth) {
        if (depth == 1) {
            return OrdinaryMoves.legalMoves(position).count();
        }
        return OrdinaryMoves.legalMoves(position)
                .mapToLong(transition -> perft(transition.position(), depth - 1))
                .sum();
    }
}
