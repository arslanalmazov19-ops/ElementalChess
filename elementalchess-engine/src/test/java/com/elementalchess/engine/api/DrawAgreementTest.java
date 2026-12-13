package com.elementalchess.engine.api;

import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Outcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.DrawOffers.Kind.*;
import static com.elementalchess.engine.api.MagicActionFixtures.cast;
import static com.elementalchess.engine.api.MagicActionFixtures.castOn;
import static com.elementalchess.engine.model.Ability.FIRE_DASH;
import static com.elementalchess.engine.model.Piece.Color.*;
import static org.junit.jupiter.api.Assertions.*;

class DrawAgreementTest {
    @ParameterizedTest
    @EnumSource(GameMode.class)
    void offerAndAcceptanceDoNotSpendResourcesCountPositionsOrCommitMoves(GameMode mode) {
        var opening = ENGINE.newGame(mode);
        assertSame(opening, ENGINE.offerDraw(opening, BLACK));
        var offered = ENGINE.offerDraw(opening, WHITE);
        assertEquals(Optional.of(WHITE), offered.drawOffers().pending());
        assertEquals(List.of(new DrawOffers.Event(OFFERED, WHITE)), offered.drawOffers().events());
        assertSame(opening.readyPosition(), offered.readyPosition());
        assertSame(opening.repetitions(), offered.repetitions());
        assertSame(opening.magicRepetitions(), offered.magicRepetitions());
        assertSame(opening.history(), offered.history());
        assertSame(offered, ENGINE.offerDraw(offered, WHITE));
        assertSame(offered, ENGINE.answerDraw(offered, BLACK, true));
        assertSame(offered, ENGINE.answerDraw(offered, WHITE, true));

        var awaiting = play(offered, "e2e4");
        assertSame(awaiting, ENGINE.offerDraw(awaiting, BLACK));
        assertSame(awaiting, ENGINE.answerDraw(awaiting, WHITE, false));
        var accepted = ENGINE.answerDraw(awaiting, BLACK, true);
        assertEquals(Outcome.MUTUAL_AGREEMENT, accepted.outcome());
        assertTrue(accepted.winner().isEmpty());
        assertEquals(List.of(new DrawOffers.Event(OFFERED, WHITE), new DrawOffers.Event(ACCEPTED, WHITE)),
                accepted.drawOffers().events());
        assertEquals(2, accepted.drawOffers().remaining(WHITE));
        assertTrue(accepted.drawOffers().pending().isEmpty());
        assertSame(awaiting.readyPosition(), accepted.readyPosition());
        assertSame(awaiting.history(), accepted.history());
        assertSame(awaiting.repetitions(), accepted.repetitions());
        assertSame(awaiting.magicRepetitions(), accepted.magicRepetitions());
        assertEquals(MoveResult.Status.GAME_OVER, ENGINE.submit(accepted, move("e7e5")).status());
        assertSame(accepted, ENGINE.offerDraw(accepted, BLACK));
    }

    @Test
    void explicitAndImplicitDeclinesUseSendersAllowanceAndOpposingOfferRestoresIt() {
        var offered = ENGINE.offerDraw(ENGINE.newGame(), WHITE);
        var awaiting = play(offered, "e2e4");
        var declined = ENGINE.answerDraw(awaiting, BLACK, false);
        assertSame(awaiting.readyPosition(), declined.readyPosition());
        assertEquals(DECLINED, declined.drawOffers().events().getLast().kind());
        assertEquals(1, declined.drawOffers().remaining(WHITE));
        assertEquals(2, declined.drawOffers().remaining(BLACK));

        var again = ENGINE.offerDraw(play(declined, "e7e5"), WHITE);
        var second = play(again, "g1f3");
        reject(second, move("e5e2"));
        assertEquals(Optional.of(WHITE), second.drawOffers().pending());
        var blocked = play(second, "b8c6");
        assertEquals(DECLINED_BY_MOVE, blocked.drawOffers().events().getLast().kind());
        assertEquals(0, blocked.drawOffers().remaining(WHITE));
        assertSame(blocked, ENGINE.offerDraw(blocked, WHITE));
        var counterOffer = ENGINE.offerDraw(play(blocked, "f1c4"), BLACK);
        assertEquals(2, counterOffer.drawOffers().remaining(WHITE));
        var declinedCounter = ENGINE.answerDraw(play(counterOffer, "g8f6"), WHITE, false);
        assertEquals(1, declinedCounter.drawOffers().remaining(BLACK));
        assertTrue(ENGINE.canOfferDraw(declinedCounter, WHITE));
    }

    @Test
    void abilityCommitDeclinesAndTerminalOutcomesClearAnyPendingOffer() {
        var awaiting = play(ENGINE.offerDraw(ENGINE.newGame(GameMode.MAGIC), WHITE), "e2e4");
        var dashed = cast(awaiting, castOn(awaiting, FIRE_DASH, "d7", "d5"));
        assertTrue(dashed.drawOffers().pending().isEmpty());
        assertEquals(DECLINED_BY_MOVE, dashed.drawOffers().events().getLast().kind());
        var resigned = ENGINE.resign(awaiting);
        assertTrue(resigned.drawOffers().pending().isEmpty());
        assertEquals(Outcome.RESIGNATION, resigned.outcome());
        assertEquals(2, resigned.drawOffers().remaining(WHITE));

        var almostMate = play(ENGINE.newGame(), "f2f3", "e7e5", "g2g4");
        var ended = play(ENGINE.offerDraw(almostMate, BLACK), "d8h4");
        assertEquals(Outcome.CHECKMATE, ended.outcome());
        assertTrue(ended.drawOffers().pending().isEmpty());
        assertTrue(ENGINE.newGame().drawOffers().events().isEmpty());
    }
}
