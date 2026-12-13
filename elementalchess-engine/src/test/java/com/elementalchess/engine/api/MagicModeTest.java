package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Outcome;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ABILITY_UNAVAILABLE;
import static com.elementalchess.engine.api.MoveResult.Status.GAME_OVER;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.*;
import static org.junit.jupiter.api.Assertions.*;

class MagicModeTest {
    private static final String DASH_ESCAPE = "7b/8/8/8/8/1k2P3/3n4/K7 w - - 0 1";

    @Test
    void fireDashAsOnlyCheckEscapePreventsCheckmate() {
        var classical = game(DASH_ESCAPE);
        var magic = magicGame(DASH_ESCAPE);
        var escape = new AbilityAction(id(magic, "e3"), FIRE_DASH, square("e5"));
        assertEquals(Outcome.CHECKMATE, classical.outcome());
        assertEquals(Outcome.ONGOING, magic.outcome());
        assertEquals(Optional.of(square("a1")), magic.checkedKing());
        assertTrue(ENGINE.legalActions(magic).isEmpty());
        assertEquals(List.of(escape), ENGINE.allLegalActions(magic));
        cast(magic, escape);

        var withoutMana = ENGINE.newGame(withMagic(magic,
                new MagicState(new Mana(1, 5), Map.of(), Set.of()), 0), GameMode.MAGIC);
        assertEquals(Outcome.CHECKMATE, withoutMana.outcome());
        rejectCast(withoutMana, escape, GAME_OVER);
        assertTrue(ENGINE.inspectAbility(withoutMana, escape.caster()).orElseThrow().reasons()
                .contains(AbilityStatus.Reason.GAME_OVER));
    }

    @Test
    void doubleJumpIsTheOnlyActionAvoidingStalemateWhenTheWallExpires() {
        var start = magicGame("7b/8/8/8/8/1k2N3/3n4/K7 w - - 0 1");
        var wall = expiringWall("e5");
        var ready = withMagic(start, new MagicState(new Mana(6, 5), Map.of(), Set.of(wall)), 1);
        var classic = ENGINE.newGame(ready, GameMode.CLASSIC);
        var magic = ENGINE.newGame(ready, GameMode.MAGIC);
        var escape = new AbilityAction(id(magic, "e3"), DOUBLE_JUMP, square("d4"),
                Optional.of(square("f5")), Optional.empty());
        assertEquals(Outcome.STALEMATE, classic.outcome());
        assertTrue(magic.checkedKing().isEmpty());
        assertEquals(Outcome.ONGOING, magic.outcome());
        assertTrue(ENGINE.legalActions(magic).isEmpty());
        assertEquals(ENGINE.legalAbilityActions(magic), ENGINE.allLegalActions(magic));
        assertTrue(cast(magic, escape).readyPosition().magic().walls().isEmpty());

        var withoutMana = ENGINE.newGame(withMagic(start,
                new MagicState(new Mana(3, 5), Map.of(), Set.of(wall)), 1), GameMode.MAGIC);
        assertEquals(Outcome.STALEMATE, withoutMana.outcome());
    }

    @Test
    void abilitiesStayDisabledInClassicAndUseTargetRulesInMagic() {
        var classic = ENGINE.newGame();
        assertEquals(GameMode.CLASSIC, classic.mode());
        assertTrue(ENGINE.legalAbilityActions(classic).isEmpty());
        assertEquals(20, ENGINE.allLegalActions(classic).size());
        for (String from : List.of("a1", "c1", "d1", "e1")) {
            assertTrue(ENGINE.inspectAbility(classic, id(classic, from)).orElseThrow().reasons()
                    .contains(AbilityStatus.Reason.NOT_IMPLEMENTED));
        }
        rejectCast(classic, new AbilityAction(id(classic, "e2"), FIRE_DASH, square("e4")), ABILITY_UNAVAILABLE);
        rejectCast(classic, new AbilityAction(id(classic, "a1"), PIERCING_STRIKE, square("a2")), ABILITY_UNAVAILABLE);
        rejectCast(classic, new AbilityAction(id(classic, "d1"), TELEPORTATION, square("d3")), ABILITY_UNAVAILABLE);

        var magic = ENGINE.newGame(withMagic(classic, new MagicState(new Mana(6, 5), Map.of(), Set.of()), 0), GameMode.MAGIC);
        assertEquals(GameMode.MAGIC, magic.mode());
        rejectCast(classic, castOn(classic, ICE_FREEZE, "c1", "e4"), ABILITY_UNAVAILABLE);
        rejectCast(classic, castOn(classic, ROYAL_SHIELD, "e1", "d1"), ABILITY_UNAVAILABLE);
        assertEquals(List.of(AbilityStatus.Reason.NO_LEGAL_TARGETS),
                ENGINE.inspectAbility(magic, id(magic, "c1")).orElseThrow().reasons());
        rejectCast(magic, castOn(magic, ICE_FREEZE, "c1", "e4"), ILLEGAL_MOVE);
        rejectCast(magic, castOn(magic, ROYAL_SHIELD, "e1", "e4"), ILLEGAL_MOVE);
        assertTrue(ENGINE.inspectAbility(magic, id(magic, "e1")).orElseThrow().available());
        assertTrue(ENGINE.allLegalActions(magic).contains(castOn(magic, ROYAL_SHIELD, "e1", "d1")));
        assertEquals(List.of(castOn(magic, PIERCING_STRIKE, "a1", "a7")),
                ENGINE.legalAbilityActions(magic, id(magic, "a1")));
        assertTrue(ENGINE.inspectAbility(magic, id(magic, "d1")).orElseThrow().available());
        var blackPawn = id(magic, "e7");
        assertEquals(List.of(AbilityStatus.Reason.WRONG_TURN), ENGINE.inspectAbility(magic, blackPawn).orElseThrow().reasons());
        rejectCast(magic, new AbilityAction(blackPawn, FIRE_DASH, square("e5")), ABILITY_UNAVAILABLE);
        rejectCast(magic, new AbilityAction(id(magic, "b1"), FIRE_DASH, square("e4")), ILLEGAL_MOVE);
    }

    @Test
    void magicModeAutomaticallyDrawsOnThirdEquivalentReadyState() {
        var classic = ENGINE.newGame();
        var magic = ENGINE.newGame(GameMode.MAGIC);
        assertEquals(1, magic.magicRepetitionCount());
        String[] cycle = {"g1f3", "g8f6", "f3g1", "f6g8"};
        for (int i = 0; i < 4; i++) {
            classic = play(classic, cycle);
        }
        assertEquals(Outcome.REPETITION, classic.outcome());
        for (int i = 0; i < 17; i++) {
            assertEquals(Outcome.ONGOING, magic.outcome());
            assertTrue(magic.magicRepetitionCount() < 3);
            magic = play(magic, cycle[i % cycle.length]);
        }
        assertEquals(Outcome.THREEFOLD_REPETITION, magic.outcome());
        assertEquals(3, magic.magicRepetitionCount());
        assertEquals(MoveResult.Status.GAME_OVER, ENGINE.submit(magic, move("f6g8")).status());
    }

    @Test
    void quietLimitAppliesWhenOnlyEscapeIsMagicAndCheckmateHasPrecedence() {
        var magic = magicGame(DASH_ESCAPE.replace(" 0 1", " 150 1"));
        assertEquals(Outcome.QUIET_LIMIT, magic.outcome());
        assertEquals(Optional.of(square("a1")), magic.checkedKing());
        var withoutMana = ENGINE.newGame(withMagic(magic,
                new MagicState(new Mana(1, 5), Map.of(), Set.of()), 0), GameMode.MAGIC);
        assertEquals(Outcome.CHECKMATE, withoutMana.outcome());

        var before = magicGame("4k3/8/8/8/8/8/8/1N2K3 w - - 149 1");
        var after = cast(before, new AbilityAction(id(before, "b1"), DOUBLE_JUMP, square("e4"),
                Optional.of(square("c3")), Optional.empty()));
        assertEquals(150, after.position().quietHalfTurns());
        assertEquals(Outcome.QUIET_LIMIT, after.outcome());
        assertTrue(ENGINE.allLegalActions(after).isEmpty());
    }
}
