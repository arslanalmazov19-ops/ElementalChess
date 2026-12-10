package com.elementalchess.engine.transition;

import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.model.ReadyPosition;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TurnBoundaryTest {
    @Test
    void freshlyReservedCooldownIsNotTickedOnTheSyntheticCastingTurn() {
        var initial = new GameEngine().newGame().readyPosition();
        var oldId = initial.pieceIdAt(new Square(4, 1)).orElseThrow();
        var caster = initial.pieceIdAt(new Square(6, 0)).orElseThrow();
        var before = new ReadyPosition(initial.board(), initial.pieceIds(), Optional.empty(),
                new MagicState(new Mana(6, 5), Map.of(oldId, 2), Set.of()), 0);

        // Reserve resources for a synthetic candidate without running any ability's board rules.
        var staged = before.magic().reserveCast(Color.WHITE, caster, Ability.DOUBLE_JUMP).orElseThrow();
        var board = new Position(before.board().pieces(), Color.BLACK, before.board().castlingRights(), Optional.empty(), 1);
        var next = TurnTransition.finishTurn(before, board, before.pieceIds(), staged).orElseThrow();
        assertEquals(new Mana(2, 6), next.magic().mana());
        assertEquals(3, next.magic().cooldown(caster));
        assertEquals(1, next.magic().cooldown(oldId));
        assertEquals(0, before.magic().cooldown(caster));

        var afterBlack = TurnTransition.tryMove(next, new Move(new Square(4, 6), new Square(4, 4)))
                .orElseThrow().position();
        assertEquals(3, afterBlack.magic().cooldown(caster));
        assertEquals(new Mana(3, 6), afterBlack.magic().mana());
        var afterWhite = TurnTransition.tryMove(afterBlack, new Move(new Square(6, 0), new Square(5, 2)))
                .orElseThrow().position();
        assertEquals(2, afterWhite.magic().cooldown(caster));
        assertEquals(caster, afterWhite.pieceIdAt(new Square(5, 2)).orElseThrow());
    }
}
