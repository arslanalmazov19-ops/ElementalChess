package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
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
    void pawnCollidingAtPromotionRankStaysAPawnWithoutChoosingPromotion() {
        var start = magicGame("1r5k/P7/8/8/8/8/8/7K w - - 0 1");
        var pawn = id(start, "a7");
        var rook = id(start, "b8");
        var shield = new Effect(SHIELD, BLACK, new Effect.PieceTarget(rook), 0);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1),
                GameMode.MAGIC);
        var attempted = move("a7b8");
        assertEquals(List.of(attempted), ENGINE.legalActions(state).stream().map(GameEngine.MoveOption::move)
                .filter(move -> move.from().equals(attempted.from()) && move.to().equals(attempted.to())).toList());
        reject(state, new Move(square("a7"), square("b8"), Type.QUEEN));
        var after = play(state, attempted);
        assertEquals(Type.PAWN, after.position().pieceAt(square("a7")).orElseThrow().type());
        assertEquals(rook, id(after, "b8"));
        assertTrue(after.readyPosition().magic().affects(Effect.Kind.STUN, pawn));
        assertTrue(after.history().getLast().movement().isEmpty());
    }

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

        var firstReply = play(after, "h7h6");
        assertTrue(firstReply.readyPosition().magic().effects().contains(shield));
        assertEquals(4, firstReply.cooldown(king));
        var secondReply = play(firstReply, "a2a3");
        assertTrue(secondReply.readyPosition().magic().effects().contains(shield));
        var expired = play(secondReply, "h6h5");
        assertEquals(shield.expiresAt(), expired.readyPosition().halfTurn());
        assertTrue(expired.readyPosition().magic().effects().isEmpty());
        assertEquals(List.of(square("a8")), expired.history().getLast().expiredShields());
        assertEquals(3, expired.cooldown(king));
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
    void shieldReboundsOrdinaryCaptureAndStunsThroughTheAttackersNextTurn() {
        var start = magicGame("4r2k/8/8/8/4R3/8/8/K7 w - - 0 1");
        play(start, "a1b1", "e8e4");
        var protectedRook = cast(start, castOn(start, ROYAL_SHIELD, "a1", "e4"));
        assertEquals(id(start, "e4"), id(protectedRook, "e4"));
        var bounced = play(protectedRook, "e8e4");
        assertFalse(bounced.readyPosition().magic().affects(SHIELD, id(start, "e4")));
        assertEquals(id(start, "e8"), id(bounced, "e5"));
        assertEquals(id(start, "e4"), id(bounced, "e4"));
        var impact = bounced.history().getLast();
        assertEquals(move("e8e4"), impact.action());
        assertEquals(Optional.of(move("e8e5")), impact.movement());
        assertTrue(impact.capture().isEmpty());
        var stunnedTurn = play(bounced, "a1b1");
        reject(stunnedTurn, move("e5e4"));
        var after = play(stunnedTurn, "h8h7", "b1a1", "e5e4");
        assertEquals(Optional.of(id(start, "e4")), after.history().getLast().capture().orElseThrow().pieceId());
    }

    @Test
    void aSecondAttackerCanCaptureImmediatelyAfterTheFirstAbsorbedHit() {
        var start = magicGame("4r2k/8/8/8/4R2q/8/8/K7 w - - 0 1");
        var protectedRook = cast(start, castOn(start, ROYAL_SHIELD, "a1", "e4"));
        var first = play(protectedRook, "e8e4");
        assertTrue(first.readyPosition().magic().affects(Effect.Kind.STUN, id(start, "e8")));
        var second = play(first, "a1b1", "h4e4");
        assertEquals(Optional.of(id(start, "e4")), second.history().getLast().capture().orElseThrow().pieceId());
        assertTrue(second.history().getLast().impact().isEmpty());
        assertFalse(second.readyPosition().magic().affects(Effect.Kind.STUN, id(start, "h4")));
    }

    @Test
    void shieldedEnPassantConsumesTheRightAndStunsWithoutMovingThePawn() {
        var start = magicGame("7k/8/8/8/3pP3/8/8/7K b - e3 0 1");
        play(start, "d4e3");
        var effect = new Effect(SHIELD, WHITE, new Effect.PieceTarget(id(start, "e4")), 0);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(5, 6), Map.of(), Set.of(effect)), 1),
                GameMode.MAGIC);
        assertTrue(state.position().enPassant().isPresent());
        assertTrue(MagicRepetitionKey.of(state.readyPosition()).board().enPassant().isPresent());
        var stopped = play(state, "d4e3");
        assertEquals(id(state, "d4"), id(stopped, "d4"));
        assertEquals(id(state, "e4"), id(stopped, "e4"));
        assertTrue(stopped.readyPosition().magic().affects(Effect.Kind.STUN, id(state, "d4")));
        assertFalse(stopped.readyPosition().magic().affects(SHIELD, id(state, "e4")));
        assertTrue(stopped.position().enPassant().isEmpty());
    }

    @Test
    void shieldBlocksDoubleJumpCaptureAtTheSecondLanding() {
        var start = magicGame("1n5k/8/8/4P3/8/8/8/7K w - - 0 1");
        var jump = new AbilityAction(id(start, "b8"), DOUBLE_JUMP, square("e5"), Optional.of(square("c6")),
                Optional.empty());
        cast(play(start, "h1h2"), jump);
        var protectedPawn = cast(start, castOn(start, ROYAL_SHIELD, "h1", "e5"));
        var stopped = cast(protectedPawn, jump);
        assertEquals(id(start, "b8"), id(stopped, "b8"));
        assertEquals(id(start, "e5"), id(stopped, "e5"));
        assertTrue(stopped.readyPosition().magic().affects(Effect.Kind.STUN, jump.caster()));
        assertFalse(stopped.readyPosition().magic().affects(SHIELD, id(start, "e5")));
        assertEquals(4, stopped.cooldown(jump.caster()));
        assertEquals(protectedPawn.mana(BLACK) - 4, stopped.mana(BLACK));
    }

    @Test
    void onlyTheMagicalStationaryCollisionConsumesTheAttackersOwnShield() {
        var start = magicGame("7k/8/8/8/4p3/8/5N2/K7 w - - 0 1");
        var knight = id(start, "f2");
        var shield = new Effect(SHIELD, WHITE, new Effect.PieceTarget(knight), 0);
        var targetShield = new Effect(SHIELD, BLACK, new Effect.PieceTarget(id(start, "e4")), 0);
        var before = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(),
                Set.of(shield, targetShield)), 1), GameMode.MAGIC);
        var collision = play(before, "f2e4");
        assertTrue(collision.readyPosition().magic().affects(SHIELD, knight));
        assertTrue(collision.history().getLast().movement().isEmpty());

        var separate = magicGame("7k/8/8/8/4p3/8/8/KN6 w - - 0 1");
        knight = id(separate, "b1");
        shield = new Effect(SHIELD, WHITE, new Effect.PieceTarget(knight), 0);
        targetShield = new Effect(SHIELD, BLACK, new Effect.PieceTarget(id(separate, "e4")), 0);
        var ready = ENGINE.newGame(withMagic(separate, new MagicState(new Mana(6, 5), Map.of(),
                Set.of(shield, targetShield)), 1), GameMode.MAGIC);
        var jump = new AbilityAction(knight, DOUBLE_JUMP, square("e4"), Optional.of(square("c3")), Optional.empty());
        var repelled = cast(ready, jump);
        assertTrue(repelled.history().getLast().movement().isEmpty());
        assertFalse(repelled.readyPosition().magic().affects(SHIELD, knight));
        assertFalse(repelled.readyPosition().magic().affects(SHIELD, id(ready, "e4")));
        assertNotEquals(MagicRepetitionKey.of(repelled.readyPosition()), MagicRepetitionKey.of(
                withMagic(repelled, repelled.readyPosition().magic().addEffect(shield).orElseThrow(), 2)));
    }
}
