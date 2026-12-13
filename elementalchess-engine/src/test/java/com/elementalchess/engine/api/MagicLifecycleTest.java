package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.Effect.CellTarget;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.Effect.PieceTarget;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.ReadyPosition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class MagicLifecycleTest {
    @ParameterizedTest
    @ValueSource(ints = {1, 3, 4, 5})
    void cooldownBlocksExactlyTheSpecifiedNumberOfOwnerTurns(int turns) {
        var opening = ENGINE.newGame();
        var queen = id(opening, "d1");
        var black = id(opening, "g8");
        var state = seed(opening, new MagicState(new Mana(6, 5), Map.of(queen, turns, black, 2), Set.of()), 0);
        String[] whiteMoves = {"a2a3", "b2b3", "c2c3", "d2d3", "e2e3"};
        String[] blackMoves = {"g8f6", "a7a6", "b7b6", "c7c6", "d7d6"};
        for (int index = 0; index < turns; index++) {
            var before = ENGINE.inspectAbility(state, queen).orElseThrow();
            assertEquals(turns - index, before.remainingCooldown());
            assertTrue(before.reasons().contains(AbilityStatus.Reason.COOLDOWN));

            var afterWhite = play(state, whiteMoves[index]);
            assertEquals(turns - index - 1, afterWhite.cooldown(queen));
            assertEquals(state.cooldown(black), afterWhite.cooldown(black));
            state = play(afterWhite, blackMoves[index]);
            assertEquals(afterWhite.cooldown(queen), state.cooldown(queen));
            assertEquals(Math.max(0, afterWhite.cooldown(black) - 1), state.cooldown(black));
            assertEquals(black, id(state, "f6"));
        }
        assertEquals(0, state.cooldown(queen));
        assertFalse(ENGINE.inspectAbility(state, queen).orElseThrow().reasons().contains(AbilityStatus.Reason.COOLDOWN));
        assertFalse(state.readyPosition().magic().cooldowns().containsKey(queen));
    }

    @Test
    void ordinaryPromotionPreservesCooldownAndTargetIdWithOneOutgoingTick() {
        var opening = game("1r5k/P7/8/8/8/8/8/7K w - - 0 1");
        var pawn = id(opening, "a7");
        // Synthetic lifecycle fixture. A shield created on White's current half-turn would normally
        // require a separate action, so this deliberately isolates preservation on replacement.
        var shield = new Effect(Kind.SHIELD, Color.WHITE, new PieceTarget(pawn), 4);
        var state = seed(opening, new MagicState(new Mana(6, 5), Map.of(pawn, 3), Set.of(shield)), 4);
        var next = play(state, new Move(square("a7"), square("a8"), Type.KNIGHT));
        assertEquals(pawn, id(next, "a8"));
        assertEquals(2, next.cooldown(pawn));
        assertTrue(next.readyPosition().magic().effects().isEmpty());
        assertEquals(3, state.cooldown(pawn));
    }

    @Test
    void aCaptureClearsOnlyTheVictimsCooldownAndTargetedEffects() {
        var opening = game("4k3/8/8/3n4/4P3/8/8/4K3 w - - 0 1");
        var victim = id(opening, "d5");
        var pawn = id(opening, "e4");
        var freeze = new Effect(Kind.FREEZE, Color.WHITE, new PieceTarget(victim), 2);
        var wall = new Effect(Kind.STONE_WALL, Color.WHITE, new CellTarget(square("b3")), 2);
        var magic = new MagicState(new Mana(6, 5), Map.of(victim, 4, pawn, 2), Set.of(freeze, wall));
        var state = seed(opening, magic, 2);
        var next = play(state, "e4d5");
        assertEquals(victim, next.history().getLast().capture().orElseThrow().pieceId().orElseThrow());
        assertEquals(pawn, id(next, "d5"));
        assertEquals(Map.of(pawn, 1), next.readyPosition().magic().cooldowns());
        assertEquals(Set.of(wall), next.readyPosition().magic().effects());
        assertTrue(state.readyPosition().magic().effects().contains(freeze));
    }

    @Test
    void removalOfACasterDoesNotClearAnEffectOnAnotherPieceOrCell() {
        var opening = ENGINE.newGame();
        var caster = id(opening, "c8");
        var freeze = new Effect(Kind.FREEZE, Color.BLACK, new PieceTarget(id(opening, "d2")), 1);
        var wall = new Effect(Kind.STONE_WALL, Color.BLACK, new CellTarget(square("c3")), 1);
        var magic = new MagicState(Mana.initial(), Map.of(caster, 4), Set.of(freeze, wall));
        var afterCapture = magic.removeCaptured(caster);
        assertEquals(Set.of(freeze, wall), afterCapture.effects());
        assertTrue(afterCapture.cooldowns().isEmpty());
        assertEquals(Set.of(freeze, wall), afterCapture.expireAt(2).effects());
        assertTrue(afterCapture.expireAt(3).effects().isEmpty());
    }

    @Test
    void effectsExpireAtTheirIndividualTurnBoundaries() {
        var opening = ENGINE.newGame();
        var target = new PieceTarget(id(opening, "d7"));
        var shield = new Effect(Kind.SHIELD, Color.BLACK, target, 0);
        var wall = new Effect(Kind.STONE_WALL, Color.BLACK, new CellTarget(square("d4")), 0);
        var freeze = new Effect(Kind.FREEZE, Color.WHITE, target, 1);
        var state = seed(opening, new MagicState(new Mana(6, 5), Map.of(), Set.of(shield, wall, freeze)), 1);
        var blackTurn = play(state, "a2a3");

        assertEquals(2, blackTurn.readyPosition().halfTurn());
        assertEquals(Set.of(shield, freeze), blackTurn.readyPosition().magic().effects());
        assertEquals(6, blackTurn.mana(Color.BLACK));
        var whiteTurn = play(blackTurn, "a7a6");
        assertEquals(Set.of(shield), whiteTurn.readyPosition().magic().effects());
        assertTrue(play(whiteTurn, "a3a4").readyPosition().magic().effects().isEmpty());
        assertEquals(6, whiteTurn.mana(Color.WHITE));
        assertEquals(Set.of(shield, wall, freeze), state.readyPosition().magic().effects());
    }

    @Test
    void duplicateSameKindDoesNotRefreshAndCollectionsAreImmutable() {
        var target = new PieceTarget(id(ENGINE.newGame(), "e2"));
        var shield = new Effect(Kind.SHIELD, Color.WHITE, target, 0);
        var magic = MagicState.opening().addEffect(shield).orElseThrow();
        assertTrue(magic.addEffect(new Effect(Kind.SHIELD, Color.WHITE, target, 1)).isEmpty());
        assertEquals(Set.of(shield), magic.effects());
        assertEquals(4, shield.expiresAt());
        assertEquals(2, magic.addEffect(new Effect(Kind.FREEZE, Color.BLACK, target, 1)).orElseThrow().effects().size());
        assertThrows(UnsupportedOperationException.class, () -> magic.effects().clear());
        assertThrows(UnsupportedOperationException.class, () -> magic.cooldowns().clear());
        assertThrows(IllegalArgumentException.class, () -> new MagicState(Mana.initial(), Map.of(target.id(), -1), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new Effect(Kind.STONE_WALL, Color.WHITE, target, 0));
    }

    @Test
    void expiringWallThatExposesTheActingKingRejectsTheWholeCandidate() {
        var opening = game("k3r3/8/8/8/8/8/8/1N2K3 w - - 0 1");
        var knight = id(opening, "b1");
        var wall = new Effect(Kind.STONE_WALL, Color.BLACK, new CellTarget(square("e4")), 0);
        var magic = new MagicState(new Mana(6, 5), Map.of(knight, 3), Set.of(wall));
        var before = seed(opening, magic, 1);
        assertTrue(before.checkedKing().isEmpty());
        assertFalse(destinations(before, "b1").contains("c3"));
        var result = ENGINE.submit(before, move("b1c3"));
        assertEquals(MoveResult.Status.ILLEGAL_MOVE, result.status());
        assertSame(before, result.state());
        assertSame(magic, result.state().readyPosition().magic());
        assertSame(before.history(), result.state().history());
        assertSame(before.repetitions(), result.state().repetitions());
        assertSame(before.magicRepetitions(), result.state().magicRepetitions());

        var safe = play(before, "e1d1");
        assertEquals(2, safe.cooldown(knight));
        assertTrue(safe.readyPosition().magic().effects().isEmpty());
        assertEquals(new Mana(6, 6), safe.readyPosition().magic().mana());
    }

    @Test
    void newGameResetsManaCooldownsEffectsAndBothRepetitionHistories() {
        var initial = ENGINE.newGame();
        var pawn = id(initial, "d2");
        var effect = new Effect(Kind.FREEZE, Color.BLACK, new PieceTarget(pawn), 0);
        var state = seed(initial, new MagicState(new Mana(6, 2), Map.of(pawn, 4), Set.of(effect)), 1);
        var played = play(state, "a2a3");
        assertEquals(3, played.cooldown(pawn));
        assertEquals(2, played.magicRepetitions().size());
        var reset = ENGINE.newGame(com.elementalchess.engine.model.GameMode.MAGIC);
        assertEquals(new Mana(2, 2), reset.readyPosition().magic().mana());
        assertTrue(reset.readyPosition().magic().effects().isEmpty());
        assertTrue(reset.readyPosition().magic().cooldowns().isEmpty());
        assertTrue(reset.history().isEmpty());
        assertEquals(0, reset.readyPosition().halfTurn());
        assertEquals(1, reset.magicRepetitions().size());
        assertEquals(1, reset.repetitions().size());
    }

    static GameState seed(GameState base, MagicState magic, long halfTurn) {
        var ready = base.readyPosition();
        return ENGINE.newGame(new ReadyPosition(ready.board(), ready.pieceIds(), ready.enPassantPawn(), magic, halfTurn), com.elementalchess.engine.model.GameMode.MAGIC);
    }
}
