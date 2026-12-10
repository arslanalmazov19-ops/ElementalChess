package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.Effect.CellTarget;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.Effect.PieceTarget;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.ReadyPosition;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class MagicRepetitionTest {
    @Test
    void eitherPlayersManaChangesTheKey() {
        var opening = ENGINE.newGame().readyPosition();
        var key = MagicRepetitionKey.of(opening);
        assertNotEquals(key, MagicRepetitionKey.of(withMagic(opening, new Mana(7, 5), Set.of(), 0)));
        assertNotEquals(key, MagicRepetitionKey.of(withMagic(opening, new Mana(6, 6), Set.of(), 0)));
    }

    @Test
    void interchangeableIdsNormalizeBySquareForBothCooldownsAndTargetedEffects() {
        var opening = ENGINE.newGame().readyPosition();
        var b1 = square("b1");
        var g1 = square("g1");
        var bKnight = opening.pieceIdAt(b1).orElseThrow();
        var gKnight = opening.pieceIdAt(g1).orElseThrow();
        var ids = new HashMap<>(opening.pieceIds());
        ids.put(b1, gKnight);
        ids.put(g1, bKnight);

        var original = new ReadyPosition(opening.board(), opening.pieceIds(), opening.enPassantPawn(),
                new MagicState(new Mana(6, 5), Map.of(bKnight, 2),
                        Set.of(new Effect(Kind.FREEZE, Color.BLACK, new PieceTarget(bKnight), 3))), 4);
        var equivalent = new ReadyPosition(opening.board(), ids, opening.enPassantPawn(),
                new MagicState(new Mana(6, 5), Map.of(gKnight, 2),
                        Set.of(new Effect(Kind.FREEZE, Color.BLACK, new PieceTarget(gKnight), 13))), 14);
        assertEquals(MagicRepetitionKey.of(original), MagicRepetitionKey.of(equivalent));

        var otherCooldown = new ReadyPosition(opening.board(), ids, opening.enPassantPawn(),
                new MagicState(new Mana(6, 5), Map.of(bKnight, 2), equivalent.magic().effects()), 14);
        var otherTarget = new ReadyPosition(opening.board(), ids, opening.enPassantPawn(),
                new MagicState(new Mana(6, 5), Map.of(gKnight, 2),
                        Set.of(new Effect(Kind.FREEZE, Color.BLACK, new PieceTarget(bKnight), 13))), 14);
        assertNotEquals(MagicRepetitionKey.of(equivalent), MagicRepetitionKey.of(otherCooldown));
        assertNotEquals(MagicRepetitionKey.of(equivalent), MagicRepetitionKey.of(otherTarget));
    }

    @Test
    void wallOwnerCellAndRemainingLifetimeMatterButAbsoluteTimeAndQuietCountDoNot() {
        var opening = ENGINE.newGame().readyPosition();
        var wall = new Effect(Kind.STONE_WALL, Color.BLACK, new CellTarget(square("c3")), 3);
        var key = MagicRepetitionKey.of(withMagic(opening, new Mana(6, 5), Set.of(wall), 4));
        var board = opening.board();
        var quiet = new Position(board.pieces(), board.activeColor(), board.castlingRights(), board.enPassant(), 42);
        var shifted = new ReadyPosition(quiet, opening.pieceIds(), opening.enPassantPawn(),
                new MagicState(new Mana(6, 5), Map.of(),
                        Set.of(new Effect(Kind.STONE_WALL, Color.BLACK, new CellTarget(square("c3")), 13))), 14);
        assertEquals(key, MagicRepetitionKey.of(shifted));
        assertNotEquals(key, MagicRepetitionKey.of(withMagic(opening, new Mana(6, 5),
                Set.of(new Effect(Kind.STONE_WALL, Color.WHITE, new CellTarget(square("c3")), 3)), 4)));
        assertNotEquals(key, MagicRepetitionKey.of(withMagic(opening, new Mana(6, 5),
                Set.of(new Effect(Kind.STONE_WALL, Color.BLACK, new CellTarget(square("c4")), 3)), 4)));
        assertNotEquals(key, MagicRepetitionKey.of(withMagic(opening, new Mana(6, 5), Set.of(wall), 3)));
    }

    @Test
    void enPassantDistinguishesOnlyPositionsWithALegalCaptureInThatReadyState() {
        var available = game("4k3/8/8/3Pp3/8/8/8/4K3 w - e6 0 1").readyPosition();
        var absent = game("4k3/8/8/3Pp3/8/8/8/4K3 w - - 0 1").readyPosition();
        assertNotEquals(MagicRepetitionKey.of(available), MagicRepetitionKey.of(absent));

        var victim = available.pieceIdAt(square("e5")).orElseThrow();
        var shield = new Effect(Kind.SHIELD, Color.BLACK, new PieceTarget(victim), 0);
        assertEquals(MagicRepetitionKey.of(withMagic(absent, new Mana(6, 5), Set.of(shield), 1)),
                MagicRepetitionKey.of(withMagic(available, new Mana(6, 5), Set.of(shield), 1)));

        var pinned = game("k7/8/8/K4pPr/8/8/8/8 w - f6 0 1").readyPosition();
        var pinnedWithoutRight = game("k7/8/8/K4pPr/8/8/8/8 w - - 0 1").readyPosition();
        assertEquals(MagicRepetitionKey.of(pinnedWithoutRight), MagicRepetitionKey.of(pinned));
    }

    @Test
    void changingManaDelaysVariantEquivalenceWithoutChangingOrdinaryModeOutcome() {
        var state = ENGINE.newGame();
        for (int cycle = 1; cycle <= 4; cycle++) {
            state = play(state, "g1f3", "g8f6", "f3g1", "f6g8");
            assertEquals(cycle < 4 ? 1 : 2, state.magicRepetitionCount());
            assertEquals(cycle + 1, state.repetitions().get(RepetitionKey.of(state.position())));
        }
        assertEquals(Outcome.REPETITION, state.outcome());
        assertEquals(new Mana(10, 10), state.readyPosition().magic().mana());
    }

    private static ReadyPosition withMagic(ReadyPosition base, Mana mana, Set<Effect> effects, long ply) {
        return new ReadyPosition(base.board(), base.pieceIds(), base.enPassantPawn(),
                new MagicState(mana, Map.of(), effects), ply);
    }
}
