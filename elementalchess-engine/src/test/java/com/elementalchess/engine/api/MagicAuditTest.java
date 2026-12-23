package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.ReadyPosition;
import com.elementalchess.engine.rules.AttackDetector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.model.Ability.DOUBLE_JUMP;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class MagicAuditTest {
    @ParameterizedTest
    @EnumSource(Ability.class)
    void exactCostSinglePaymentSingleRegenerationAndStaleRequestRejection(Ability ability) {
        var opening = magicGame("6k1/7p/8/4p3/7P/2B5/4P3/KN1Q3R w - - 0 1");
        var effects = ability == Ability.SELF_THAW ? Set.of(new Effect(Effect.Kind.FREEZE, BLACK,
                new Effect.PieceTarget(id(opening, "e2")), 1)) : Set.<Effect>of();
        var start = ENGINE.newGame(withMagic(opening, new MagicState(new Mana(6, 5), Map.of(), effects), 2), GameMode.MAGIC);
        var action = ENGINE.legalAbilityActions(start).stream().filter(cast -> cast.ability() == ability)
                .findFirst().orElseThrow();
        var almost = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(ability.manaCost() - 1, 5), Map.of(), effects), 2), GameMode.MAGIC);
        rejectCast(almost, action, ABILITY_UNAVAILABLE);
        var exact = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(ability.manaCost(), 5), Map.of(), effects), 2), GameMode.MAGIC);
        var after = cast(exact, action);
        assertEquals(0, after.mana(WHITE));
        assertEquals(6, after.mana(BLACK));
        assertEquals(ability.cooldown(), after.cooldown(action.caster()));
        assertEquals(1, after.history().size());
        assertEquals(3, after.readyPosition().halfTurn());
        rejectCast(after, action, ABILITY_UNAVAILABLE);
    }

    @Test
    void doubleJumpCanDiscoverARookCheckAndCanAttackTheKingWithBothPieces() {
        var start = magicGame("4k3/7p/8/8/8/4N3/8/K3R3 w - - 0 1");
        var knight = id(start, "e3");
        var discovery = new AbilityAction(knight, DOUBLE_JUMP, square("b4"), Optional.of(square("d5")), Optional.empty());
        var discoveredCheck = cast(start, discovery);
        assertEquals(Optional.of(square("e8")), discoveredCheck.checkedKing());
        var board = new HashMap<>(discoveredCheck.position().pieces());
        board.remove(square("e1"));
        assertFalse(AttackDetector.isAttacked(board, square("e8"), WHITE));

        var doubleCheck = new AbilityAction(knight, DOUBLE_JUMP, square("f6"), Optional.of(square("d5")), Optional.empty());
        var checked = cast(start, doubleCheck);
        assertEquals(Optional.of(square("e8")), checked.checkedKing());
        for (String attacker : List.of("e1", "f6")) {
            var onlyOne = new HashMap<>(checked.position().pieces());
            onlyOne.remove(square(attacker));
            assertTrue(AttackDetector.isAttacked(onlyOne, square("e8"), WHITE));
        }
        var replies = ENGINE.allLegalActions(checked);
        assertFalse(replies.isEmpty());
        for (var reply : replies) {
            var kingMove = assertInstanceOf(Move.class, reply);
            assertEquals(square("e8"), kingMove.from());
            assertTrue(ENGINE.submit(checked, reply).accepted());
        }
    }

    @Test
    void castlingIdentityIsMeaningfulButAnInterchangeableRookIdIsNot() {
        var state = magicGame("4k3/8/8/8/8/8/R7/4K2R w K - 0 1");
        var ready = withMagic(state, state.readyPosition().magic(), 2);
        var ids = new HashMap<>(ready.pieceIds());
        ids.put(square("a2"), new PieceId(100));
        var interchangeable = new ReadyPosition(ready.board(), ids, ready.enPassantPawn(), ready.magic(), 10);
        assertEquals(MagicRepetitionKey.of(ready), MagicRepetitionKey.of(interchangeable));
        ids.put(square("h1"), new PieceId(101));
        var substitute = new ReadyPosition(ready.board(), ids, ready.enPassantPawn(), ready.magic(), 10);
        assertNotEquals(MagicRepetitionKey.of(ready), MagicRepetitionKey.of(substitute));
        assertEquals(Set.of(CastlingRight.WHITE_SHORT), MagicRepetitionKey.of(ready).board().castlingRights());
        assertTrue(MagicRepetitionKey.of(substitute).board().castlingRights().isEmpty());
        reject(ENGINE.newGame(substitute, GameMode.MAGIC), move("e1g1"));
        play(state, "e1g1");
    }

    @Test
    void enPassantIdentityCanBeRenamedButMissingIdentityMakesTheRightIneffective() {
        var state = magicGame("7k/8/8/3Pp3/8/8/8/K7 w - e6 0 1");
        var ready = withMagic(state, state.readyPosition().magic(), 2);
        var ids = new HashMap<>(ready.pieceIds());
        var renamedId = new PieceId(100);
        ids.put(square("e5"), renamedId);
        var renamed = new ReadyPosition(ready.board(), ids, Optional.of(renamedId), ready.magic(), 10);
        var missing = new ReadyPosition(ready.board(), ids, Optional.empty(), ready.magic(), 10);
        assertEquals(MagicRepetitionKey.of(ready), MagicRepetitionKey.of(renamed));
        assertNotEquals(MagicRepetitionKey.of(ready), MagicRepetitionKey.of(missing));
        reject(ENGINE.newGame(missing, GameMode.MAGIC), move("d5e6"));
        assertEquals(Optional.of(renamedId), play(ENGINE.newGame(renamed, GameMode.MAGIC), "d5e6")
                .history().getLast().capture().orElseThrow().pieceId());
    }

    @Test
    void seededPromotionByEnPassantIsIncludedInTheRepetitionKeyAndGeneration() {
        // SRS also specifies promotion during en passant. Neither color can create this rank in regular play.
        var state = magicGame("7k/3Pp3/8/8/8/8/8/K7 w - e8 0 1");
        var ready = state.readyPosition();
        var key = MagicRepetitionKey.of(ready);
        assertEquals(state.position().enPassant(), key.board().enPassant());
        var variants = List.of(Type.QUEEN, Type.ROOK, Type.BISHOP, Type.KNIGHT);
        for (var type : variants) {
            var action = new Move(square("d7"), square("e8"), type);
            assertTrue(ENGINE.allLegalActions(state).contains(action));
            var after = play(state, action);
            assertEquals(id(state, "d7"), id(after, "e8"));
            assertEquals(type, after.position().pieces().get(square("e8")).type());
            assertEquals(Optional.of(id(state, "e7")), after.history().getLast().capture().orElseThrow().pieceId());
        }
    }
}
