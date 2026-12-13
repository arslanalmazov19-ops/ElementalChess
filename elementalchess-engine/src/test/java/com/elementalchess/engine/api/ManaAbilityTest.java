package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.ReadyPosition;
import com.elementalchess.engine.model.PieceId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class ManaAbilityTest {
    @Test
    void startsBothSidesAtTwoWithoutFirstTurnRegeneration() {
        assertEquals(new Mana(2, 2), Mana.initial());
        var initial = ENGINE.newGame(GameMode.MAGIC);
        assertEquals(2, initial.mana(Color.WHITE));
        assertEquals(2, initial.mana(Color.BLACK));
        assertEquals(0, initial.readyPosition().halfTurn());
        assertEquals(1, initial.magicRepetitionCount());

        ENGINE.legalActions(initial);
        ENGINE.inspectAbility(initial, id(initial, "e2"));
        reject(initial, move("e2e5"));
        assertEquals(new Mana(2, 2), initial.readyPosition().magic().mana());
        assertEquals(1, initial.magicRepetitionCount());
        var blackFirst = play(initial, "e2e4");
        assertEquals(new Mana(2, 2), blackFirst.readyPosition().magic().mana());
        var whiteSecond = play(blackFirst, "e7e5");
        assertEquals(new Mana(3, 2), whiteSecond.readyPosition().magic().mana());
        assertEquals(new Mana(3, 3), play(whiteSecond, "g1f3").readyPosition().magic().mana());
    }

    @Test
    void ordinaryMovesRegenerateOnlyTheIncomingSideAndCapAtSix() {
        String[] moves = {"a2a3", "a7a6", "b2b3", "b7b6", "c2c3", "c7c6",
                "d2d3", "d7d6", "e2e3", "e7e6", "g2g3", "g7g6"};
        var state = ENGINE.newGame(GameMode.MAGIC);
        for (int ply = 0; ply < moves.length; ply++) {
            Color outgoing = state.position().activeColor();
            Color incoming = outgoing.opponent();
            var next = play(state, moves[ply]);
            assertEquals(state.mana(outgoing), next.mana(outgoing));
            assertEquals(Math.min(6, state.mana(incoming) + (ply == 0 ? 0 : 1)), next.mana(incoming));
            assertEquals(ply + 1, next.readyPosition().halfTurn());
            state = next;
        }
        assertEquals(new Mana(6, 6), state.readyPosition().magic().mana());
    }

    @Test
    void invalidManaValuesAndNegativeCostsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Mana(-1, 5));
        assertThrows(IllegalArgumentException.class, () -> new Mana(5, 11));
        var mana = new Mana(4, 6);
        assertThrows(IllegalArgumentException.class, () -> mana.spend(Color.WHITE, -1));
        assertTrue(mana.spend(Color.WHITE, 5).isEmpty());
        assertEquals(new Mana(0, 6), mana.spend(Color.WHITE, 4).orElseThrow());
        assertEquals(new Mana(4, 4), mana.spend(Color.BLACK, 2).orElseThrow());
        assertEquals(new Mana(4, 6), mana);
    }

    @ParameterizedTest
    @CsvSource({
            "KING,ROYAL_SHIELD,3,4", "QUEEN,TELEPORTATION,5,5", "ROOK,PIERCING_STRIKE,3,4",
            "BISHOP,ICE_FREEZE,4,4", "KNIGHT,DOUBLE_JUMP,4,4", "PAWN,FIRE_DASH,2,3"
    })
    void abilityCatalogAndCandidateResourcesUseTheSameCost(Type type, Ability ability, int cost, int turns) {
        assertEquals(ability, Ability.forPiece(type));
        assertEquals(type, ability.pieceType());
        assertEquals(cost, ability.manaCost());
        assertEquals(turns, ability.cooldown());

        var caster = new PieceId(1);
        var tooLow = new MagicState(new Mana(cost - 1, 6), Map.of(), Set.of());
        assertTrue(tooLow.reserveCast(Color.WHITE, caster, ability).isEmpty());
        var exact = new MagicState(new Mana(cost, 6), Map.of(), Set.of());
        var staged = exact.reserveCast(Color.WHITE, caster, ability).orElseThrow();
        assertEquals(new Mana(0, 6), staged.mana());
        assertEquals(turns, staged.cooldown(caster));
        assertEquals(0, exact.cooldown(caster));
        assertTrue(new MagicState(new Mana(6, 6), staged.cooldowns(), Set.of())
                .reserveCast(Color.WHITE, caster, ability).isEmpty());
    }

    @Test
    void classicHasNoManaOrAbilitiesAndAnInvalidRequestDoesNotPublishState() {
        var initial = ENGINE.newGame();
        var pawn = id(initial, "e2");
        var status = ENGINE.inspectAbility(initial, pawn).orElseThrow();
        assertEquals(Ability.FIRE_DASH, status.ability());
        assertFalse(status.available());
        assertEquals(Set.of(AbilityStatus.Reason.NOT_IMPLEMENTED), Set.copyOf(status.reasons()));
        var result = ENGINE.submit(initial, new AbilityAction(pawn, Ability.FIRE_DASH, square("e4")));
        assertEquals(MoveResult.Status.ABILITY_UNAVAILABLE, result.status());
        assertSame(initial, result.state());
        assertTrue(initial.history().isEmpty());
        assertEquals(new Mana(0, 0), initial.readyPosition().magic().mana());
        assertTrue(ENGINE.inspectAbility(initial, id(initial, "e7")).orElseThrow().reasons()
                .contains(AbilityStatus.Reason.NOT_IMPLEMENTED));
    }

    @Test
    void inspectionReportsBothInsufficientManaAndPerPieceCooldown() {
        var initial = ENGINE.newGame().readyPosition();
        var caster = initial.pieceIdAt(square("d1")).orElseThrow();
        var seed = new ReadyPosition(initial.board(), initial.pieceIds(), initial.enPassantPawn(),
                new MagicState(new Mana(1, 6), Map.of(caster, 3), Set.of()), 0);
        var state = ENGINE.newGame(seed, GameMode.MAGIC);
        var status = ENGINE.inspectAbility(state, caster).orElseThrow();
        assertEquals(3, status.remainingCooldown());
        assertTrue(status.reasons().contains(AbilityStatus.Reason.INSUFFICIENT_MANA));
        assertTrue(status.reasons().contains(AbilityStatus.Reason.COOLDOWN));
        var result = ENGINE.submit(state, new AbilityAction(caster, status.ability(), square("d3")));
        assertSame(state, result.state());
        assertEquals(1, result.state().mana(Color.WHITE));
        assertEquals(3, result.state().cooldown(caster));
    }
}
