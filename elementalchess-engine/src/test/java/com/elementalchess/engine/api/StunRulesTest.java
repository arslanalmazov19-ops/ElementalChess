package com.elementalchess.engine.api;

import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.rules.AttackDetector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.model.Ability.PIERCING_STRIKE;
import static com.elementalchess.engine.model.Effect.Kind.*;
import static com.elementalchess.engine.model.Piece.Color.*;
import static org.junit.jupiter.api.Assertions.*;

class StunRulesTest {
    @Test
    void stunBlocksMovementAndMagicButTheRookStillAttacksAndBlocksALine() {
        var start = magicGame("k3r3/8/8/8/4R3/8/8/4K3 w - - 0 1");
        var rook = id(start, "e4");
        var effect = new Effect(STUN, BLACK, new Effect.PieceTarget(rook), 0);
        var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 5), Map.of(), Set.of(effect)), 2),
                GameMode.MAGIC);
        assertTrue(state.checkedKing().isEmpty());
        assertTrue(AttackDetector.isAttacked(state.position().pieces(), square("e7"), WHITE));
        assertEquals(java.util.List.of(AbilityStatus.Reason.STUNNED), ENGINE.inspectAbility(state, rook).orElseThrow().reasons());
        reject(state, move("e4e5"));
        rejectCast(state, castOn(state, PIERCING_STRIKE, "e4", "e8"), ABILITY_UNAVAILABLE);
        var after = play(state, "e1d1");
        assertEquals(3, after.readyPosition().halfTurn());
        assertTrue(after.readyPosition().magic().effects().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(CastlingRight.class)
    void stunDisablesCastlingForEitherParticipantWithoutRevokingRights(CastlingRight right) {
        var side = right.color() == WHITE ? "w" : "b";
        var start = magicGame("r3k2r/8/8/8/8/8/8/R3K2R " + side + " KQkq - 0 1");
        var castle = new Move(right.kingHome(), right.kingDestination());
        play(start, castle);
        for (var square : java.util.List.of(right.kingHome(), right.rookHome())) {
            var target = start.readyPosition().pieceIds().get(square);
            var effect = new Effect(STUN, right.color().opponent(), new Effect.PieceTarget(target), 0);
            var state = ENGINE.newGame(withMagic(start, new MagicState(new Mana(6, 6), Map.of(), Set.of(effect)), 2),
                    GameMode.MAGIC);
            reject(state, castle);
            assertTrue(state.position().castlingRights().contains(right));
        }
    }

    @Test
    void onlyTheActualReboundPositionDeterminesWhetherItStopsCheck() {
        var unsafe = magicGame("k7/8/8/8/4r3/8/8/1B2K3 w - - 0 1");
        var attacker = id(unsafe, "e4");
        var shield = new Effect(SHIELD, BLACK, new Effect.PieceTarget(attacker), 0);
        var state = ENGINE.newGame(withMagic(unsafe, new MagicState(new Mana(6, 5), Map.of(), Set.of(shield)), 1), GameMode.MAGIC);
        reject(state, move("b1e4"));
        assertTrue(state.readyPosition().magic().affects(SHIELD, attacker));

        var block = magicGame("k3r3/8/8/8/8/8/3R1n2/4K3 w - - 0 1");
        var target = id(block, "f2");
        var protectedKnight = new Effect(SHIELD, BLACK, new Effect.PieceTarget(target), 0);
        var opportunity = ENGINE.newGame(withMagic(block,
                new MagicState(new Mana(6, 5), Map.of(), Set.of(protectedKnight)), 1), GameMode.MAGIC);
        assertTrue(opportunity.checkedKing().isPresent());
        var defended = play(opportunity, "d2f2");
        assertEquals(id(opportunity, "d2"), id(defended, "e2"));
        assertEquals(target, id(defended, "f2"));
        assertTrue(defended.readyPosition().magic().affects(STUN, id(opportunity, "d2")));
    }
}
