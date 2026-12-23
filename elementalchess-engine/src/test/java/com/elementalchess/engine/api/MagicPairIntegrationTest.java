package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece.Type;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.*;
import static org.junit.jupiter.api.Assertions.*;

class MagicPairIntegrationTest {
    @Test
    void doubleJumpAfterFireDashClearsEnPassantAndCanLandOnTheCrossedSquare() {
        var start = magicGame("1n5k/8/8/8/4P3/8/8/K7 w - - 0 1");
        var dash = cast(start, castOn(start, FIRE_DASH, "e4", "e6"));
        assertEquals(square("e5"), dash.position().enPassant().orElseThrow().crossed());
        var after = cast(dash, jump(dash, "b8", "c6", "e5"));
        assertTrue(after.position().enPassant().isEmpty());
        assertEquals(id(start, "e4"), id(after, "e6"));
        assertEquals(id(start, "b8"), id(after, "e5"));
    }

    @Test
    void teleportationAfterFireDashClearsEnPassantAndUsesTheAvailableSquare() {
        var start = magicGame("7k/8/2q5/8/4P3/8/8/K7 w - - 0 1");
        var dash = cast(start, castOn(start, FIRE_DASH, "e4", "e6"));
        assertTrue(dash.position().enPassant().isPresent());
        var after = cast(dash, castOn(dash, TELEPORTATION, "c6", "e5"));
        assertTrue(after.position().enPassant().isEmpty());
        assertEquals(id(start, "c6"), id(after, "e5"));
    }

    @Test
    void freshlyCastWallBlocksFireDashUntilItExpires() {
        var start = magicGame("k7/8/8/3r4/4P3/8/8/7K b - - 0 1");
        var blocked = withLegacyWallAfterTurn(start, "e5");
        var dash = castOn(blocked, FIRE_DASH, "e4", "e6");
        rejectCast(blocked, dash, ILLEGAL_MOVE);
        var clear = play(blocked, "h1h2", "a8a7");
        assertTrue(clear.readyPosition().magic().walls().isEmpty());
        cast(clear, dash);
    }

    @Test
    void fireDashIgnoresShieldOnAdjacentPawnAndEnPassantRemovesItsOwnShield() {
        var start = magicGame("7k/8/3p4/8/4P3/8/8/K7 b - - 0 1");
        var sheltered = cast(start, castOn(start, ROYAL_SHIELD, "h8", "d6"));
        var victim = id(start, "d6");
        assertTrue(sheltered.readyPosition().magic().affects(Kind.SHIELD, victim));
        var dash = cast(sheltered, castOn(sheltered, FIRE_DASH, "e4", "e6"));
        assertTrue(dash.readyPosition().magic().affects(Kind.SHIELD, victim));
        var captured = play(dash, "d6e5");
        assertFalse(captured.readyPosition().magic().affects(Kind.SHIELD, victim));
        assertEquals(id(start, "e4"), captured.history().getLast().capture().orElseThrow().pieceId().orElseThrow());
    }

    @Test
    void iceFreezeStopsFireDash() {
        var start = magicGame("7k/7b/8/8/4P3/8/8/K7 b - - 0 1");
        var frozen = cast(start, freezeAndMove(start, "h7", "e4", "g8"));
        rejectCast(frozen, castOn(frozen, FIRE_DASH, "e4", "e6"), ABILITY_UNAVAILABLE);
    }

    @Test
    void doubleJumpCapturesTheQueenAtHerTeleportDestination() {
        var start = magicGame("1n6/7k/8/8/5Q2/8/8/K7 w - - 0 1");
        var teleport = cast(start, castOn(start, TELEPORTATION, "f4", "e5"));
        var after = cast(teleport, jump(teleport, "b8", "c6", "e5"));
        assertEquals(Optional.of(id(start, "f4")), after.history().getLast().capture().orElseThrow().pieceId());
        assertTrue(after.readyPosition().squareOf(id(start, "f4")).isEmpty());
        assertEquals(0, after.cooldown(id(start, "f4")));
    }

    @Test
    void freshlyCastWallBlocksDoubleJumpLanding() {
        var start = magicGame("1n5k/8/8/2R5/8/8/8/K7 w - - 0 1");
        var before = withLegacyWallAfterTurn(start, "c6");
        rejectCast(before, jump(before, "b8", "c6", "e5"), ILLEGAL_MOVE);
        cast(before, jump(before, "b8", "a6", "b4"));
    }

    @Test
    void iceFreezeStopsDoubleJump() {
        var start = magicGame("1n6/7k/8/4B3/8/8/8/K7 w - - 0 1");
        var frozen = cast(start, freezeAndMove(start, "e5", "b8", "f4"));
        rejectCast(frozen, jump(frozen, "b8", "c6", "e5"), ABILITY_UNAVAILABLE);
    }

    @Test
    void freshShieldRepelsDoubleJumpButDoesNotAffectALandingElsewhere() {
        var start = magicGame("1n5k/8/8/4P3/8/8/8/7K w - - 0 1");
        var protectedPawn = cast(start, castOn(start, ROYAL_SHIELD, "h1", "e5"));
        var repelled = cast(protectedPawn, jump(protectedPawn, "b8", "c6", "e5"));
        assertEquals(id(start, "e5"), id(repelled, "e5"));
        assertTrue(repelled.readyPosition().magic().affects(Kind.STUN, id(start, "b8")));
        cast(protectedPawn, jump(protectedPawn, "b8", "c6", "d4"));
    }

    @Test
    void teleportationCrossesAFreshWallButCannotLandOnIt() {
        var start = magicGame("k7/8/8/8/3q4/4R3/8/7K w - - 0 1");
        var walled = withLegacyWallAfterTurn(start, "e4");
        rejectCast(walled, castOn(walled, TELEPORTATION, "d4", "e4"), ILLEGAL_MOVE);
        cast(walled, castOn(walled, TELEPORTATION, "d4", "f4"));
    }

    @Test
    void iceFreezeStopsTeleportation() {
        var start = magicGame("7k/8/8/8/3q4/8/8/B6K w - - 0 1");
        var frozen = cast(start, freezeAndMove(start, "a1", "d4", "b2"));
        rejectCast(frozen, castOn(frozen, TELEPORTATION, "d4", "f4"), ABILITY_UNAVAILABLE);
    }

    @Test
    void shieldDoesNotAddARestrictionToNoncapturingTeleportation() {
        var start = magicGame("k7/8/8/8/3qP3/8/8/7K w - - 0 1");
        var protectedPawn = cast(start, castOn(start, ROYAL_SHIELD, "h1", "e4"));
        rejectCast(protectedPawn, castOn(protectedPawn, TELEPORTATION, "d4", "e4"), ILLEGAL_MOVE);
        var crossed = cast(protectedPawn, castOn(protectedPawn, TELEPORTATION, "d4", "f4"));
        assertEquals(id(start, "e4"), id(crossed, "e4"));
    }

    @Test
    void freshlyCastWallBlocksTheFreezeRay() {
        var start = magicGame("7k/8/5b2/3R4/3N4/8/8/K7 w - - 0 1");
        var blocked = withLegacyWallAfterTurn(start, "e5");
        rejectCast(blocked, freezeAndMove(blocked, "f6", "d4", "g5"), ILLEGAL_MOVE);
        var unblocked = play(start, "a1a2");
        cast(unblocked, freezeAndMove(unblocked, "f6", "d4", "g5"));
    }

    @Test
    void shieldIgnoresTheWallBetweenKingAndTarget() {
        var start = magicGame("7k/8/8/8/3pR3/8/8/K7 w - - 0 1");
        var built = withLegacyWallAfterTurn(start, "e5");
        var shielded = cast(built, castOn(built, ROYAL_SHIELD, "h8", "d4"));
        assertTrue(shielded.readyPosition().magic().walls().isEmpty());
        assertTrue(shielded.readyPosition().magic().affects(Kind.SHIELD, id(start, "d4")));
    }

    @Test
    void iceShattersShieldWithoutFreezingOnTheFollowingTurn() {
        var start = magicGame("7k/8/2b5/8/4N3/8/8/7K w - - 0 1");
        var shielded = cast(start, castOn(start, ROYAL_SHIELD, "h1", "e4"));
        var frozen = cast(shielded, castOn(shielded, ICE_FREEZE, "c6", "e4"));
        assertFalse(frozen.readyPosition().magic().affects(Kind.FREEZE, id(start, "e4")));
        assertFalse(frozen.readyPosition().magic().affects(Kind.SHIELD, id(start, "e4")));
    }

    @Test
    void consecutiveCastsPreserveChronologyIdentityAndEffectOwnership() {
        var start = play(magicGame("k7/4p3/8/8/3q4/4R3/7B/7K w - - 0 1"), "h1g1", "a8a7", "g1h1");
        var teleported = cast(start, castOn(start, TELEPORTATION, "d4", "f4"));
        var frozen = cast(teleported, freezeAndMove(teleported, "h2", "f4", "g3"));
        var queen = id(start, "d4");
        assertTrue(frozen.readyPosition().magic().affects(Kind.FREEZE, queen));
        var dashed = cast(frozen, castOn(frozen, FIRE_DASH, "e7", "e5"));
        assertEquals(queen, id(dashed, "f4"));
        assertEquals(4, dashed.cooldown(queen));
        assertEquals(List.of(TELEPORTATION, ICE_FREEZE, FIRE_DASH), dashed.history().stream().skip(3)
                .map(record -> record.abilityAction().orElseThrow().ability()).toList());
        assertTrue(dashed.readyPosition().magic().effects().isEmpty());
    }

    @Test
    void ordinaryPromotionCannotClearCooldownFromAnEarlierDash() {
        var start = magicGame("7k/8/8/5P2/8/8/8/7K w - - 0 1");
        var dash = cast(start, castOn(start, FIRE_DASH, "f5", "f7"));
        var promotion = play(play(dash, "h8h7"), new Move(square("f7"), square("f8"), Type.KNIGHT));
        var knight = id(start, "f5");
        assertEquals(knight, id(promotion, "f8"));
        assertEquals(2, promotion.cooldown(knight));
        var resumed = play(promotion, "h7h6");
        rejectCast(resumed, jump(resumed, "f8", "e6", "c5"), ABILITY_UNAVAILABLE);
        var recharged = play(resumed, "h1g1", "h6h5", "g1h1", "h5h6");
        assertEquals(knight, id(cast(recharged, jump(recharged, "f8", "e6", "c5")), "c5"));
    }

    @Test
    void capturingAnEarlierCasterClearsTheirCooldownAndCannotReplayTheirCast() {
        var start = magicGame("3r3k/8/8/8/4B3/8/8/K6n w - - 0 1");
        var ability = freezeAndMove(start, "e4", "h1", "d5");
        var frozen = cast(start, ability);
        rejectCast(frozen, ability, ABILITY_UNAVAILABLE);
        var captured = play(frozen, "d8d5");
        assertTrue(captured.readyPosition().magic().effects().isEmpty());
        assertEquals(0, captured.cooldown(ability.caster()));
        rejectCast(captured, ability, ILLEGAL_MOVE);
    }

    private static AbilityAction jump(GameState state, String from, String middle, String to) {
        return new AbilityAction(id(state, from), DOUBLE_JUMP, square(to), Optional.of(square(middle)), Optional.empty());
    }
}
