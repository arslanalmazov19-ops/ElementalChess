package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.MoveRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.*;
import static com.elementalchess.engine.model.Ability.PIERCING_STRIKE;
import static com.elementalchess.engine.model.Effect.Kind.*;
import static com.elementalchess.engine.model.Piece.Color.*;
import static org.junit.jupiter.api.Assertions.*;

class PiercingStrikeTest {
    private static final String POSITION = "7k/p7/8/P7/8/8/8/R6K w - - 5 1";

    @ParameterizedTest
    @CsvSource({"7k/p7/8/P7/8/8/8/R6K w - - 5 1, a1, a7",
            "r6k/8/8/8/p7/8/P7/7K b - - 5 1, a8, a2",
            "7k/8/8/8/R1P2p2/8/8/7K w - - 5 1, a4, f4"})
    void piercesOneAllyAndCommitsCaptureInEitherDirection(String fen, String from, String to) {
        var before = magicGame(fen);
        var rook = id(before, from);
        var victim = id(before, to);
        var action = castOn(before, PIERCING_STRIKE, from, to);
        assertEquals(Set.of(square(to)), Set.copyOf(ENGINE.abilityTargets(before, rook, Optional.empty())));
        assertFalse(ENGINE.legalActions(before).stream().anyMatch(option -> option.move().equals(move(from + to))));
        var after = cast(before, action);
        var side = before.position().activeColor();
        assertEquals(rook, id(after, to));
        assertTrue(after.readyPosition().squareOf(victim).isEmpty());
        assertEquals(side.opponent(), after.position().activeColor());
        assertEquals(before.mana(side) - 3, after.mana(side));
        assertEquals(4, after.cooldown(rook));
        assertEquals(0, after.position().quietHalfTurns());
        assertEquals(1, after.history().size());
        var record = after.history().getFirst();
        assertEquals(action, record.action());
        assertEquals(Optional.of(move(from + to)), record.movement());
        assertEquals(Optional.of(victim), record.capture().orElseThrow().pieceId());
        assertTrue(after.readyPosition().magic().effects().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "7k/p7/8/8/8/8/8/R6K w - - 0 1",
            "7k/p7/8/P7/P7/8/8/R6K w - - 0 1",
            "7k/p7/8/P7/p7/8/8/R6K w - - 0 1",
            "7k/p7/8/p7/P7/8/8/R6K w - - 0 1",
            "7k/8/8/P7/8/8/8/R6K w - - 0 1",
            "7k/P7/8/P7/8/8/8/R6K w - - 0 1",
            "k7/8/8/P7/8/8/8/R6K w - - 0 1"
    })
    void rejectsWrongOccupancyAndCannotPierceToAnEmptySquare(String fen) {
        var state = magicGame(fen);
        String target = fen.startsWith("k") ? "a8" : "a7";
        rejectCast(state, castOn(state, PIERCING_STRIKE, "a1", target), ILLEGAL_MOVE);
    }

    @Test
    void rejectsDiagonalAndExtraLandingFields() {
        var start = magicGame(POSITION);
        var rook = id(start, "a1");
        rejectCast(start, castOn(start, PIERCING_STRIKE, "a1", "b2"), ILLEGAL_MOVE);
        rejectCast(start, new AbilityAction(rook, PIERCING_STRIKE, square("a7"),
                Optional.of(square("a5")), Optional.empty()), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @CsvSource({"2,0,INSUFFICIENT_MANA", "6,2,COOLDOWN"})
    void requiresManaAndReadyCooldown(int mana, int cooldown, AbilityStatus.Reason reason) {
        var start = magicGame(POSITION);
        var rook = id(start, "a1");
        var turns = cooldown == 0 ? Map.<com.elementalchess.engine.model.PieceId, Integer>of() : Map.of(rook, cooldown);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(mana, 5), turns, Set.of()), 0), GameMode.MAGIC);
        assertEquals(java.util.List.of(reason), ENGINE.inspectAbility(state, rook).orElseThrow().reasons());
        rejectCast(state, castOn(state, PIERCING_STRIKE, "a1", "a7"), ABILITY_UNAVAILABLE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"FREEZE", "STUN"})
    void immobilizedRookCannotCast(String kind) {
        var start = magicGame(POSITION);
        var effect = new Effect(Effect.Kind.valueOf(kind), BLACK, new Effect.PieceTarget(id(start, "a1")), 0);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(), Set.of(effect)), 1), GameMode.MAGIC);
        rejectCast(state, castOn(state, PIERCING_STRIKE, "a1", "a7"), ABILITY_UNAVAILABLE);
    }

    @Test
    void pinnedRookCannotExposeItsKing() {
        var state = magicGame("k3r3/8/8/8/8/8/4RPr1/4K3 w - - 0 1");
        rejectCast(state, castOn(state, PIERCING_STRIKE, "e2", "g2"), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @CsvSource({"7k/p7/8/P7/8/8/8/R6K w - - 5 1, a6", "7k/p7/P7/8/8/8/8/R6K w - - 5 1, a1"})
    void shieldCostsTheCastButReboundsOrReturnsAndStuns(String fen, String landing) {
        var start = magicGame(fen);
        var victim = id(start, "a7");
        var rook = id(start, "a1");
        var shield = new Effect(SHIELD, BLACK, new Effect.PieceTarget(victim), 0);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1), GameMode.MAGIC);
        var after = cast(state, castOn(state, PIERCING_STRIKE, "a1", "a7"));
        assertEquals(victim, id(after, "a7"));
        assertEquals(rook, id(after, landing));
        assertFalse(after.readyPosition().magic().affects(SHIELD, victim));
        assertTrue(after.readyPosition().magic().affects(STUN, rook));
        assertEquals(3, after.mana(WHITE));
        assertEquals(4, after.cooldown(rook));
        assertEquals(MoveRecord.Impact.Kind.COLLISION, after.history().getLast().impact().orElseThrow().kind());
        assertTrue(after.history().getLast().capture().isEmpty());
    }

    @Test
    void movingOriginalRookThroughAllyRevokesCastlingRight() {
        var state = magicGame("k7/7p/8/8/7P/8/8/4K2R w K - 0 1");
        var after = cast(state, castOn(state, PIERCING_STRIKE, "h1", "h7"));
        assertTrue(state.position().castlingRights().contains(CastlingRight.WHITE_SHORT));
        assertTrue(after.position().castlingRights().isEmpty());
    }
}
