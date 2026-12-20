package com.elementalchess.app.controller;

import com.elementalchess.app.Language;
import com.elementalchess.app.session.GameSession;
import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.Position;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.elementalchess.app.MagicUiScenario.*;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class MagicHistoryTest {
    @Test
    void historyNamesStalemateAlongsideTheDrawScore() throws Exception {
        var engine = new GameEngine();
        var board = new Position(Map.of(at("a8"), new Piece(Type.KING, BLACK), at("c6"), new Piece(Type.KING, WHITE),
                at("b5"), new Piece(Type.QUEEN, WHITE)));
        var newGame = GameEngine.class.getDeclaredMethod("newGame", Position.class);
        newGame.setAccessible(true);
        var before = (GameState) newGame.invoke(engine, board);
        var after = engine.submit(before, new Move(at("b5"), at("b6"))).state();
        assertEquals(Outcome.STALEMATE, after.outcome());
        assertTrue(GameController.formatMove(after.history().getLast(), after).endsWith("пат ½–½"));
    }

    @Test
    void historyFormatsStationaryCastsAndBothJumpLandings() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        for (var turn : TURNS) {
            if (turn.ability() == null) {
                assertTrue(session.submit(new Move(at(turn.from()), at(turn.to()))).accepted());
                continue;
            }
            session.select(at(turn.from()));
            assertTrue(session.beginAbility());
            if (turn.firstLanding() != null) session.chooseAbilityTarget(at(turn.firstLanding()));
            if (turn.followUp() != null) session.chooseAbilityTarget(at(turn.to()));
            assertTrue(session.submit(session.chooseAbilityTarget(at(turn.finalCell())).getFirst()).accepted());
            var state = session.state();
            var line = GameController.formatMove(state.history().getLast(), state);
            assertTrue(line.contains(Language.RU.ability(turn.ability())));
            assertTrue(GameController.formatMove(state.history().getLast(), state, Language.EN)
                    .contains(turn.ability().displayName()));
            String path = turn.from() + (turn.firstLanding() == null ? "" : "→" + turn.firstLanding())
                    + (turn.ability() == com.elementalchess.engine.model.Ability.PIERCING_STRIKE ? "×" : "→") + turn.to();
            assertTrue(line.contains(path), line);
        }
    }

    @Test
    void fireDashPromotionChoosesAnExplicitFigureAndFormatsIt() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        for (String move : new String[]{"a2a4", "a7a6", "a4a5", "b7b6", "a5b6", "b8c6"}) {
            assertTrue(session.submit(new Move(at(move.substring(0, 2)), at(move.substring(2)))).accepted(), move);
        }
        session.select(at("b6"));
        var pawn = session.state().readyPosition().pieceIdAt(at("b6")).orElseThrow();
        assertTrue(session.beginAbility());
        var before = session.state();
        var candidates = session.chooseAbilityTarget(at("b8"));
        assertEquals(4, candidates.size());
        assertSame(before, session.state());
        var knight = candidates.stream().filter(cast -> cast.promotion().orElseThrow() == Type.KNIGHT).findFirst().orElseThrow();
        assertTrue(session.submit(knight).accepted());
        var state = session.state();
        assertEquals(pawn, state.readyPosition().pieceIdAt(at("b8")).orElseThrow());
        assertTrue(GameController.formatMove(state.history().getLast(), state).contains("Огненный рывок b6→b8=Кн"));
        assertTrue(GameController.formatMove(state.history().getLast(), state, Language.EN).contains("Fire Dash b6→b8=N"));
    }
}
