package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.CastlingRight;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.STONE_WALL;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class StoneWallTest {
    private static final String CENTER = "8/7k/8/8/3R4/8/8/K7 w - - 11 1";
    private static final String WALL_ESCAPE = "r6b/8/8/8/8/1k6/R2n4/K7 w - - 0 1";

    @Test
    void generatesExactlyTheFourOrthogonallyAdjacentTargets() {
        var state = magicGame(CENTER);
        var rook = id(state, "d4");
        assertEquals(Set.of(square("d5"), square("e4"), square("d3"), square("c4")),
                Set.copyOf(ENGINE.abilityTargets(state, rook, Optional.empty())));
        assertTrue(ENGINE.abilityIntermediates(state, rook).isEmpty());
        assertEquals(4, ENGINE.legalAbilityActions(state, rook).size());
    }

    @Test
    void blackCanCastAtAnEdgeForExactlyOneOpponentTurn() {
        var start = magicGame("r6k/8/8/8/8/8/7K/8 b - - 0 1");
        var rook = id(start, "a8");
        assertEquals(Set.of(square("a7"), square("b8")),
                Set.copyOf(ENGINE.abilityTargets(start, rook, Optional.empty())));
        assertThrows(IndexOutOfBoundsException.class, () -> square("a9"));

        var active = cast(start, wall(start, "a8", "a7"));
        var effect = active.readyPosition().magic().effects().iterator().next();
        assertEquals(BLACK, effect.owner());
        assertEquals(start.readyPosition().halfTurn(), effect.createdAt());
        assertEquals(start.readyPosition().halfTurn() + 2, effect.expiresAt());
        assertEquals(WHITE, active.position().activeColor());
        assertEquals(start.mana(BLACK) - 3, active.mana(BLACK));
        assertEquals(4, active.cooldown(rook));
        assertEquals(Set.of(square("a7")), active.readyPosition().magic().walls());
        var expired = play(active, "h2h1");
        assertEquals(BLACK, expired.position().activeColor());
        assertEquals(effect.expiresAt(), expired.readyPosition().halfTurn());
        assertTrue(expired.readyPosition().magic().effects().isEmpty());
        assertEquals(4, expired.cooldown(rook));
    }

    @Test
    void stationaryCastClearsEnPassantAndKeepsCastlingRightsAndHistory() {
        var before = magicGame("4k3/8/8/2Pp4/8/8/8/4K2R w K d6 11 1");
        var rook = id(before, "h1");
        var request = wall(before, "h1", "h2");
        assertTrue(destinations(before, "c5").contains("d6"));

        var after = cast(before, request);
        assertEquals(rook, id(after, "h1"));
        assertEquals(before.position().pieces(), after.position().pieces());
        assertTrue(after.position().pieceAt(square("h2")).isEmpty());
        assertTrue(after.readyPosition().pieceIdAt(square("h2")).isEmpty());
        assertEquals(Set.of(CastlingRight.WHITE_SHORT), after.position().castlingRights());
        assertTrue(after.readyPosition().hasOriginalCastlingPieces(CastlingRight.WHITE_SHORT));
        assertEquals(WHITE, after.readyPosition().magic().effects().iterator().next().owner());
        assertEquals(BLACK, after.position().activeColor());
        assertEquals(before.readyPosition().halfTurn() + 1, after.readyPosition().halfTurn());
        assertEquals(before.mana(WHITE) - 3, after.mana(WHITE));
        assertEquals(before.mana(BLACK) + 1, after.mana(BLACK));
        assertEquals(4, after.cooldown(rook));
        assertEquals(12, after.position().quietHalfTurns());
        assertTrue(after.position().enPassant().isEmpty());
        assertTrue(after.readyPosition().enPassantPawn().isEmpty());
        assertEquals(1, after.history().size());
        assertEquals(2, after.magicRepetitions().size());
        var record = after.history().getFirst();
        assertEquals(request, record.action());
        assertEquals(Optional.of(rook), record.pieceId());
        assertEquals(square("h1"), record.origin());
        assertTrue(record.movement().isEmpty());
        assertTrue(record.capture().isEmpty());
        assertTrue(record.castling().isEmpty());

        var nextWhiteTurn = play(after, "e8d8");
        assertEquals(4, nextWhiteTurn.cooldown(rook));
        var castled = play(nextWhiteTurn, "e1g1");
        assertEquals(rook, id(castled, "f1"));
        assertEquals(3, castled.cooldown(rook));
    }

    @ParameterizedTest
    @ValueSource(strings = {"d4", "e5", "d6", "d5", "e4"})
    void rejectsOriginDiagonalsDistantSquaresPiecesAndExistingWalls(String target) {
        var start = magicGame("8/7k/8/3p4/3R4/8/8/K7 w - - 11 1");
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(),
                Set.of(expiringWall("e4"))), 1), GameMode.MAGIC);
        rejectCast(state, wall(state, "d4", target), ILLEGAL_MOVE);
        assertEquals(Set.of(expiringWall("e4")), state.readyPosition().magic().effects());
    }

    @Test
    void rejectsIntermediateAndPromotionFields() {
        var state = magicGame(CENTER);
        var rook = id(state, "d4");
        rejectCast(state, new AbilityAction(rook, STONE_WALL, square("d5"), Optional.of(square("d6")),
                Optional.empty()), ILLEGAL_MOVE);
        rejectCast(state, new AbilityAction(rook, STONE_WALL, square("d5"), Optional.empty(),
                Optional.of(Type.ROOK)), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @CsvSource({"2, 0, INSUFFICIENT_MANA", "6, 2, COOLDOWN"})
    void checksResourcesBeforeTargeting(int mana, int cooldown, AbilityStatus.Reason reason) {
        var start = magicGame(CENTER);
        var rook = id(start, "d4");
        Map<PieceId, Integer> cooldowns = cooldown == 0 ? Map.of() : Map.of(rook, cooldown);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(mana, 5), cooldowns, Set.of()), 1), GameMode.MAGIC);
        assertEquals(List.of(reason), ENGINE.inspectAbility(state, rook).orElseThrow().reasons());
        rejectCast(state, wall(state, "d4", "d5"), ABILITY_UNAVAILABLE);
    }

    @Test
    void frozenRookCannotCreateAWall() {
        var start = magicGame(CENTER);
        var rook = id(start, "d4");
        var freeze = new Effect(Effect.Kind.FREEZE, BLACK, new Effect.PieceTarget(rook), 0);
        var state = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(freeze)), 1), GameMode.MAGIC);
        assertEquals(List.of(AbilityStatus.Reason.FROZEN), ENGINE.inspectAbility(state, rook).orElseThrow().reasons());
        rejectCast(state, wall(state, "d4", "d5"), ABILITY_UNAVAILABLE);
    }

    @Test
    void cooldownBlocksExactlyFourOwnerTurns() {
        var start = magicGame(CENTER);
        var action = wall(start, "d4", "d5");
        var state = play(cast(start, action), "h7h8");
        String[] kingMoves = {"a1a2", "a2a1", "a1a2", "a2a1"};
        String[] replies = {"h8h7", "h7h8", "h8h7", "h7h8"};
        for (int turn = 0; turn < kingMoves.length; turn++) {
            assertEquals(4 - turn, state.cooldown(action.caster()));
            rejectCast(state, action, ABILITY_UNAVAILABLE);
            state = play(state, kingMoves[turn], replies[turn]);
        }
        assertEquals(0, state.cooldown(action.caster()));
        assertEquals(4, cast(state, action).cooldown(action.caster()));
    }

    @Test
    void pinnedRookCanResolveCheckOnlyByCreatingAWallAndExpiryCanRevealCheckAgain() {
        assertEquals(Outcome.CHECKMATE, game(WALL_ESCAPE).outcome());
        var before = magicGame(WALL_ESCAPE);
        var defense = wall(before, "a2", "b2");
        assertEquals(Outcome.ONGOING, before.outcome());
        assertEquals(Optional.of(square("a1")), before.checkedKing());
        assertEquals(List.of(defense), ENGINE.allLegalActions(before));
        rejectCast(before, wall(before, "a2", "a3"), ILLEGAL_MOVE);

        var protectedKing = cast(before, defense);
        assertEquals(Set.of(square("b2")), protectedKing.readyPosition().magic().walls());
        var expired = play(protectedKing, "h8g7");
        assertTrue(expired.readyPosition().magic().walls().isEmpty());
        assertEquals(Optional.of(square("a1")), expired.checkedKing());
        assertEquals(Outcome.CHECKMATE, expired.outcome());
    }

    @Test
    void newWallMustProtectTheKingAfterAllIncomingOwnerWallsExpire() {
        var start = magicGame("k3r3/8/8/8/8/3R4/8/4K3 w - - 0 1");
        // The two old walls form a synthetic fixture for simultaneous expiry.
        var old = Set.of(expiringWall("e4"), expiringWall("e6"));
        var before = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(), old), 1), GameMode.MAGIC);
        assertTrue(before.checkedKing().isEmpty());
        rejectCast(before, wall(before, "d3", "d4"), ILLEGAL_MOVE);
        assertEquals(old, before.readyPosition().magic().effects());

        var after = cast(before, wall(before, "d3", "e3"));
        assertEquals(Set.of(new Effect(Effect.Kind.STONE_WALL, WHITE, new Effect.CellTarget(square("e3")), 1)),
                after.readyPosition().magic().effects());
    }

    @Test
    void consecutiveEnemyCastsExpireOnlyTheEarlierOwnersWall() {
        var before = magicGame("r5k1/8/8/8/8/8/8/5K1R w - - 0 1");
        var white = cast(before, wall(before, "h1", "h2"));
        assertEquals(Set.of(square("h2")), white.readyPosition().magic().walls());
        var black = cast(white, wall(white, "a8", "a7"));
        assertEquals(Set.of(square("a7")), black.readyPosition().magic().walls());
        assertTrue(play(black, "f1e1").readyPosition().magic().walls().isEmpty());
    }

    @Test
    void fifthCanonicalOccurrenceDrawsOnlyWithTheMatchingWall() {
        var start = magicGame(CENTER);
        var prior = withMagic(start, start.readyPosition().magic(), 10);
        var fromEarlierTurn = ENGINE.newGame(prior, GameMode.MAGIC);
        var sameWall = wall(start, "d4", "d5");
        var differentWall = wall(start, "d4", "d3");
        var earlierResult = cast(fromEarlierTurn, sameWall);
        var earlierKey = MagicRepetitionKey.of(earlierResult.readyPosition());
        var tracked = new GameState(start.readyPosition(), List.of(), start.repetitions(),
                Map.of(MagicRepetitionKey.of(start.readyPosition()), 1, earlierKey, 4),
                Outcome.ONGOING, Optional.empty(), GameMode.MAGIC);

        var different = cast(tracked, differentWall);
        assertEquals(1, different.magicRepetitionCount());
        assertEquals(Outcome.ONGOING, different.outcome());
        var same = cast(tracked, sameWall);
        assertEquals(earlierKey, MagicRepetitionKey.of(same.readyPosition()));
        assertEquals(5, same.magicRepetitionCount());
        assertEquals(Outcome.REPETITION, same.outcome());
    }

    @Test
    void stationaryActionCountsTowardTheQuietDrawLimit() {
        var start = magicGame(CENTER.replace(" 11 1", " 149 1"));
        var after = cast(start, wall(start, "d4", "d5"));
        assertEquals(150, after.position().quietHalfTurns());
        assertEquals(Outcome.QUIET_LIMIT, after.outcome());
        assertTrue(ENGINE.allLegalActions(after).isEmpty());
    }

}
