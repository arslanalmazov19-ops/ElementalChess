package com.elementalchess.engine.api;

import com.elementalchess.engine.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class PromotionCooldownTest {
    @ParameterizedTest
    @EnumSource(value = Piece.Type.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void quietAndCapturePromotionsForBothSidesKeepIdentityAndDelayCasting(Piece.Type type) {
        verify("7k/P7/8/8/8/8/8/7K w - - 0 1", "a7", "a8", "h8h7", type);
        verify("1r5k/P7/8/8/8/8/8/7K w - - 0 1", "a7", "b8", "h8h7", type);
        verify("7k/8/8/8/8/8/p7/7K b - - 0 1", "a2", "a1", "h1h2", type);
        verify("7k/8/8/8/8/8/p7/1R5K b - - 0 1", "a2", "b1", "h1h2", type);
    }

    private void verify(String fen, String from, String to, String reply, Piece.Type type) {
        var start = magicGame(fen);
        var pawn = id(start, from);
        assertSame(start, ENGINE.submit(start, new Move(square(from), square(to))).state());
        var move = new Move(square(from), square(to), type);
        assertTrue(ENGINE.allLegalActions(start).contains(move));
        var promoted = play(start, move);
        assertEquals(pawn, id(promoted, to));
        assertEquals(1, promoted.cooldown(pawn));
        var ready = play(promoted, reply);
        assertEquals(1, ready.cooldown(pawn));
        assertTrue(ENGINE.inspectAbility(ready, pawn).orElseThrow().reasons().contains(AbilityStatus.Reason.COOLDOWN));
        assertTrue(ENGINE.legalAbilityActions(ready, pawn).isEmpty());
        var nextMove = ENGINE.allLegalActions(ready).stream()
                .filter(action -> action instanceof Move candidate && candidate.from().equals(square(to)))
                .map(Move.class::cast).findFirst().orElseThrow();
        assertEquals(0, play(ready, nextMove).cooldown(pawn));
        assertNotEquals(MagicRepetitionKey.of(promoted.readyPosition()), MagicRepetitionKey.of(withMagic(promoted,
                new MagicState(promoted.readyPosition().magic().mana(), Map.of(), Set.of()),
                promoted.readyPosition().halfTurn())));
    }

    @ParameterizedTest
    @CsvSource({"1,1", "4,3"})
    void appliesTheMinimumAfterTickingAnInheritedCooldown(int inherited, int expected) {
        var start = magicGame("7k/P7/8/8/8/8/8/7K w - - 0 1");
        var pawn = id(start, "a7");
        var seeded = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(pawn, inherited),
                Set.of()), 0), GameMode.MAGIC);
        var after = play(seeded, new Move(square("a7"), square("a8"), Piece.Type.QUEEN));
        assertEquals(expected, after.cooldown(pawn));
    }

    @Test
    void finalPromotionMayMateAndClassicDoesNotAcquireCooldown() {
        String fen = "7k/5KP1/8/8/8/8/8/8 w - - 0 1";
        var promote = new Move(square("g7"), square("g8"), Piece.Type.QUEEN);
        var magic = play(magicGame(fen), promote);
        assertEquals(Outcome.CHECKMATE, magic.outcome());
        assertEquals(1, magic.cooldown(id(magic, "g8")));
        var classic = play(game(fen), promote);
        assertEquals(Outcome.CHECKMATE, classic.outcome());
        assertTrue(classic.readyPosition().magic().cooldowns().isEmpty());
    }

    @Test
    void takingAPromotedPieceRemovesItsCooldown() {
        var start = magicGame("1r5k/P7/8/8/8/8/8/7K w - - 0 1");
        var pawn = id(start, "a7");
        var promoted = play(start, new Move(square("a7"), square("a8"), Piece.Type.KNIGHT));
        assertEquals(1, promoted.cooldown(pawn));
        var capture = play(promoted, "b8a8");
        assertTrue(capture.readyPosition().squareOf(pawn).isEmpty());
        assertFalse(capture.readyPosition().magic().cooldowns().containsKey(pawn));
    }
}
