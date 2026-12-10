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
import static com.elementalchess.engine.model.Ability.DOUBLE_JUMP;
import static com.elementalchess.engine.model.Ability.ROYAL_SHIELD;
import static com.elementalchess.engine.model.Effect.Kind.FREEZE;
import static com.elementalchess.engine.model.Effect.Kind.SHIELD;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class RoyalShieldTest {
    private static final String TARGETS = "R7/7k/8/2Pp4/8/8/P7/K7 w - d6 11 1";

    @Test
    void whiteKingShieldsAcrossTheBoardThroughPiecesAndWallsAndPaysOnce() {
        var start = magicGame(TARGETS);
        var before = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(),
                Set.of(expiringWall("a4"))), 1), GameMode.MAGIC);
        var king = id(before, "a1");
        var rook = id(before, "a8");
        assertEquals(Set.of(square("a2"), square("a8"), square("c5")),
                Set.copyOf(ENGINE.abilityTargets(before, king, Optional.empty())));
        assertTrue(ENGINE.abilityIntermediates(before, king).isEmpty());
        assertTrue(destinations(before, "c5").contains("d6"));
        var action = castOn(before, ROYAL_SHIELD, "a1", "a8");
        var after = cast(before, action);

        assertEquals(before.position().pieces(), after.position().pieces());
        assertEquals(king, id(after, "a1"));
        var shield = new Effect(SHIELD, WHITE, new Effect.PieceTarget(rook), 1);
        assertEquals(Set.of(shield), after.readyPosition().magic().effects());
        assertEquals(BLACK, after.position().activeColor());
        assertEquals(before.readyPosition().halfTurn() + 1, after.readyPosition().halfTurn());
        assertEquals(before.mana(WHITE) - 3, after.mana(WHITE));
        assertEquals(before.mana(BLACK) + 1, after.mana(BLACK));
        assertEquals(4, after.cooldown(king));
        assertEquals(12, after.position().quietHalfTurns());
        assertTrue(after.position().enPassant().isEmpty());
        assertTrue(after.readyPosition().enPassantPawn().isEmpty());
        assertEquals(1, after.history().size());
        var record = after.history().getFirst();
        assertEquals(action, record.action());
        assertEquals(square("a1"), record.origin());
        assertEquals(Optional.of(king), record.pieceId());
        assertTrue(record.movement().isEmpty());

        var expired = play(after, "h7h6");
        assertEquals(shield.expiresAt(), expired.readyPosition().halfTurn());
        assertTrue(expired.readyPosition().magic().effects().isEmpty());
        assertEquals(4, expired.cooldown(king));
    }

    @Test
    void blackCanShieldAFriendlyPieceAcrossTheBoard() {
        var state = magicGame("7k/8/8/8/8/8/7K/r7 b - - 0 1");
        var after = cast(state, castOn(state, ROYAL_SHIELD, "h8", "a1"));
        assertEquals(Set.of(new Effect(SHIELD, BLACK, new Effect.PieceTarget(id(state, "a1")), 0)),
                after.readyPosition().magic().effects());
        assertEquals(state.mana(BLACK) - 3, after.mana(BLACK));
        assertEquals(WHITE, after.position().activeColor());
    }

    @ParameterizedTest
    @ValueSource(strings = {"a1", "h7", "d5", "a4"})
    void cannotShieldEitherKingAnEnemyOrAnEmptySquare(String target) {
        var state = magicGame(TARGETS);
        rejectCast(state, castOn(state, ROYAL_SHIELD, "a1", target), ILLEGAL_MOVE);
    }

    @Test
    void rejectsExtraParameters() {
        var state = magicGame(TARGETS);
        var king = id(state, "a1");
        rejectCast(state, new AbilityAction(king, ROYAL_SHIELD, square("a8"), Optional.of(square("a4")),
                Optional.empty()), ILLEGAL_MOVE);
        rejectCast(state, new AbilityAction(king, ROYAL_SHIELD, square("a8"), Optional.empty(),
                Optional.of(Type.QUEEN)), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @CsvSource({"2, 0, INSUFFICIENT_MANA", "6, 2, COOLDOWN"})
    void unavailableWhenResourcesAreInsufficient(int mana, int cooldown, AbilityStatus.Reason reason) {
        var start = magicGame(TARGETS);
        var king = id(start, "a1");
        Map<PieceId, Integer> cooldowns = cooldown == 0 ? Map.of() : Map.of(king, cooldown);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(mana, 5), cooldowns, Set.of()), 1),
                GameMode.MAGIC);
        assertEquals(List.of(reason), ENGINE.inspectAbility(state, king).orElseThrow().reasons());
        rejectCast(state, castOn(state, ROYAL_SHIELD, "a1", "a8"), ABILITY_UNAVAILABLE);
    }

    @Test
    void aFrozenCasterCannotApplyShieldEvenInASyntheticState() {
        var start = magicGame(TARGETS);
        var king = id(start, "a1");
        var freeze = new Effect(FREEZE, BLACK, new Effect.PieceTarget(king), 0);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(), Set.of(freeze)), 1),
                GameMode.MAGIC);
        assertEquals(List.of(AbilityStatus.Reason.FROZEN), ENGINE.inspectAbility(state, king).orElseThrow().reasons());
        rejectCast(state, castOn(state, ROYAL_SHIELD, "a1", "a8"), ABILITY_UNAVAILABLE);
    }

    @Test
    void shieldingAFriendlyRookCannotResolveCheck() {
        var state = magicGame("k3r3/8/8/8/8/8/8/4K2R w K - 0 1");
        assertEquals(Optional.of(square("e1")), state.checkedKing());
        rejectCast(state, castOn(state, ROYAL_SHIELD, "e1", "h1"), ILLEGAL_MOVE);
    }

    @Test
    void shieldPreventsOrdinaryCaptureUntilExpiry() {
        var start = magicGame("4r2k/8/8/8/4R3/8/8/K7 w - - 0 1");
        play(start, "a1b1", "e8e4");
        var protectedRook = cast(start, castOn(start, ROYAL_SHIELD, "a1", "e4"));
        reject(protectedRook, move("e8e4"));
        assertEquals(id(start, "e4"), id(protectedRook, "e4"));
        play(protectedRook, "h8h7", "a1b1", "e8e4");
    }

    @Test
    void shieldBlocksEnPassantAndSuppressesItsEffectiveRepetitionRight() {
        var start = magicGame("7k/8/8/8/3pP3/8/8/7K b - e3 0 1");
        play(start, "d4e3");
        var effect = new Effect(SHIELD, WHITE, new Effect.PieceTarget(id(start, "e4")), 0);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(5, 6), Map.of(), Set.of(effect)), 1),
                GameMode.MAGIC);
        assertTrue(state.position().enPassant().isPresent());
        assertTrue(MagicRepetitionKey.of(state.readyPosition()).board().enPassant().isEmpty());
        reject(state, move("d4e3"));
    }

    @Test
    void shieldBlocksDoubleJumpCaptureAtTheSecondLanding() {
        var start = magicGame("1n5k/8/8/4P3/8/8/8/7K w - - 0 1");
        var jump = new AbilityAction(id(start, "b8"), DOUBLE_JUMP, square("e5"), Optional.of(square("c6")),
                Optional.empty());
        cast(play(start, "h1h2"), jump);
        var protectedPawn = cast(start, castOn(start, ROYAL_SHIELD, "h1", "e5"));
        rejectCast(protectedPawn, jump, ILLEGAL_MOVE);
    }
}
