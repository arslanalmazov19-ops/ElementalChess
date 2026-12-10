package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.rules.AttackDetector;
import com.elementalchess.engine.transition.TurnTransition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.*;
import static com.elementalchess.engine.model.Effect.Kind.FREEZE;
import static com.elementalchess.engine.model.Effect.Kind.SHIELD;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class EffectInteractionTest {
    private static final String CASTLING = "r3k2r/4p3/8/8/8/8/4P3/R3K2R";

    @Test
    void iceFreezeCanTargetAShieldedPieceInAnOrdinarySequence() {
        var start = magicGame("7k/8/2b5/8/4N3/8/8/7K w - - 0 1");
        var protectedKnight = cast(start, castOn(start, ROYAL_SHIELD, "h1", "e4"));
        var target = id(start, "e4");
        assertTrue(protectedKnight.readyPosition().magic().affects(SHIELD, target));
        var frozen = cast(protectedKnight, castOn(protectedKnight, ICE_FREEZE, "c6", "e4"));
        assertEquals(Set.of(pieceEffect(FREEZE, BLACK, target, 1)), frozen.readyPosition().magic().effects());
    }

    @Test
    void canShieldAFrozenAllyAndBothRestrictionsApplyTogether() {
        var start = magicGame("4r2k/8/8/8/4N3/8/8/7K w - - 0 1");
        var knight = id(start, "e4");
        var freeze = pieceEffect(FREEZE, BLACK, knight, 0);
        var before = seed(start, new Mana(6, 5), Map.of(), Set.of(freeze));
        var shielded = cast(before, castOn(before, ROYAL_SHIELD, "h1", "e4"));
        var shield = pieceEffect(SHIELD, WHITE, knight, 1);
        assertEquals(Set.of(shield), shielded.readyPosition().magic().effects());

        // Synthetic ready states exercise both restrictions at once with the correct next expiry boundary.
        var white = seed(start, new Mana(6, 5), Map.of(), Set.of(freeze, shield));
        assertEquals(Set.of(freeze, shield), white.readyPosition().magic().effects());
        reject(white, move("e4c3"));
        rejectCast(white, new AbilityAction(knight, DOUBLE_JUMP, square("b1"), Optional.of(square("c3")),
                Optional.empty()), ABILITY_UNAVAILABLE);
        var blackStart = magicGame("4r2k/8/8/8/4N3/8/8/7K b - - 0 1");
        var black = seed(blackStart, new Mana(5, 6), Map.of(),
                Set.of(pieceEffect(FREEZE, BLACK, knight, 1), pieceEffect(SHIELD, WHITE, knight, 0)));
        reject(black, move("e8e4"));
    }

    @ParameterizedTest
    @CsvSource({"FREEZE, ICE_FREEZE, d4, f6", "SHIELD, ROYAL_SHIELD, a1, e2"})
    void rejectsDuplicateEffectWithoutRefreshingIt(Effect.Kind kind, Ability ability, String from, String target) {
        var start = magicGame("7k/8/5r2/8/3B4/8/4R3/K7 w - - 0 1");
        var active = pieceEffect(kind, WHITE, id(start, target), 1);
        var state = seed(start, new Mana(6, 5), Map.of(), Set.of(active));
        rejectCast(state, castOn(state, ability, from, target), ILLEGAL_MOVE);
        assertEquals(Set.of(active), state.readyPosition().magic().effects());
        assertEquals(3, active.expiresAt());
        assertTrue(state.readyPosition().magic().addEffect(pieceEffect(kind, WHITE, id(start, target), 2)).isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"ICE_FREEZE, d4, b6", "ROYAL_SHIELD, a1, e2"})
    void controlAbilitiesRechargeAfterFourOwnerTurns(Ability ability, String from, String target) {
        var start = magicGame("6k1/8/1p6/8/3B4/8/4R3/K7 w - - 0 1");
        var request = castOn(start, ability, from, target);
        var state = play(cast(start, request), "g8h7");
        var ownMoves = List.of("a1b1", "b1a1", "a1b1", "b1a1");
        var replies = List.of("h7g8", "g8h7", "h7g8", "g8h7");
        for (int i = 0; i < ownMoves.size(); i++) {
            assertEquals(4 - i, state.cooldown(request.caster()));
            rejectCast(state, request, ABILITY_UNAVAILABLE);
            state = play(state, ownMoves.get(i), replies.get(i));
        }
        assertEquals(0, state.cooldown(request.caster()));
        assertEquals(4, cast(state, request).cooldown(request.caster()));
    }

    @Test
    void shieldedPieceCanMoveAndCastAndStillAttacksAndBlocksLines() {
        var start = magicGame("4r2k/8/8/8/4R3/8/8/4K3 w - - 0 1");
        var rook = id(start, "e4");
        var shield = pieceEffect(SHIELD, WHITE, rook, 1);
        var state = seed(start, new Mana(6, 5), Map.of(), Set.of(shield));
        assertTrue(state.checkedKing().isEmpty());
        assertTrue(AttackDetector.isAttacked(state.position().pieces(), square("e5"), WHITE));
        assertFalse(AttackDetector.isAttacked(state.position().pieces(), square("e1"), BLACK));

        var moved = play(state, "e4e5");
        assertEquals(rook, id(moved, "e5"));
        assertEquals(Set.of(shield), moved.readyPosition().magic().effects());
        var created = cast(state, wall(state, "e4", "d4"));
        assertTrue(created.readyPosition().magic().affects(SHIELD, rook));
    }

    @ParameterizedTest
    @EnumSource(value = Type.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void ordinaryPromotionKeepsShieldIdentityAndExistingCooldown(Type type) {
        var start = magicGame("7k/P7/8/8/8/8/8/7K w - - 0 1");
        var pawn = id(start, "a7");
        var shield = pieceEffect(SHIELD, WHITE, pawn, 1);
        var state = seed(start, new Mana(6, 5), Map.of(pawn, 3), Set.of(shield));
        var after = play(state, new Move(square("a7"), square("a8"), type));
        assertEquals(pawn, id(after, "a8"));
        assertEquals(type, after.position().pieces().get(square("a8")).type());
        assertEquals(Set.of(shield), after.readyPosition().magic().effects());
        assertEquals(2, after.cooldown(pawn));
    }

    @Test
    void frozenEnemyStillAttacksKingsDestinationAndBlocksARookRay() {
        var start = magicGame("k7/8/8/8/8/2n5/8/K7 w - - 0 1");
        var state = seed(start, new Mana(6, 5), Map.of(), Set.of(pieceEffect(FREEZE, WHITE, id(start, "c3"), 1)));
        reject(state, move("a1b1"));
        reject(state, move("a1a2"));
        play(state, "a1b2");

        var line = magicGame("k3r3/8/8/8/4N3/8/8/4K3 w - - 0 1");
        var blocker = seed(line, new Mana(6, 5), Map.of(), Set.of(pieceEffect(FREEZE, BLACK, id(line, "e4"), 0)));
        assertTrue(blocker.checkedKing().isEmpty());
        assertTrue(AttackDetector.isAttacked(blocker.position().pieces(), square("c5"), WHITE));
        reject(blocker, move("e4c5"));
    }

    @Test
    void capturingAFrozenTargetCleansItsEffectAndCooldownOnly() {
        var start = magicGame("7k/8/8/8/4r3/8/8/K3R3 w - - 0 1");
        var victim = id(start, "e4");
        var captor = id(start, "e1");
        var shield = pieceEffect(SHIELD, WHITE, captor, 1);
        var freeze = pieceEffect(FREEZE, WHITE, victim, 1);
        var state = seed(start, new Mana(6, 5), Map.of(victim, 2), Set.of(shield, freeze));
        var after = play(state, "e1e4");
        assertEquals(captor, id(after, "e4"));
        assertEquals(Set.of(shield), after.readyPosition().magic().effects());
        assertEquals(0, after.cooldown(victim));
        assertEquals(Optional.of(victim), after.history().getLast().capture().orElseThrow().pieceId());
    }

    @Test
    void capturingTheCasterDoesNotRemoveAnEffectBeforeItsBoundary() {
        var start = magicGame("4r2k/8/8/8/4B3/8/8/K6n b - - 0 1");
        var bishop = id(start, "e4");
        // Isolate the transition before evaluating further turns with this synthetic lifetime.
        var freeze = pieceEffect(FREEZE, WHITE, id(start, "h1"), 1);
        var before = withMagic(start, new MagicState(new Mana(5, 6), Map.of(bishop, 4), Set.of(freeze)), 1);
        var after = TurnTransition.tryAction(before, move("e8e4")).orElseThrow().position();
        assertTrue(after.squareOf(bishop).isEmpty());
        assertEquals(0, after.magic().cooldown(bishop));
        assertEquals(Set.of(freeze), after.magic().effects());
        var ordinaryBoundary = seed(start, new Mana(5, 6), Map.of(bishop, 4),
                Set.of(pieceEffect(FREEZE, WHITE, id(start, "h1"), 0)));
        assertTrue(play(ordinaryBoundary, "e8e4").readyPosition().magic().effects().isEmpty());
    }

    @Test
    void shieldFreezeAndWallOfTheIncomingOwnerExpireTogether() {
        var start = magicGame("4r2k/8/8/8/4N3/8/8/K7 b - - 0 1");
        var shield = pieceEffect(SHIELD, WHITE, id(start, "e4"), 0);
        var freeze = pieceEffect(FREEZE, WHITE, id(start, "e8"), 0);
        var wall = new Effect(Effect.Kind.STONE_WALL, WHITE, new Effect.CellTarget(square("d6")), 0);
        var ready = seed(start, new Mana(5, 6), Map.of(), Set.of(shield, freeze, wall));
        reject(ready, move("e8e4"));
        var after = play(ready, "h8h7");
        assertEquals(2, after.readyPosition().halfTurn());
        assertTrue(after.readyPosition().magic().effects().isEmpty());
        play(after, "a1b1", "e8e4");
    }

    @ParameterizedTest
    @EnumSource(CastlingRight.class)
    void frozenRookBlocksCastlingUntilExpiryAndShieldedRookCanCastle(CastlingRight right) {
        var start = castleGame(right.color(), CASTLING);
        var request = new Move(right.kingHome(), right.kingDestination());
        var rook = start.readyPosition().pieceIdAt(right.rookHome()).orElseThrow();
        var shield = pieceEffect(SHIELD, right.color(), rook, 1);
        var freeze = pieceEffect(FREEZE, right.color().opponent(), rook, 0);
        var frozen = seed(start, new Mana(6, 6), Map.of(), Set.of(freeze));
        reject(frozen, request);
        String[] wait = right.color() == WHITE ? new String[]{"e2e3", "e7e6"} : new String[]{"e7e6", "e2e3"};
        var thawed = play(frozen, wait);
        assertTrue(thawed.readyPosition().magic().effects().isEmpty());
        assertTrue(thawed.position().castlingRights().contains(right));
        play(thawed, request);

        var protectedRook = seed(start, new Mana(6, 6), Map.of(), Set.of(shield));
        var after = play(protectedRook, request);
        assertEquals(Optional.of(rook), after.readyPosition().pieceIdAt(right.rookDestination()));
        assertEquals(Set.of(shield), after.readyPosition().magic().effects());
    }

    @ParameterizedTest
    @EnumSource(CastlingRight.class)
    void frozenEnemyStillAttacksTheKingsCastlingTransitAndWallsBlockTheRoute(CastlingRight right) {
        boolean white = right.color() == WHITE;
        boolean shortSide = right.kingDestination().file() == 6;
        var request = new Move(right.kingHome(), right.kingDestination());
        var clear = castleGame(right.color(), CASTLING);
        play(clear, request);
        var pathWall = new Effect(Effect.Kind.STONE_WALL, right.color().opponent(), new Effect.CellTarget(right.rookDestination()), 0);
        reject(seed(clear, new Mana(6, 6), Map.of(), Set.of(pathWall)), request);

        String pieces = white ? CASTLING.replace("/4P3/", shortSide ? "/4P2n/" : "/1n2P3/")
                : CASTLING.replace("/4p3/", shortSide ? "/4p2N/" : "/1N2p3/");
        var start = castleGame(right.color(), pieces);
        var knight = id(start, (shortSide ? "h" : "b") + (white ? "2" : "7"));
        var frozenAttack = pieceEffect(FREEZE, right.color(), knight, 1);
        var state = seed(start, new Mana(6, 6), Map.of(), Set.of(frozenAttack));
        assertTrue(state.checkedKing().isEmpty());
        assertTrue(AttackDetector.isAttacked(state.position().pieces(), right.rookDestination(), right.color().opponent()));
        reject(state, request);
    }

    @ParameterizedTest
    @EnumSource(CastlingRight.class)
    void stationaryKingAndRookCastsLeaveCastlingRightsIntact(CastlingRight right) {
        var before = castleGame(right.color(), CASTLING);
        var king = right.kingHome().notation();
        var rook = right.rookHome().notation();
        String reply = right.color() == WHITE ? "e7e6" : "e2e3";
        var destination = new Square(right.rookHome().file(), right.rookHome().rank() + right.color().pawnStep());
        var actions = List.of(castOn(before, ROYAL_SHIELD, king, rook), wall(before, rook, destination.notation()));
        for (var action : actions) {
            var after = cast(before, action);
            assertEquals(before.position().castlingRights(), after.position().castlingRights());
            assertTrue(after.readyPosition().hasOriginalCastlingPieces(right));
            play(play(after, reply), new Move(right.kingHome(), right.kingDestination()));
        }
    }

    @ParameterizedTest
    @CsvSource({"ICE_FREEZE, c2, a4", "ROYAL_SHIELD, e1, c2"})
    void controlCastCannotRelyOnAWallThatExpiresAtTurnBoundary(Ability ability, String from, String target) {
        var start = magicGame("k3r3/8/8/8/n7/8/2B5/4K3 w - - 0 1");
        var state = seed(start, new Mana(6, 5), Map.of(), Set.of(expiringWall("e4")));
        assertTrue(state.checkedKing().isEmpty());
        rejectCast(state, castOn(state, ability, from, target), ILLEGAL_MOVE);
    }

    @Test
    void allSixAbilitiesAreAvailableThroughOnePublicActionList() {
        var state = magicGame("6k1/8/8/4p3/8/2B5/4P3/KN1Q3R w - - 0 1");
        var magic = ENGINE.allLegalActions(state).stream().filter(AbilityAction.class::isInstance)
                .map(AbilityAction.class::cast).toList();
        assertEquals(Set.of(Ability.values()), magic.stream().map(AbilityAction::ability).collect(Collectors.toSet()));
        assertEquals(ENGINE.legalAbilityActions(state), magic);
        assertTrue(magic.stream().allMatch(action -> ENGINE.submit(state, action).accepted()));
    }

    @Test
    void onlyRoyalShieldCanAvoidStalemateAndQuietLimitStillApplies() {
        String fen = "r7/P7/8/8/8/1k6/3n4/K7 w - - 149 1";
        var state = magicGame(fen);
        var shield = castOn(state, ROYAL_SHIELD, "a1", "a7");
        assertEquals(Outcome.STALEMATE, game(fen).outcome());
        assertTrue(state.checkedKing().isEmpty());
        assertTrue(ENGINE.legalActions(state).isEmpty());
        assertEquals(Outcome.ONGOING, state.outcome());
        assertEquals(List.of(shield), ENGINE.allLegalActions(state));
        assertEquals(Outcome.QUIET_LIMIT, cast(state, shield).outcome());

        var withoutMana = seed(magicGame(fen.replace("149", "150")), new Mana(2, 5), Map.of(), Set.of());
        assertEquals(Outcome.STALEMATE, withoutMana.outcome());
    }

    @Test
    void iceFreezeCanBeTheOnlyLegalActionWithoutChangingAttackGeometry() {
        String fen = "r7/8/8/8/8/8/B1kn4/Kn6 w - - 0 1";
        var start = magicGame(fen);
        var state = seed(start, new Mana(6, 5), Map.of(id(start, "a1"), 1), Set.of());
        var freeze = castOn(state, ICE_FREEZE, "a2", "b1");
        assertEquals(Outcome.STALEMATE, game(fen).outcome());
        assertTrue(state.checkedKing().isEmpty());
        assertTrue(ENGINE.legalActions(state).isEmpty());
        assertEquals(List.of(freeze), ENGINE.allLegalActions(state));
        assertTrue(cast(state, freeze).readyPosition().magic().affects(FREEZE, id(state, "b1")));
    }

    @Test
    void checkmateWithUnchangedAttackPrecedesQuietLimitAndBareKingsStillDraw() {
        var mate = magicGame("7b/8/8/8/8/1k6/3n4/K7 w - - 150 1");
        assertEquals(Outcome.CHECKMATE, mate.outcome());
        assertTrue(ENGINE.allLegalActions(mate).isEmpty());
        var bare = seed(magicGame("7k/8/8/8/8/8/8/K7 w - - 150 1"), new Mana(10, 10), Map.of(),
                Set.of(expiringWall("d4")));
        assertEquals(Outcome.BARE_KINGS, bare.outcome());
        assertTrue(ENGINE.allLegalActions(bare).isEmpty());
    }

    @Test
    void effectAndResourceSpecificFifthOccurrencePrecedesQuietLimit() {
        var start = magicGame("7k/8/8/8/4R3/8/1P6/K7 w - - 149 1");
        var action = castOn(start, ROYAL_SHIELD, "a1", "e4");
        var after = cast(start, action);
        var ready = after.readyPosition();
        var key = MagicRepetitionKey.of(ready);
        var withoutEffect = withMagic(after, new MagicState(ready.magic().mana(), ready.magic().cooldowns(), Set.of()), 1);
        var moreMana = withMagic(after, new MagicState(new Mana(4, 6), ready.magic().cooldowns(), ready.magic().effects()), 1);
        assertNotEquals(key, MagicRepetitionKey.of(withoutEffect));
        assertNotEquals(key, MagicRepetitionKey.of(moreMana));

        var tracked = new GameState(start.readyPosition(), List.of(), start.repetitions(),
                Map.of(MagicRepetitionKey.of(start.readyPosition()), 1, key, 4),
                Outcome.ONGOING, Optional.empty(), GameMode.MAGIC);
        var repeated = cast(tracked, action);
        assertEquals(5, repeated.magicRepetitionCount());
        assertEquals(150, repeated.position().quietHalfTurns());
        assertEquals(Outcome.REPETITION, repeated.outcome());
        var differentTarget = cast(tracked, castOn(start, ROYAL_SHIELD, "a1", "b2"));
        assertEquals(1, differentTarget.magicRepetitionCount());
        assertEquals(Outcome.QUIET_LIMIT, differentTarget.outcome());
    }

    private static GameState castleGame(Color color, String pieces) {
        return magicGame(pieces + (color == WHITE ? " w" : " b") + " KQkq - 0 1");
    }

    private static Effect pieceEffect(Effect.Kind kind, Color owner, PieceId target, long createdAt) {
        return new Effect(kind, owner, new Effect.PieceTarget(target), createdAt);
    }

    private static GameState seed(GameState state, Mana mana, Map<PieceId, Integer> cooldowns, Set<Effect> effects) {
        return ENGINE.newGame(withMagic(state, new MagicState(mana, cooldowns, effects), 1), GameMode.MAGIC);
    }
}
