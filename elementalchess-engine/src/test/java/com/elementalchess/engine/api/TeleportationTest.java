package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position.Square;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.TELEPORTATION;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class TeleportationTest {
    private static final String CENTER = "8/7k/8/8/3Q4/8/8/K7 w - - 11 1";

    @Test
    void generatesExactlyTheTwoChebyshevRings() {
        var state = magicGame(CENTER);
        var queen = id(state, "d4");
        Set<Square> expected = new HashSet<>();
        for (int file = 1; file <= 5; file++) {
            for (int rank = 1; rank <= 5; rank++) {
                expected.add(new Square(file, rank));
            }
        }
        expected.remove(square("d4"));
        assertEquals(expected, Set.copyOf(ENGINE.abilityTargets(state, queen, Optional.empty())));
        assertTrue(ENGINE.abilityIntermediates(state, queen).isEmpty());
        var actions = ENGINE.legalAbilityActions(state, queen);
        assertEquals(24, actions.size());
        assertTrue(actions.stream().allMatch(action -> ENGINE.submit(state, action).accepted()));
    }

    @Test
    void blackQueenCanCastFromACornerAndTargetsStayOnBoard() {
        var state = magicGame("q6k/8/8/8/8/8/7K/8 b - - 0 1");
        var queen = id(state, "a8");
        assertEquals(Set.of("b8", "c8", "a7", "b7", "c7", "a6", "b6", "c6"),
                ENGINE.abilityTargets(state, queen, Optional.empty()).stream()
                        .map(Square::notation).collect(Collectors.toSet()));
        assertThrows(IndexOutOfBoundsException.class, () -> square("a9"));
        var after = cast(state, teleport(state, "a8", "c6"));
        assertEquals(queen, id(after, "c6"));
        assertEquals(WHITE, after.position().activeColor());
        assertEquals(state.mana(BLACK) - 5, after.mana(BLACK));
    }

    @Test
    void teleportClearsEnPassantAndCommitsExactlyOneTurnWithShieldAndIdentityPreserved() {
        var start = magicGame("8/7k/8/2Pp4/3Q4/8/8/K7 w - d6 11 1");
        var queen = id(start, "d4");
        var shield = new Effect(Effect.Kind.SHIELD, WHITE, new Effect.PieceTarget(queen), 1);
        var before = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1), GameMode.MAGIC);
        var request = teleport(before, "d4", "f5");
        assertTrue(destinations(before, "c5").contains("d6"));
        var after = cast(before, request);

        assertEquals(queen, id(after, "f5"));
        assertTrue(after.position().pieceAt(square("d4")).isEmpty());
        assertEquals(Set.of(shield), after.readyPosition().magic().effects());
        assertEquals(before.mana(WHITE) - 5, after.mana(WHITE));
        assertEquals(before.mana(BLACK) + 1, after.mana(BLACK));
        assertEquals(5, after.cooldown(queen));
        assertEquals(BLACK, after.position().activeColor());
        assertEquals(before.readyPosition().halfTurn() + 1, after.readyPosition().halfTurn());
        assertEquals(12, after.position().quietHalfTurns());
        assertTrue(after.position().enPassant().isEmpty());
        assertTrue(after.readyPosition().enPassantPawn().isEmpty());
        assertEquals(2, after.magicRepetitions().size());
        assertEquals(1, after.history().size());
        var record = after.history().getFirst();
        assertEquals(request, record.action());
        assertEquals(square("d4"), record.origin());
        assertEquals(Optional.of(move("d4f5")), record.movement());
        assertTrue(record.capture().isEmpty());
    }

    @Test
    void mayCrossAPieceOrAWallButCannotLandOnEither() {
        var start = magicGame("8/7k/8/3P4/3Q4/8/8/K7 w - - 0 1");
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(),
                Set.of(expiringWall("e4"))), 1), GameMode.MAGIC);
        assertFalse(destinations(state, "d4").contains("d6"));
        assertFalse(destinations(state, "d4").contains("f4"));
        cast(state, teleport(state, "d4", "d6"));
        cast(state, teleport(state, "d4", "f4"));
        rejectCast(state, teleport(state, "d4", "d5"), ILLEGAL_MOVE);
        rejectCast(state, teleport(state, "d4", "e4"), ILLEGAL_MOVE);
    }

    @Test
    void canCrossAWallBuiltOnThePreviousTurn() {
        var start = magicGame("k7/8/8/8/3q4/4R3/8/7K w - - 0 1");
        var state = cast(start, wall(start, "e3", "e4"));
        assertFalse(destinations(state, "d4").contains("f4"));
        var after = cast(state, teleport(state, "d4", "f4"));
        assertTrue(after.readyPosition().magic().walls().isEmpty());
        assertEquals(id(state, "d4"), id(after, "f4"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"d4", "d7", "g4", "a1", "e4", "f5"})
    void rejectsOriginOutsideRadiusAndOccupiedTargets(String target) {
        var state = magicGame("8/7k/8/5n2/3Qp3/8/8/K7 w - - 0 1");
        rejectCast(state, teleport(state, "d4", target), ILLEGAL_MOVE);
    }

    @Test
    void rejectsKingAsTargetAndExtraneousParameters() {
        var state = magicGame("8/8/8/5k2/3Q4/8/8/K7 w - - 0 1");
        var queen = id(state, "d4");
        rejectCast(state, teleport(state, "d4", "f5"), ILLEGAL_MOVE);
        rejectCast(state, new AbilityAction(queen, TELEPORTATION, square("d5"), Optional.of(square("c4")),
                Optional.empty()), ILLEGAL_MOVE);
        rejectCast(state, new AbilityAction(queen, TELEPORTATION, square("d5"), Optional.empty(),
                Optional.of(Type.QUEEN)), ILLEGAL_MOVE);
        assertTrue(magicGame("8/8/8/5k2/3Q4/8/8/K7 b - - 0 1").checkedKing().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"4, 0, INSUFFICIENT_MANA", "6, 2, COOLDOWN"})
    void checksResourcesBeforeTargeting(int mana, int cooldown, AbilityStatus.Reason reason) {
        var start = magicGame(CENTER);
        var queen = id(start, "d4");
        Map<PieceId, Integer> cooldowns = cooldown == 0 ? Map.of() : Map.of(queen, cooldown);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(mana, 5), cooldowns, Set.of()), 1), GameMode.MAGIC);
        assertEquals(List.of(reason), ENGINE.inspectAbility(state, queen).orElseThrow().reasons());
        rejectCast(state, teleport(state, "d4", "f5"), ABILITY_UNAVAILABLE);
    }

    @Test
    void frozenQueenCannotTeleport() {
        var start = magicGame(CENTER);
        var queen = id(start, "d4");
        var freeze = new Effect(Effect.Kind.FREEZE, BLACK, new Effect.PieceTarget(queen), 0);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(freeze)), 1), GameMode.MAGIC);
        assertEquals(List.of(AbilityStatus.Reason.FROZEN), ENGINE.inspectAbility(state, queen).orElseThrow().reasons());
        rejectCast(state, teleport(state, "d4", "f5"), ABILITY_UNAVAILABLE);
    }

    @Test
    void cooldownBlocksExactlyFiveOwnerTurns() {
        var start = magicGame(CENTER);
        var after = cast(start, teleport(start, "d4", "b3"));
        var ready = play(after, "h7h8");
        var queen = id(ready, "b3");
        var recast = teleport(ready, "b3", "d4");
        String[] kingMoves = {"a1a2", "a2a1", "a1a2", "a2a1", "a1a2"};
        String[] replies = {"h8h7", "h7h8", "h8h7", "h7h8", "h8h7"};
        for (int turn = 0; turn < kingMoves.length; turn++) {
            assertEquals(5 - turn, ready.cooldown(queen));
            rejectCast(ready, recast, ABILITY_UNAVAILABLE);
            ready = play(ready, kingMoves[turn], replies[turn]);
        }
        assertEquals(0, ready.cooldown(queen));
        assertEquals(queen, id(cast(ready, recast), "d4"));
    }

    @Test
    void cannotExposeTheKingByMovingAPinnedQueen() {
        var state = magicGame("k3r3/8/8/8/8/8/4Q3/4K3 w - - 0 1");
        assertTrue(state.checkedKing().isEmpty());
        rejectCast(state, teleport(state, "e2", "c3"), ILLEGAL_MOVE);
        cast(state, teleport(state, "e2", "e4"));
    }

    @Test
    void cannotRelyOnAWallThatExpiresAtTheEndOfTheCast() {
        var start = magicGame("k3r3/8/8/8/8/8/2Q5/4K3 w - - 0 1");
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(),
                Set.of(expiringWall("e4"))), 1), GameMode.MAGIC);
        assertTrue(state.checkedKing().isEmpty());
        rejectCast(state, teleport(state, "c2", "d4"), ILLEGAL_MOVE);
        var after = cast(state, teleport(state, "c2", "e3"));
        assertTrue(after.readyPosition().magic().walls().isEmpty());
    }

    @Test
    void teleportationCanBeTheOnlyWayToAvoidStalemate() {
        var start = magicGame("7b/8/8/8/8/1k2Q3/3n4/K7 w - - 0 1");
        // These simultaneous existing walls are a synthetic safety-boundary fixture.
        var walls = Set.of(expiringWall("d4"), expiringWall("e4"), expiringWall("d3"));
        var ready = withMagic(start, new MagicState(new Mana(6, 5), Map.of(), walls), 1);
        assertEquals(Outcome.STALEMATE, ENGINE.newGame(ready, GameMode.CLASSIC).outcome());
        var state = ENGINE.newGame(ready, GameMode.MAGIC);
        assertTrue(state.checkedKing().isEmpty());
        assertTrue(ENGINE.legalActions(state).isEmpty());
        assertEquals(Outcome.ONGOING, state.outcome());
        assertTrue(cast(state, teleport(state, "e3", "e5")).readyPosition().magic().walls().isEmpty());
    }

    private static AbilityAction teleport(GameState state, String from, String target) {
        return new AbilityAction(id(state, from), TELEPORTATION, square(target));
    }
}
