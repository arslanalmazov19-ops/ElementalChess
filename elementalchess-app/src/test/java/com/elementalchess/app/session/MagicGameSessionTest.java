package com.elementalchess.app.session;

import com.elementalchess.engine.api.AbilityStatus;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.app.MagicUiScenario.*;
import static com.elementalchess.engine.model.Ability.*;
import static org.junit.jupiter.api.Assertions.*;

class MagicGameSessionTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void frozenPawnCanChooseStationaryOrMovementAndCancelWithoutDroppingShield(boolean stay) throws Exception {
        var session = new GameSession();
        var before = frozenPawn();
        load(session, before);
        session.select(at("e2"));
        assertEquals(SELF_THAW, session.abilityStatus().orElseThrow().ability());
        assertTrue(session.beginAbility());
        assertEquals(Set.of(at("e3"), at("e4")), session.abilityTargets());
        assertTrue(session.stayAction().isPresent());
        assertTrue(session.cancelAbility());
        assertSame(before, session.state());
        assertTrue(session.beginAbility());
        var action = stay ? session.stayAction().orElseThrow() : session.chooseAbilityTarget(at("e4")).getFirst();
        assertTrue(session.submit(action).accepted());
        assertTrue(session.state().readyPosition().magic().effects().isEmpty());
        assertEquals(1, session.state().history().size());
        assertEquals(!stay, session.state().history().getLast().movement().isPresent());
    }

    @Test
    void iceTargetKeepsBishopSelectedUntilTheOptionalMoveOrStayIsCommitted() throws Exception {
        var session = new GameSession();
        var before = shieldedBishop();
        load(session, before);
        session.select(at("c1"));
        assertTrue(session.beginAbility());
        assertTrue(session.cancelAbility());
        assertTrue(session.beginAbility());
        assertTrue(session.chooseAbilityTarget(at("f4")).isEmpty());
        assertTrue(session.stayAction().isPresent());
        assertTrue(session.abilityTargets().contains(at("d2")));
        session.select(at("a1"));
        assertFalse(session.selectForDrag(at("a1")));
        assertEquals(at("c1"), session.selected());
        assertTrue(session.chooseAbilityTarget(at("a2")).isEmpty());
        assertTrue(session.cancelAbility());
        assertSame(before, session.state());
        assertTrue(session.beginAbility());
        assertTrue(session.chooseAbilityTarget(at("f4")).isEmpty());
        assertTrue(session.submit(session.stayAction().orElseThrow()).accepted());
        assertTrue(session.state().history().getLast().movement().isEmpty());
        assertFalse(session.state().readyPosition().magic().affects(Kind.SHIELD, before.readyPosition().pieceIdAt(at("c1")).orElseThrow()));
    }

    private static void load(GameSession session, GameState state) throws Exception {
        var publish = GameSession.class.getDeclaredMethod("publish", GameState.class);
        publish.setAccessible(true);
        publish.invoke(session, state);
    }

    @Test
    void modeIsChosenOnlyWhenANewGameIsCreatedAndClearsTheSession() {
        var session = new GameSession();
        assertEquals(GameMode.CLASSIC, session.state().mode());
        session.select(at("e2"));
        assertFalse(session.beginAbility());
        assertTrue(session.abilityStatus().isEmpty());

        session.restart(GameMode.MAGIC);
        var original = session.state();
        assertEquals(GameMode.MAGIC, original.mode());
        assertTrue(session.submit(new Move(at("a2"), at("a3"))).accepted());
        assertTrue(session.submit(new Move(at("a7"), at("a6"))).accepted());
        session.select(at("e1"));
        assertTrue(session.beginAbility());
        assertTrue(session.submit(session.chooseAbilityTarget(at("e2")).getFirst()).accepted());
        assertFalse(session.state().readyPosition().magic().effects().isEmpty());

        session.restart();
        assertEquals(GameMode.MAGIC, session.state().mode());
        assertEquals(original.readyPosition(), session.state().readyPosition());
        assertTrue(session.state().history().isEmpty());
        assertNull(session.selected());
        assertFalse(session.casting());
        session.restart(GameMode.CLASSIC);
        assertEquals(GameMode.CLASSIC, session.state().mode());
    }

    @Test
    void allSixAbilitiesCanBePlayedFromTheNormalOpening() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        for (var turn : TURNS) {
            session.select(at(turn.from()));
            if (turn.ability() == null) {
                assertTrue(session.submit(new Move(at(turn.from()), at(turn.to()))).accepted(), turn.toString());
                continue;
            }
            var before = session.state();
            var status = session.abilityStatus().orElseThrow();
            assertEquals(turn.ability(), status.ability());
            assertTrue(session.beginAbility(), turn.toString());
            if (turn.firstLanding() != null) {
                assertTrue(session.choosingFirstLanding());
                assertTrue(session.chooseAbilityTarget(at(turn.firstLanding())).isEmpty());
                assertSame(before, session.state());
            }
            if (turn.followUp() != null) {
                assertTrue(session.chooseAbilityTarget(at(turn.to())).isEmpty());
                assertSame(before, session.state());
            }
            assertTrue(session.abilityTargets().contains(at(turn.finalCell())), turn.toString());
            var cast = session.chooseAbilityTarget(at(turn.finalCell())).getFirst();
            assertTrue(session.submitAnimated(cast).accepted());
            var actor = before.position().activeColor();
            assertEquals(before.mana(actor) - cast.ability().manaCost(), session.state().mana(actor));
            assertEquals(cast.ability().cooldown(), session.state().cooldown(cast.caster()));
            assertFalse(session.casting());
            assertNull(session.selected());
            session.animationFinished();
        }
        assertEquals(List.of(FIRE_DASH, DOUBLE_JUMP, TELEPORTATION, PIERCING_STRIKE, ROYAL_SHIELD, ICE_FREEZE),
                session.state().history().stream().flatMap(record -> record.abilityAction().stream())
                        .map(AbilityAction::ability).toList());
        assertEquals(Kind.FREEZE, session.state().readyPosition().magic().effects().iterator().next().kind());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void cancelDoubleJumpAtEitherStageClearsOnlyTheAbilitySelection(boolean pickFirst) {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        rechargeKnight(session);
        session.select(at("b1"));
        var before = session.state();
        assertTrue(session.beginAbility());
        assertFalse(session.selectForDrag(at("b1")));
        if (pickFirst) {
            assertTrue(session.chooseAbilityTarget(at("c3")).isEmpty());
            assertEquals(Optional.of(at("c3")), session.firstLanding());
        }
        assertTrue(session.cancelAbility());
        assertSame(before, session.state());
        assertFalse(session.casting());
        assertTrue(session.firstLanding().isEmpty());
        assertEquals(at("b1"), session.selected());
        assertTrue(session.beginAbility());
        assertTrue(session.choosingFirstLanding());
    }

    @Test
    void invalidTargetAndInsufficientManaDoNotChangeState() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        var opening = session.state();
        session.select(at("e2"));
        assertTrue(session.beginAbility());
        assertTrue(session.chooseAbilityTarget(at("h8")).isEmpty());
        assertTrue(session.casting());
        assertSame(opening, session.state());
        assertTrue(session.submit(session.chooseAbilityTarget(at("e4")).getFirst()).accepted());
        assertTrue(session.submit(new Move(at("a7"), at("a6"))).accepted());
        session.select(at("b1"));
        var before = session.state();
        var status = session.abilityStatus().orElseThrow();
        assertTrue(status.reasons().contains(AbilityStatus.Reason.INSUFFICIENT_MANA));
        assertFalse(session.beginAbility());
        assertSame(before, session.state());
    }

    @Test
    void animationBlocksAnOtherwiseLegalOpponentMoveUntilReleased() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        session.select(at("e2"));
        assertTrue(session.beginAbility());
        var cast = session.chooseAbilityTarget(at("e4")).getFirst();
        assertTrue(session.submitAnimated(cast).accepted());
        var after = session.state();
        var next = new Move(at("e7"), at("e5"));
        assertFalse(session.submitAnimated(next).accepted());
        assertFalse(session.submitAnimated(cast).accepted());
        assertFalse(session.selectForDrag(at("e7")));
        assertSame(after, session.state());
        session.animationFinished();
        assertTrue(session.submitAnimated(next).accepted());
        assertEquals(2, session.state().history().size());
    }

    @Test
    void resignClearsPendingSelectionAndRestartReopensPlay() {
        var session = new GameSession();
        session.restart(GameMode.MAGIC);
        var before = session.state();
        session.select(at("e2"));
        assertTrue(session.beginAbility());
        session.resign();
        assertSame(before.readyPosition(), session.state().readyPosition());
        assertEquals(Outcome.RESIGNATION, session.state().outcome());
        assertEquals(Optional.of(Color.BLACK), session.state().winner());
        assertFalse(session.casting());
        assertFalse(session.canInteract());
        session.restart();
        assertTrue(session.canInteract());
    }

    private static void rechargeKnight(GameSession session) {
        for (var move : List.of("a2a3", "a7a6", "h2h3", "h7h6")) {
            assertTrue(session.submit(new Move(at(move.substring(0, 2)), at(move.substring(2)))).accepted());
        }
    }
}
