package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.ICE_FREEZE;
import static com.elementalchess.engine.model.Ability.STONE_WALL;
import static com.elementalchess.engine.model.Effect.Kind.FREEZE;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class IceFreezeTest {
    private static final String DIAGONALS = "8/7k/1p3r2/8/3B4/8/1n3p2/K7 w - - 11 1";

    @Test
    void selectsTheFirstEnemyOnEachOfFourDiagonals() {
        var state = magicGame(DIAGONALS);
        var bishop = id(state, "d4");
        assertEquals(Set.of(square("b6"), square("f6"), square("b2"), square("f2")),
                Set.copyOf(ENGINE.abilityTargets(state, bishop, Optional.empty())));
        assertTrue(ENGINE.abilityIntermediates(state, bishop).isEmpty());
        assertEquals(4, ENGINE.legalAbilityActions(state, bishop).size());
    }

    @Test
    void castPaysOnceAndFreezeStopsMovesAndCastsForExactlyOneOpponentTurn() {
        var before = magicGame(DIAGONALS);
        var bishop = id(before, "d4");
        var victim = id(before, "f6");
        var action = castOn(before, ICE_FREEZE, "d4", "f6");
        var after = cast(before, action);
        var freeze = new Effect(FREEZE, WHITE, new Effect.PieceTarget(victim), before.readyPosition().halfTurn());
        assertEquals(before.position().pieces(), after.position().pieces());
        assertEquals(bishop, id(after, "d4"));
        assertEquals(victim, id(after, "f6"));
        assertEquals(Set.of(freeze), after.readyPosition().magic().effects());
        assertEquals(BLACK, after.position().activeColor());
        assertEquals(before.readyPosition().halfTurn() + 1, after.readyPosition().halfTurn());
        assertEquals(before.mana(WHITE) - 4, after.mana(WHITE));
        assertEquals(before.mana(BLACK) + 1, after.mana(BLACK));
        assertEquals(4, after.cooldown(bishop));
        assertEquals(12, after.position().quietHalfTurns());
        assertEquals(1, after.history().size());
        var record = after.history().getFirst();
        assertEquals(action, record.action());
        assertEquals(square("d4"), record.origin());
        assertEquals(Optional.of(bishop), record.pieceId());
        assertTrue(record.movement().isEmpty());
        reject(after, move("f6e6"));
        rejectCast(after, castOn(after, STONE_WALL, "f6", "e6"), ABILITY_UNAVAILABLE);

        var thawed = play(after, "h7h6");
        assertEquals(freeze.expiresAt(), thawed.readyPosition().halfTurn());
        assertTrue(thawed.readyPosition().magic().effects().isEmpty());
        assertEquals(4, thawed.cooldown(bishop));
        var blackReady = play(thawed, "a1b1");
        play(blackReady, "f6e6");
        cast(blackReady, castOn(blackReady, STONE_WALL, "f6", "e6"));
    }

    @Test
    void blackCanFreezeInTheOppositeDirection() {
        var state = magicGame("k7/8/8/4b3/8/2R5/8/7K b - - 0 1");
        var after = cast(state, castOn(state, ICE_FREEZE, "e5", "c3"));
        assertEquals(Set.of(new Effect(FREEZE, BLACK, new Effect.PieceTarget(id(state, "c3")), 0)),
                after.readyPosition().magic().effects());
        assertEquals(state.mana(BLACK) - 4, after.mana(BLACK));
        assertEquals(WHITE, after.position().activeColor());
    }

    @ParameterizedTest
    @ValueSource(strings = {"p", "P"})
    void enemyAndFriendlyPiecesBothBlockFartherTargets(String blocker) {
        var state = magicGame("7k/8/5r2/4" + blocker + "3/3B4/8/8/K7 w - - 0 1");
        rejectCast(state, castOn(state, ICE_FREEZE, "d4", "f6"), ILLEGAL_MOVE);
        var first = castOn(state, ICE_FREEZE, "d4", "e5");
        if (blocker.equals("p")) {
            cast(state, first);
        } else {
            rejectCast(state, first, ILLEGAL_MOVE);
        }
    }

    @Test
    void aWallBlocksTheDiagonalEvenIfItWouldExpireDuringTheCast() {
        var start = magicGame(DIAGONALS);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(),
                Set.of(expiringWall("e5"))), 1), GameMode.MAGIC);
        rejectCast(state, castOn(state, ICE_FREEZE, "d4", "f6"), ILLEGAL_MOVE);
        rejectCast(state, castOn(state, ICE_FREEZE, "d4", "e5"), ILLEGAL_MOVE);
        cast(state, castOn(state, ICE_FREEZE, "d4", "b6"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a1", "d4", "d7", "e5", "f5"})
    void cannotTargetAKingItselfAnEmptyCellOrAnEnemyOutsideTheDiagonal(String target) {
        var state = magicGame("7k/8/8/5p2/3B4/8/8/K7 w - - 0 1");
        rejectCast(state, castOn(state, ICE_FREEZE, "d4", target), ILLEGAL_MOVE);
    }

    @Test
    void cannotFreezeTheEnemyKingOrSpecifyExtraTargetsOrPromotion() {
        var state = magicGame("8/8/5k2/8/3B4/8/1n6/K7 w - - 0 1");
        rejectCast(state, castOn(state, ICE_FREEZE, "d4", "f6"), ILLEGAL_MOVE);
        var bishop = id(state, "d4");
        rejectCast(state, new AbilityAction(bishop, ICE_FREEZE, square("b2"), Optional.of(square("c3")),
                Optional.empty()), ILLEGAL_MOVE);
        rejectCast(state, new AbilityAction(bishop, ICE_FREEZE, square("b2"), Optional.empty(),
                Optional.of(Type.BISHOP)), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @CsvSource({"3, 0, INSUFFICIENT_MANA", "6, 2, COOLDOWN"})
    void unavailableWhenResourcesAreInsufficient(int mana, int cooldown, AbilityStatus.Reason reason) {
        var start = magicGame(DIAGONALS);
        var bishop = id(start, "d4");
        Map<PieceId, Integer> cooldowns = cooldown == 0 ? Map.of() : Map.of(bishop, cooldown);
        var before = ENGINE.newGame(withMagic(start, new MagicState(new Mana(mana, 5), cooldowns, Set.of()), 1),
                GameMode.MAGIC);
        assertEquals(List.of(reason), ENGINE.inspectAbility(before, bishop).orElseThrow().reasons());
        rejectCast(before, castOn(before, ICE_FREEZE, "d4", "f6"), ABILITY_UNAVAILABLE);
    }

    @Test
    void frozenBishopCannotUseIceFreeze() {
        var start = magicGame(DIAGONALS);
        var bishop = id(start, "d4");
        var frozen = new Effect(FREEZE, BLACK, new Effect.PieceTarget(bishop), 0);
        var before = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(), Set.of(frozen)), 1),
                GameMode.MAGIC);
        assertEquals(List.of(AbilityStatus.Reason.FROZEN), ENGINE.inspectAbility(before, bishop).orElseThrow().reasons());
        rejectCast(before, castOn(before, ICE_FREEZE, "d4", "f6"), ABILITY_UNAVAILABLE);
    }

    @Test
    void freezingTheCheckingRookCannotRemoveItsAttack() {
        var state = magicGame("k7/8/8/8/4r3/8/8/1B2K3 w - - 0 1");
        assertEquals(Optional.of(square("e1")), state.checkedKing());
        rejectCast(state, castOn(state, ICE_FREEZE, "b1", "e4"), ILLEGAL_MOVE);
        play(state, "b1e4");
    }
}
