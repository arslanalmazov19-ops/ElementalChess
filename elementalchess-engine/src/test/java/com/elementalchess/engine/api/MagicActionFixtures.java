package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.ReadyPosition;

import static com.elementalchess.engine.api.ChessFixtures.ENGINE;
import static com.elementalchess.engine.api.ChessFixtures.id;
import static com.elementalchess.engine.api.ChessFixtures.position;
import static com.elementalchess.engine.api.ChessFixtures.square;
import static com.elementalchess.engine.model.Ability.STONE_WALL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MagicActionFixtures {
    private MagicActionFixtures() {
    }

    static GameState magicGame(String fen) {
        return ENGINE.newGame(ReadyPosition.start(position(fen)), GameMode.MAGIC);
    }

    static ReadyPosition withMagic(GameState state, MagicState magic, long halfTurn) {
        var ready = state.readyPosition();
        return new ReadyPosition(ready.board(), ready.pieceIds(), ready.enPassantPawn(), magic, halfTurn);
    }

    static Effect expiringWall(String at) {
        return new Effect(Effect.Kind.STONE_WALL, Color.BLACK, new Effect.CellTarget(square(at)), 0);
    }

    static AbilityAction wall(GameState state, String from, String target) {
        return new AbilityAction(id(state, from), STONE_WALL, square(target));
    }

    static AbilityAction castOn(GameState state, Ability ability, String from, String target) {
        return new AbilityAction(id(state, from), ability, square(target));
    }

    static GameState cast(GameState before, AbilityAction action) {
        assertTrue(ENGINE.allLegalActions(before).contains(action), () -> "Missing legal action " + action);
        var result = ENGINE.submit(before, action);
        assertTrue(result.accepted(), () -> "Expected legal action " + action + ": " + result.status());
        return result.state();
    }

    static void rejectCast(GameState before, AbilityAction action, MoveResult.Status expected) {
        assertFalse(ENGINE.allLegalActions(before).contains(action));
        var result = ENGINE.submit(before, action);
        assertEquals(expected, result.status());
        assertSame(before, result.state());
        assertSame(before.readyPosition(), result.state().readyPosition());
        assertSame(before.history(), result.state().history());
        assertSame(before.repetitions(), result.state().repetitions());
        assertSame(before.magicRepetitions(), result.state().magicRepetitions());
    }
}
