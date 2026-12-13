package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position.Square;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.DOUBLE_JUMP;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class DoubleJumpTest {
    private static final String POSITION = "4k3/8/8/8/8/8/8/1N2K3 w - - 11 1";
    private static final String CAPTURE = "4k3/8/8/8/4p3/8/8/1N2K3 w - - 11 1";

    @Test
    void twoWhiteJumpsCommitOneTurnAndClearTheOldEnPassantRight() {
        var before = magicGame("4k3/8/8/3Pp3/8/8/8/1N2K3 w - e6 11 1");
        var knight = id(before, "b1");
        var action = jump(before, "b1", "c3", "e4");
        assertTrue(destinations(before, "d5").contains("e6"));
        assertTrue(ENGINE.abilityIntermediates(before, knight).contains(square("c3")));
        assertTrue(ENGINE.abilityTargets(before, knight, Optional.of(square("c3"))).contains(square("e4")));
        assertTrue(ENGINE.abilityTargets(before, knight, Optional.empty()).isEmpty());
        var after = cast(before, action);

        assertEquals(BLACK, after.position().activeColor());
        assertEquals(before.readyPosition().halfTurn() + 1, after.readyPosition().halfTurn());
        assertEquals(before.mana(WHITE) - 4, after.mana(WHITE));
        assertEquals(before.mana(BLACK), after.mana(BLACK));
        assertEquals(4, after.cooldown(knight));
        assertEquals(12, after.position().quietHalfTurns());
        assertEquals(knight, id(after, "e4"));
        assertTrue(after.position().pieceAt(square("b1")).isEmpty());
        assertTrue(after.position().pieceAt(square("c3")).isEmpty());
        assertTrue(after.position().enPassant().isEmpty());
        assertTrue(after.readyPosition().enPassantPawn().isEmpty());
        assertEquals(1, after.history().size());
        assertEquals(2, after.magicRepetitions().size());
        var record = after.history().getFirst();
        assertEquals(action, record.action());
        assertEquals(move("b1e4"), record.move());
        assertEquals(Optional.of(knight), record.pieceId());
    }

    @Test
    void blackKnightCanJumpTwiceAndPaysItsOwnMana() {
        var before = magicGame("1n2k3/8/8/8/8/8/8/4K3 b - - 0 1");
        var after = cast(before, jump(before, "b8", "c6", "e5"));
        assertEquals(new Piece(Type.KNIGHT, BLACK), after.position().pieces().get(square("e5")));
        assertEquals(before.mana(BLACK) - 4, after.mana(BLACK));
        assertEquals(WHITE, after.position().activeColor());
    }

    @Test
    void generatorCoversAllEightDirectionsForEachLanding() {
        var state = magicGame("k7/8/8/8/3N4/8/8/7K w - - 0 1");
        var from = square("d4");
        var moves = ENGINE.legalAbilityActions(state, id(state, "d4"));
        var expected = Set.of(new Offset(1, 2), new Offset(1, -2), new Offset(-1, 2), new Offset(-1, -2),
                new Offset(2, 1), new Offset(2, -1), new Offset(-2, 1), new Offset(-2, -1));
        assertEquals(expected, moves.stream().map(move -> offset(from, move.intermediate().orElseThrow()))
                .collect(Collectors.toSet()));
        assertEquals(expected, moves.stream().map(move -> offset(move.intermediate().orElseThrow(), move.target()))
                .collect(Collectors.toSet()));
        assertTrue(moves.stream().allMatch(move -> ENGINE.submit(state, move).accepted()));
    }

    @ParameterizedTest
    @CsvSource({"b2, e4", "c3, c4", "c3, b1"})
    void badFirstOrSecondGeometryAndReturnToOriginAreAtomicFailures(String middle, String target) {
        var state = magicGame(POSITION);
        rejectCast(state, jump(state, "b1", middle, target), ILLEGAL_MOVE);
    }

    @Test
    void bothLandingSquaresMustBeOnBoardAndFirstLandingMustBeExplicit() {
        var state = magicGame(POSITION);
        var knight = id(state, "b1");
        assertEquals(Set.of(square("a3"), square("c3"), square("d2")),
                Set.copyOf(ENGINE.abilityIntermediates(state, knight)));
        assertEquals(Set.of(square("b5"), square("c2"), square("c4")),
                Set.copyOf(ENGINE.abilityTargets(state, knight, Optional.of(square("a3")))));
        assertThrows(IndexOutOfBoundsException.class, () -> new Square(-1, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> new Square(2, 8));
        rejectCast(state, new AbilityAction(knight, DOUBLE_JUMP, square("e4")), ILLEGAL_MOVE);
        rejectCast(state, new AbilityAction(knight, DOUBLE_JUMP, square("e4"),
                Optional.of(square("c3")), Optional.of(Type.QUEEN)), ILLEGAL_MOVE);
    }

    @Test
    void captureOnSecondLandingRemovesOnlyTheVictimsState() {
        var start = magicGame(CAPTURE);
        var victim = id(start, "e4");
        var freeze = new Effect(Effect.Kind.FREEZE, WHITE, new Effect.PieceTarget(victim), 1);
        var before = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(victim, 2), Set.of(freeze)), 1), GameMode.MAGIC);
        var after = cast(before, jump(before, "b1", "c3", "e4"));
        assertEquals(id(before, "b1"), id(after, "e4"));
        assertTrue(after.readyPosition().squareOf(victim).isEmpty());
        assertFalse(after.readyPosition().magic().affects(Effect.Kind.FREEZE, victim));
        assertEquals(0, after.cooldown(victim));
        assertEquals(0, after.position().quietHalfTurns());
        var taken = after.history().getFirst().capture().orElseThrow();
        assertEquals(square("e4"), taken.square());
        assertEquals(Optional.of(victim), taken.pieceId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"4k3/8/8/8/8/2p5/8/1N2K3 w - - 0 1", "4k3/8/8/8/8/2P5/8/1N2K3 w - - 0 1",
            "4k3/8/8/8/4P3/8/8/1N2K3 w - - 0 1", "8/8/8/8/4k3/8/8/1N2K3 w - - 0 1"})
    void cannotCaptureOnFirstLandingOrCaptureAnAllyOrKingOnSecond(String fen) {
        var state = magicGame(fen);
        rejectCast(state, jump(state, "b1", "c3", "e4"), ILLEGAL_MOVE);
    }

    @Test
    void shieldedSecondLandingReturnsKnightToOriginAndStunsIt() {
        var start = magicGame(CAPTURE);
        var shield = new Effect(Effect.Kind.SHIELD, BLACK, new Effect.PieceTarget(id(start, "e4")), 0);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1), GameMode.MAGIC);
        var after = cast(state, jump(state, "b1", "c3", "e4"));
        assertEquals(id(state, "b1"), id(after, "b1"));
        assertEquals(id(state, "e4"), id(after, "e4"));
        assertTrue(after.readyPosition().magic().affects(Effect.Kind.STUN, id(state, "b1")));
        assertEquals(2, after.mana(WHITE));
        assertEquals(4, after.cooldown(id(state, "b1")));
    }

    @Test
    void capturingAnOriginalRookRemovesItsCastlingRight() {
        var before = magicGame("4k3/8/8/8/3n4/8/8/R3K3 b Q - 0 1");
        var after = cast(before, jump(before, "d4", "b3", "a1"));
        assertTrue(before.position().castlingRights().contains(CastlingRight.WHITE_LONG));
        assertFalse(after.position().castlingRights().contains(CastlingRight.WHITE_LONG));
    }

    @Test
    void jumpsOverWallsAndPiecesBetweenTheLandings() {
        var start = magicGame("4k3/8/8/8/2p5/8/8/1N2K3 w - - 0 1");
        var before = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(expiringWall("b2"))), 1), GameMode.MAGIC);
        var after = cast(before, jump(before, "b1", "c3", "e4"));
        assertEquals(id(before, "c4"), id(after, "c4"));
        assertEquals(id(before, "b1"), id(after, "e4"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"c3", "e4"})
    void cannotLandOnAWallDuringEitherJump(String wall) {
        var start = magicGame(POSITION);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(expiringWall(wall))), 1), GameMode.MAGIC);
        rejectCast(state, jump(state, "b1", "c3", "e4"), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @CsvSource({"3, 0, INSUFFICIENT_MANA", "6, 2, COOLDOWN"})
    void resourcesPreventAValidCast(int mana, int cooldown, AbilityStatus.Reason reason) {
        var start = magicGame(POSITION);
        var knight = id(start, "b1");
        Map<PieceId, Integer> cooldowns = cooldown == 0 ? Map.of() : Map.of(knight, cooldown);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(mana, 5), cooldowns, Set.of()), 1), GameMode.MAGIC);
        assertEquals(List.of(reason), ENGINE.inspectAbility(state, knight).orElseThrow().reasons());
        rejectCast(state, jump(state, "b1", "c3", "e4"), ABILITY_UNAVAILABLE);
    }

    @Test
    void frozenKnightCannotCast() {
        var start = magicGame(POSITION);
        var knight = id(start, "b1");
        var freeze = new Effect(Effect.Kind.FREEZE, BLACK, new Effect.PieceTarget(knight), 0);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(freeze)), 1), GameMode.MAGIC);
        assertEquals(List.of(AbilityStatus.Reason.FROZEN), ENGINE.inspectAbility(state, knight).orElseThrow().reasons());
        rejectCast(state, jump(state, "b1", "c3", "e4"), ABILITY_UNAVAILABLE);
    }

    @Test
    void firstLandingMustProtectKingEvenIfSecondLandingWouldRestoreTheBlock() {
        var state = magicGame("k3r3/8/8/8/8/8/4N3/4K3 w - - 0 1");
        assertTrue(state.checkedKing().isEmpty());
        rejectCast(state, jump(state, "e2", "c3", "e4"), ILLEGAL_MOVE);
    }

    @Test
    void secondLandingMustProtectKingEvenIfFirstLandingBlockedTheCheck() {
        var state = magicGame("k3r3/8/8/8/8/2N5/8/4K3 w - - 0 1");
        assertEquals(Optional.of(square("e1")), state.checkedKing());
        assertTrue(destinations(state, "c3").contains("e4"));
        rejectCast(state, jump(state, "c3", "e4", "g5"), ILLEGAL_MOVE);
    }

    @Test
    void expiringWallCannotLeaveKingInCheckAfterTheSecondLanding() {
        var start = magicGame("k3r3/8/8/8/8/8/8/4K1N1 w - - 0 1");
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(expiringWall("e4"))), 1), GameMode.MAGIC);
        rejectCast(state, jump(state, "g1", "f3", "h4"), ILLEGAL_MOVE);
        var after = cast(state, jump(state, "g1", "f3", "e5"));
        assertTrue(after.readyPosition().magic().walls().isEmpty());
    }

    private static Offset offset(Square from, Square to) {
        return new Offset(to.file() - from.file(), to.rank() - from.rank());
    }

    private static AbilityAction jump(GameState state, String from, String middle, String target) {
        return new AbilityAction(id(state, from), DOUBLE_JUMP, square(target), Optional.of(square(middle)), Optional.empty());
    }

    private record Offset(int file, int rank) {
    }
}
