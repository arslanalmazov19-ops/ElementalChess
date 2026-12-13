package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position.EnPassantRight;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.FIRE_DASH;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class FireDashTest {
    private static final String EN_PASSANT = "4k3/8/3p4/8/4P3/8/8/4K3 w - - 13 1";
    private static final String PROMOTION = "7k/8/P7/8/8/8/8/7K w - - 0 1";

    @Test
    void whitePawnCanDashAfterItsOrdinaryAdvance() {
        var before = play(ENGINE.newGame(GameMode.MAGIC), "e2e3", "a7a6");
        var pawn = id(before, "e3");
        var action = dash(before, "e3", "e5");
        assertEquals(List.of(square("e5")), ENGINE.abilityTargets(before, pawn, Optional.empty()));
        assertTrue(ENGINE.abilityIntermediates(before, pawn).isEmpty());
        assertTrue(ENGINE.inspectAbility(before, pawn).orElseThrow().available());

        var after = cast(before, action);
        assertEquals(pawn, id(after, "e5"));
        assertEquals(BLACK, after.position().activeColor());
        assertEquals(before.mana(WHITE) - 2, after.mana(WHITE));
        assertEquals(before.mana(BLACK) + 1, after.mana(BLACK));
        assertEquals(3, after.cooldown(pawn));
        assertEquals(0, after.position().quietHalfTurns());
        assertEquals(before.history().size() + 1, after.history().size());
        var record = after.history().getLast();
        assertEquals(action, record.action());
        assertEquals(move("e3e5"), record.move());
        assertEquals(Optional.of(pawn), record.pieceId());
    }

    @Test
    void blackPawnDashesTowardRankOneAfterAnOrdinaryAdvance() {
        var before = play(ENGINE.newGame(GameMode.MAGIC), "a2a3", "e7e6", "h2h3");
        var after = cast(before, dash(before, "e6", "e4"));
        assertEquals(new Piece(Type.PAWN, BLACK), after.position().pieces().get(square("e4")));
        assertEquals(before.mana(BLACK) - 2, after.mana(BLACK));
        assertEquals(WHITE, after.position().activeColor());
        assertEquals(Optional.of(new EnPassantRight(square("e4"), square("e5"))), after.position().enPassant());
    }

    @Test
    void ordinaryDoubleAdvanceRemainsFreeAndSeparateFromTheCast() {
        var start = ENGINE.newGame(GameMode.MAGIC);
        var ordinary = play(start, "e2e4");
        var magic = cast(start, dash(start, "e2", "e4"));
        assertEquals(ordinary.position().pieces(), magic.position().pieces());
        assertEquals(ordinary.position().enPassant(), magic.position().enPassant());
        assertEquals(start.mana(WHITE), ordinary.mana(WHITE));
        assertEquals(0, ordinary.cooldown(id(ordinary, "e4")));
        assertEquals(move("e2e4"), ordinary.history().getFirst().action());
        assertEquals(start.mana(WHITE) - 2, magic.mana(WHITE));
        assertEquals(3, magic.cooldown(id(magic, "e4")));
    }

    @ParameterizedTest
    @CsvSource({"1, 0, INSUFFICIENT_MANA", "6, 2, COOLDOWN"})
    void resourcesPreventAValidCast(int mana, int cooldown, AbilityStatus.Reason reason) {
        var start = magicGame(EN_PASSANT);
        var pawn = id(start, "e4");
        Map<PieceId, Integer> cooldowns = cooldown == 0 ? Map.of() : Map.of(pawn, cooldown);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(mana, 5), cooldowns, Set.of()), 1), GameMode.MAGIC);
        assertEquals(List.of(reason), ENGINE.inspectAbility(state, pawn).orElseThrow().reasons());
        rejectCast(state, dash(state, "e4", "e6"), ABILITY_UNAVAILABLE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"4k3/8/8/4p3/4P3/8/8/4K3 w - - 0 1", "4k3/8/4p3/8/4P3/8/8/4K3 w - - 0 1"})
    void cannotJumpOverOrCaptureAFigure(String fen) {
        var state = magicGame(fen);
        assertEquals(List.of(AbilityStatus.Reason.NO_LEGAL_TARGETS),
                ENGINE.inspectAbility(state, id(state, "e4")).orElseThrow().reasons());
        rejectCast(state, dash(state, "e4", "e6"), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"e5", "e6"})
    void neitherSquareCanContainAWall(String wall) {
        var start = magicGame(EN_PASSANT);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(expiringWall(wall))), 1), GameMode.MAGIC);
        rejectCast(state, dash(state, "e4", "e6"), ILLEGAL_MOVE);
    }

    @Test
    void frozenPawnCannotUseFireDashButCanChooseSelfThaw() {
        var start = magicGame(EN_PASSANT);
        var pawn = id(start, "e4");
        var freeze = new Effect(Effect.Kind.FREEZE, BLACK, new Effect.PieceTarget(pawn), 0);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(freeze)), 1), GameMode.MAGIC);
        assertEquals(com.elementalchess.engine.model.Ability.SELF_THAW, ENGINE.inspectAbility(state, pawn).orElseThrow().ability());
        rejectCast(state, dash(state, "e4", "e6"), ABILITY_UNAVAILABLE);
    }

    @ParameterizedTest
    @CsvSource({"4k3/4P3/8/8/8/8/8/4K3 w - - 0 1, e7, e8, e9",
            "4k3/8/8/8/8/8/4p3/4K3 b - - 0 1, e2, e1, e0"})
    void offBoardDoubleAdvanceHasNoTarget(String fen, String from, String edge, String outside) {
        var state = magicGame(fen);
        assertTrue(ENGINE.abilityTargets(state, id(state, from), Optional.empty()).isEmpty());
        assertThrows(IndexOutOfBoundsException.class, () -> square(outside));
        rejectCast(state, dash(state, from, edge), ILLEGAL_MOVE);
    }

    @Test
    void cannotOpenADiagonalAttackOnOwnKing() {
        var state = magicGame("k6b/8/8/4P3/8/8/8/K7 w - - 0 1");
        assertTrue(state.checkedKing().isEmpty());
        rejectCast(state, dash(state, "e5", "e7"), ILLEGAL_MOVE);
    }

    @Test
    void grantsImmediateEnPassantAtTheActualNonstandardRank() {
        var before = magicGame(EN_PASSANT);
        var advanced = cast(before, dash(before, "e4", "e6"));
        assertEquals(Optional.of(id(before, "e4")), advanced.readyPosition().enPassantPawn());
        assertEquals(Optional.of(new EnPassantRight(square("e6"), square("e5"))), advanced.position().enPassant());
        assertEquals(0, advanced.position().quietHalfTurns());
        assertEquals(1, advanced.magicRepetitionCount());
        assertEquals(2, advanced.magicRepetitions().size());

        var captured = play(advanced, "d6e5");
        assertTrue(captured.position().pieceAt(square("e6")).isEmpty());
        assertEquals(id(advanced, "d6"), id(captured, "e5"));
        assertEquals(Optional.of(id(before, "e4")), captured.history().getLast().capture().orElseThrow().pieceId());
        assertTrue(captured.position().enPassant().isEmpty());
        assertEquals(0, captured.cooldown(id(before, "e4")));
    }

    @Test
    void enPassantExpiresAfterTheImmediateOpponentAction() {
        var start = magicGame(EN_PASSANT);
        var advanced = cast(start, dash(start, "e4", "e6"));
        var skipped = play(advanced, "e8d8", "e1d1");
        assertTrue(skipped.position().enPassant().isEmpty());
        assertTrue(skipped.readyPosition().enPassantPawn().isEmpty());
        reject(skipped, move("d6e5"));
    }

    @Test
    void shieldedPawnLosesShieldAndGrantsEnPassantRightOnDash() {
        var start = magicGame(EN_PASSANT);
        var pawn = id(start, "e4");
        var shield = new Effect(Effect.Kind.SHIELD, WHITE, new Effect.PieceTarget(pawn), 1);
        var before = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1), GameMode.MAGIC);
        var advanced = cast(before, dash(before, "e4", "e6"));
        assertTrue(advanced.position().enPassant().isPresent());
        assertFalse(advanced.readyPosition().magic().affects(Effect.Kind.SHIELD, pawn));
        assertTrue(MagicRepetitionKey.of(advanced.readyPosition()).board().enPassant().isPresent());
        assertEquals(Optional.of(pawn), play(advanced, "d6e5").history().getLast().capture().orElseThrow().pieceId());
    }

    @ParameterizedTest
    @EnumSource(value = Type.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void promotionIsAtomicKeepsIdentityAndStartsCooldownButDropsShield(Type type) {
        var start = magicGame(PROMOTION);
        var pawn = id(start, "a6");
        var shield = new Effect(Effect.Kind.SHIELD, WHITE, new Effect.PieceTarget(pawn), 1);
        var before = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1), GameMode.MAGIC);
        var action = new AbilityAction(pawn, FIRE_DASH, square("a8"), Optional.empty(), Optional.of(type));
        assertEquals(List.of(square("a8")), ENGINE.abilityTargets(before, pawn, Optional.empty()));
        assertEquals(4, ENGINE.legalAbilityActions(before, pawn).size());
        var after = cast(before, action);
        assertEquals(new Piece(type, WHITE), after.position().pieces().get(square("a8")));
        assertEquals(pawn, id(after, "a8"));
        assertEquals(3, after.cooldown(pawn));
        assertEquals(4, after.mana(WHITE));
        assertEquals(1, after.history().size());
        assertEquals(action, after.history().getFirst().action());
        assertEquals(Optional.of(type), after.history().getFirst().move().promotion());
        assertFalse(after.readyPosition().magic().affects(Effect.Kind.SHIELD, pawn));
        assertTrue(after.position().enPassant().isEmpty());
        var status = ENGINE.inspectAbility(after, pawn).orElseThrow();
        assertEquals(type, status.ability().pieceType());
        assertTrue(status.reasons().contains(AbilityStatus.Reason.COOLDOWN));
    }

    @Test
    void promotionChoiceIsRequiredAndDoesNotAcceptOtherTypes() {
        var start = magicGame(PROMOTION);
        var pawn = id(start, "a6");
        rejectCast(start, dash(start, "a6", "a8"), ILLEGAL_MOVE);
        rejectCast(start, new AbilityAction(pawn, FIRE_DASH, square("a8"), Optional.empty(), Optional.of(Type.KING)), ILLEGAL_MOVE);
        rejectCast(start, new AbilityAction(pawn, FIRE_DASH, square("a8"), Optional.of(square("a7")), Optional.of(Type.QUEEN)),
                ILLEGAL_MOVE);
    }

    @Test
    void promotedKnightUnlocksDoubleJumpAfterThreeOfItsOwnersTurns() {
        var start = magicGame(PROMOTION);
        var pawn = id(start, "a6");
        var promoted = cast(start, new AbilityAction(pawn, FIRE_DASH, square("a8"), Optional.empty(), Optional.of(Type.KNIGHT)));
        var jump = new AbilityAction(pawn, com.elementalchess.engine.model.Ability.DOUBLE_JUMP,
                square("d5"), Optional.of(square("b6")), Optional.empty());
        var ready = play(promoted, "h8h7");
        assertEquals(3, ready.cooldown(pawn));
        rejectCast(ready, jump, ABILITY_UNAVAILABLE);
        ready = play(ready, "h1h2", "h7h8");
        assertEquals(2, ready.cooldown(pawn));
        ready = play(ready, "h2h1", "h8h7");
        assertEquals(1, ready.cooldown(pawn));
        ready = play(ready, "h1h2", "h7h8");
        assertEquals(0, ready.cooldown(pawn));
        assertEquals(pawn, id(cast(ready, jump), "d5"));
    }

    private static AbilityAction dash(GameState state, String from, String target) {
        return new AbilityAction(id(state, from), FIRE_DASH, square(target));
    }
}
