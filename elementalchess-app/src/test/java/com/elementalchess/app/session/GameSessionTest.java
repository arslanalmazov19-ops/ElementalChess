package com.elementalchess.app.session;

import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position.Square;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameSessionTest {
    private static final Square E2 = new Square(4, 1);
    private static final Square E4 = new Square(4, 3);
    private static final Square E7 = new Square(4, 6);

    @Test
    void dragSelectsOnlyTheActiveSideWithoutChangingTheGame() {
        var session = new GameSession();
        var before = session.state();
        assertFalse(session.selectForDrag(E7));
        assertFalse(session.selectForDrag(E4));

        session.select(E2);
        assertTrue(session.selectForDrag(E2));
        assertEquals(E2, session.selected());
        assertEquals(2, session.selectedMoves().size());
        assertSame(before, session.state());
    }

    @Test
    void rejectedDropAndRepeatedSubmissionCannotCommitExtraTurns() {
        var session = new GameSession();
        var before = session.state();
        assertTrue(session.selectForDrag(E2));
        assertFalse(session.submit(new Move(E2, E7)).accepted());
        assertSame(before, session.state());

        Move move = new Move(E2, E4);
        assertTrue(session.submit(move).accepted());
        var after = session.state();
        assertFalse(session.submit(move).accepted());
        assertSame(after, session.state());
        assertEquals(1, after.history().size());
        assertEquals(Color.BLACK, after.position().activeColor());
    }

    @Test
    void selectionAndCancellationDoNotRegenerateEitherPlayersMana() {
        var session = new GameSession();
        var initial = session.state();
        session.select(E2);
        assertEquals(E2, session.selected());
        session.select(E2);
        assertSame(initial, session.state());
        assertEquals(6, session.state().mana(Color.WHITE));
        assertEquals(5, session.state().mana(Color.BLACK));
        assertEquals(0, session.state().readyPosition().halfTurn());
    }
}
