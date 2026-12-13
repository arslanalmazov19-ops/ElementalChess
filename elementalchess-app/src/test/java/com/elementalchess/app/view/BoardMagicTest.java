package com.elementalchess.app.view;

import com.elementalchess.app.session.GameSession;
import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.elementalchess.app.MagicUiScenario.at;
import static com.elementalchess.app.MagicUiScenario.frozenPawn;
import static org.junit.jupiter.api.Assertions.*;

class BoardMagicTest {
    @Test
    void shieldAndIceDissolveAtTheSquareThePawnActuallyThawedOn() throws Exception {
        var engine = new GameEngine();
        var before = frozenPawn();
        var pawn = before.readyPosition().pieceIdAt(at("e2")).orElseThrow();
        var thaw = engine.legalAbilityActions(before, pawn).stream()
                .filter(action -> action.target().equals(at("e4"))).findFirst().orElseThrow();
        var after = engine.submit(before, thaw).state();
        assertEquals(Set.of(new BoardMagic.Expired(Kind.FREEZE, at("e2")), new BoardMagic.Expired(Kind.SHIELD, at("e2"))),
                Set.copyOf(BoardMagic.expired(before, after)));
    }

    @Test
    void shieldAndCooldownAreProjectedAndShieldExpiresAfterTwoOpponentTurns() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        play(session, "b1", "c3");
        play(session, "b8", "c6");
        cast(session, "e1", "a2");
        var before = session.state();
        var magic = BoardMagic.from(before);
        assertTrue(magic.walls().isEmpty());
        assertEquals(4, magic.pieces().get(at("e1")).cooldown());
        assertEquals(2, magic.pieces().get(at("a2")).durations().get(Kind.SHIELD));
        assertTrue(magic.accessibleDescription().contains("a2 — щит: 2"));
        play(session, "h7", "h6");
        assertEquals(1, BoardMagic.from(session.state()).pieces().get(at("a2")).durations().get(Kind.SHIELD));
        play(session, "h2", "h3");
        assertTrue(BoardMagic.from(session.state()).pieces().containsKey(at("a2")));
        play(session, "h6", "h5");
        assertFalse(BoardMagic.from(session.state()).pieces().containsKey(at("a2")));
        assertEquals(java.util.List.of(new BoardMagic.Expired(Kind.SHIELD, at("a2"))),
                BoardMagic.expired(before, session.state()));
    }

    @Test
    void shieldMarkerResolvesItsTargetAndCooldownFollowsTheMovingCaster() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        play(session, "b1", "c3");
        play(session, "b8", "c6");
        cast(session, "e1", "e2");
        var before = session.state();
        assertEquals(Set.of(Kind.SHIELD), BoardMagic.from(before).pieces().get(at("e2")).effects());
        play(session, "h7", "h6");
        play(session, "h2", "h3");
        play(session, "h6", "h5");
        cast(session, "e2", "e4");
        assertFalse(BoardMagic.from(session.state()).pieces().containsKey(at("e2")));
        assertEquals(3, BoardMagic.from(session.state()).pieces().get(at("e4")).cooldown());
        session.restart(GameMode.CLASSIC);
        assertEquals(BoardMagic.EMPTY, BoardMagic.from(session.state()));
    }

    @Test
    void collisionProjectsOneStunnedTurnAndRemovesTheConsumedShield() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        play(session, "e2", "e4");
        play(session, "d7", "d5");
        cast(session, "e1", "e4");
        play(session, "d5", "e4");
        var graphics = BoardMagic.from(session.state());
        assertEquals(Set.of(Kind.STUN), graphics.pieces().get(at("d5")).effects());
        assertEquals(1, graphics.pieces().get(at("d5")).durations().get(Kind.STUN));
        assertFalse(graphics.pieces().containsKey(at("e4")));
        play(session, "h2", "h3");
        assertEquals(1, BoardMagic.from(session.state()).pieces().get(at("d5")).durations().get(Kind.STUN));
        play(session, "h7", "h6");
        assertFalse(BoardMagic.from(session.state()).pieces().containsKey(at("d5")));
    }

    @Test
    void freezeShowsOneAffectedTurnAndRestartClearsItsBadge() throws Exception {
        var before = frozenPawn();
        assertEquals(1, BoardMagic.from(before).pieces().get(at("e2")).durations().get(Kind.FREEZE));
        assertTrue(BoardMagic.from(before).accessibleDescription().contains("e2 — заморозка: 1"));
        var result = new GameEngine().submit(before, new Move(at("h1"), at("g1")));
        assertTrue(result.accepted());
        assertFalse(BoardMagic.from(result.state()).pieces().get(at("e2")).effects().contains(Kind.FREEZE));
        assertEquals(BoardMagic.EMPTY, BoardMagic.from(new GameEngine().newGame(GameMode.MAGIC)));
    }

    private static void play(GameSession session, String from, String to) {
        assertTrue(session.submit(new Move(at(from), at(to))).accepted());
    }

    private static void cast(GameSession session, String from, String to) {
        session.select(at(from));
        assertTrue(session.beginAbility());
        assertTrue(session.submit(session.chooseAbilityTarget(at(to)).getFirst()).accepted());
    }
}
