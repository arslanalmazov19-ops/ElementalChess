package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Position.EnPassantRight;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.*;
import static com.elementalchess.engine.model.Ability.*;
import static com.elementalchess.engine.model.Effect.Kind.*;
import static com.elementalchess.engine.model.Piece.Color.*;
import static org.junit.jupiter.api.Assertions.*;

class SelfThawTest {
    @ParameterizedTest
    @CsvSource({"e2, e2", "e2, e3", "e2, e4"})
    void eachChoiceIsOneAtomicActionThatKeepsThePawnIdentity(String from, String to) {
        var start = magicGame("7k/8/8/8/3p4/8/4P3/K7 w - - 12 1");
        var state = frozen(start, from, 2, 0, Set.of());
        var pawn = id(state, from);
        assertEquals(SELF_THAW, ENGINE.inspectAbility(state, pawn).orElseThrow().ability());
        assertTrue(ENGINE.inspectAbility(state, pawn).orElseThrow().available());
        assertEquals(Set.of(square("e2"), square("e3"), square("e4")),
                Set.copyOf(ENGINE.abilityTargets(state, pawn, Optional.empty())));
        var after = cast(state, castOn(state, SELF_THAW, from, to));
        assertEquals(0, after.mana(WHITE));
        assertEquals(6, after.mana(BLACK));
        assertEquals(3, after.cooldown(pawn));
        assertEquals(pawn, id(after, to));
        assertFalse(after.readyPosition().magic().affects(FREEZE, pawn));
        assertEquals(BLACK, after.position().activeColor());
        assertEquals(state.readyPosition().halfTurn() + 1, after.readyPosition().halfTurn());
        assertEquals(1, after.history().size());
        assertEquals(!from.equals(to), after.history().getLast().movement().isPresent());
        assertEquals(from.equals(to) ? 13 : 0, after.position().quietHalfTurns());
        if (to.equals("e4")) {
            assertEquals(Optional.of(new EnPassantRight(square("e4"), square("e3"))), after.position().enPassant());
            assertEquals(Optional.of(pawn), play(after, "d4e3").history().getLast().capture().orElseThrow().pieceId());
        } else {
            assertTrue(after.position().enPassant().isEmpty());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "7k/8/8/8/4P3/8/8/K7 w - - 0 1, e4, e6",
            "7k/8/8/8/4n3/8/4P3/K7 w - - 0 1, e2, e4",
            "7k/8/8/8/8/4n3/4P3/K7 w - - 0 1, e2, e4",
            "7k/8/8/8/8/3n4/4P3/K7 w - - 0 1, e2, d3",
            "7k/8/8/8/8/4n3/4P3/K7 w - - 0 1, e2, e3"})
    void rejectsNonOrdinaryOrBlockedMovementWithCompleteRollback(String fen, String from, String to) {
        var state = frozen(magicGame(fen), from, 6, 0, Set.of());
        rejectCast(state, castOn(state, SELF_THAW, from, to), ILLEGAL_MOVE);
        assertTrue(state.readyPosition().magic().affects(FREEZE, id(state, from)));
        assertTrue(state.history().isEmpty());
        assertEquals(1, state.magicRepetitionCount());
        cast(state, castOn(state, SELF_THAW, from, from));
    }

    @ParameterizedTest
    @CsvSource({"1, 0, INSUFFICIENT_MANA", "6, 1, COOLDOWN"})
    void resourcesStillApply(int mana, int cooldown, AbilityStatus.Reason reason) {
        var state = frozen(magicGame("7k/8/8/8/4P3/8/8/K7 w - - 0 1"), "e4", mana, cooldown, Set.of());
        assertEquals(List.of(reason), ENGINE.inspectAbility(state, id(state, "e4")).orElseThrow().reasons());
        rejectCast(state, castOn(state, SELF_THAW, "e4", "e4"), ABILITY_UNAVAILABLE);
    }

    @Test
    void aStunnedPawnCannotThawEvenIfAlsoFrozen() {
        var start = magicGame("7k/8/8/8/4P3/8/8/K7 w - - 0 1");
        var stun = effect(start, STUN, BLACK, "e4", 1);
        var state = frozen(start, "e4", 6, 0, Set.of(stun));
        assertEquals(List.of(AbilityStatus.Reason.STUNNED), ENGINE.inspectAbility(state, id(state, "e4")).orElseThrow().reasons());
        rejectCast(state, castOn(state, SELF_THAW, "e4", "e4"), ABILITY_UNAVAILABLE);
        var onlyStun = seed(start, "e4", 6, 0, Set.of(stun));
        rejectCast(onlyStun, castOn(onlyStun, SELF_THAW, "e4", "e4"), ABILITY_UNAVAILABLE);
        rejectCast(start, castOn(start, SELF_THAW, "e4", "e4"), ILLEGAL_MOVE);
    }

    @Test
    void stationaryThawConsumesOwnShieldAndLeavesNearbyIceOnBothSides() {
        var start = magicGame("7k/8/8/4p3/3PPp2/3P4/8/K7 w - - 0 1");
        var neighbors = Set.of(effect(start, FREEZE, WHITE, "e5", 1), effect(start, FREEZE, WHITE, "f4", 1),
                effect(start, FREEZE, BLACK, "d4", 1), effect(start, FREEZE, BLACK, "d3", 1));
        var effects = new HashSet<>(neighbors);
        effects.add(effect(start, SHIELD, WHITE, "e4", 0));
        var state = frozen(start, "e4", 6, 0, effects);
        rejectCast(state, castOn(state, SELF_THAW, "e4", "e5"), ILLEGAL_MOVE);
        assertTrue(state.readyPosition().magic().affects(SHIELD, id(state, "e4")));
        var after = cast(state, castOn(state, SELF_THAW, "e4", "e4"));
        assertEquals(neighbors, after.readyPosition().magic().effects());
        assertTrue(after.history().getLast().expiredShields().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Piece.Type.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void thawCanPromoteWithEachChoiceAndCarriesItsNewCooldown(Piece.Type promotion) {
        var state = frozen(magicGame("7k/P7/8/8/8/8/8/K7 w - - 0 1"), "a7", 6, 0, Set.of());
        var pawn = id(state, "a7");
        var action = new AbilityAction(pawn, SELF_THAW, square("a8"), Optional.empty(), Optional.of(promotion));
        rejectCast(state, castOn(state, SELF_THAW, "a7", "a8"), ILLEGAL_MOVE);
        var after = cast(state, action);
        assertEquals(new Piece(promotion, WHITE), after.position().pieces().get(square("a8")));
        assertEquals(pawn, id(after, "a8"));
        assertEquals(3, after.cooldown(pawn));
        assertTrue(after.position().enPassant().isEmpty());
    }

    @Test
    void thawingCannotLeaveTheKingInCheckButForwardMovementMayBlockCheck() {
        var state = frozen(magicGame("7k/8/8/8/r3K3/8/3P4/8 w - - 0 1"), "d2", 6, 0, Set.of());
        assertEquals(Optional.of(square("e4")), state.checkedKing());
        rejectCast(state, castOn(state, SELF_THAW, "d2", "d2"), ILLEGAL_MOVE);
        rejectCast(state, castOn(state, SELF_THAW, "d2", "d3"), ILLEGAL_MOVE);
        var candidate = castOn(state, SELF_THAW, "d2", "d4");
        assertEquals(List.of(candidate), ENGINE.legalAbilityActions(state, id(state, "d2")));
        cast(state, candidate);
    }

    private static GameState frozen(GameState start, String from, int mana, int cooldown, Set<Effect> extra) {
        var effects = new HashSet<>(extra);
        effects.add(effect(start, FREEZE, BLACK, from, 0));
        return seed(start, from, mana, cooldown, effects);
    }

    private static GameState seed(GameState start, String from, int mana, int cooldown, Set<Effect> effects) {
        var cooldowns = cooldown == 0 ? Map.<com.elementalchess.engine.model.PieceId, Integer>of()
                : Map.of(id(start, from), cooldown);
        return ENGINE.newGame(withMagic(start, new MagicState(new Mana(mana, 5), cooldowns, effects), 1), GameMode.MAGIC);
    }

    private static Effect effect(GameState state, Effect.Kind kind, Piece.Color by, String square, long turn) {
        return new Effect(kind, by, new Effect.PieceTarget(id(state, square)), turn);
    }
}
