package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.rules.AttackDetector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.api.MagicActionFixtures.*;
import static com.elementalchess.engine.api.MoveResult.Status.ILLEGAL_MOVE;
import static com.elementalchess.engine.model.Ability.DOUBLE_JUMP;
import static com.elementalchess.engine.model.Ability.FIRE_DASH;
import static com.elementalchess.engine.model.Piece.Color.BLACK;
import static com.elementalchess.engine.model.Piece.Color.WHITE;
import static org.junit.jupiter.api.Assertions.*;

class WallInteractionTest {
    @ParameterizedTest
    @CsvSource({
            "r6k/8/1R6/8/8/8/8/7K w - - 0 1, b6, a6, a8a4, a8a7",
            "1b5k/3R4/8/8/8/8/8/7K w - - 0 1, d7, c7, b8d6, b8a7",
            "1q5k/3R4/8/8/8/8/8/7K w - - 0 1, d7, c7, b8d6, b8a7",
            "1q5k/3R4/8/8/8/8/8/7K w - - 0 1, d7, d8, b8e8, b8a8"
    })
    void wallStopsSlidingMovesAndAttacksOnAndBeyondItsSquare(String fen, String rook, String wallCell,
                                                             String blocked, String clear) {
        var before = magicGame(fen);
        var after = cast(before, wall(before, rook, wallCell));
        var board = after.position();
        var walls = after.readyPosition().magic().walls();
        Square target = move(blocked).to();
        assertTrue(AttackDetector.isAttacked(board.pieces(), target, BLACK));
        assertFalse(AttackDetector.isAttacked(board.pieces(), target, BLACK, walls));
        assertFalse(AttackDetector.isAttacked(board.pieces(), square(wallCell), BLACK, walls));
        assertFalse(ENGINE.allLegalActions(after).contains(move(blocked)));
        reject(after, move(blocked));
        reject(after, move(blocked.substring(0, 2) + wallCell));
        play(after, clear);
    }

    @ParameterizedTest
    @CsvSource({"d6, e6, false", "d5, e5, true"})
    void wallStopsPawnDoubleAdvanceAndFireDashAtEitherSquare(String rook, String wallCell, boolean singleAdvanceAllowed) {
        var fen = singleAdvanceAllowed ? "k7/4p3/8/3R4/8/8/8/7K w - - 0 1"
                : "k7/4p3/3R4/8/8/8/8/7K w - - 0 1";
        var start = magicGame(fen);
        var state = cast(start, wall(start, rook, wallCell));
        reject(state, move("e7e5"));
        rejectCast(state, new AbilityAction(id(state, "e7"), FIRE_DASH, square("e5")), ILLEGAL_MOVE);
        if (singleAdvanceAllowed) {
            play(state, "e7e6");
        } else {
            reject(state, move("e7e6"));
        }
    }

    @Test
    void kingCannotMoveOntoAWallEvenWhenTheSquareIsOtherwiseSafe() {
        String fen = "4k3/8/8/8/8/7P/8/K7 b - - 0 1";
        var classical = game(fen);
        assertTrue(destinations(classical, "e8").contains("e7"));
        var base = magicGame(fen);
        var effect = new Effect(Effect.Kind.STONE_WALL, WHITE, new Effect.CellTarget(square("e7")), 0);
        var state = ENGINE.newGame(withMagic(base, new MagicState(new Mana(5, 6), Map.of(), Set.of(effect)), 1),
                GameMode.MAGIC);
        assertFalse(AttackDetector.isAttacked(state.position().pieces(), square("e7"), WHITE));
        reject(state, move("e8e7"));
    }

    @Test
    void knightsCanJumpOverWallsInOrdinaryMovesAndDoubleJump() {
        var before = magicGame("1n5k/R7/8/8/8/8/8/K7 w - - 0 1");
        var state = cast(before, wall(before, "a7", "b7"));
        play(state, "b8c6");
        cast(state, jump(state, "c6", "e5"));
    }

    @Test
    void knightsCannotLandOnAWallInOrdinaryMovesOrEitherDoubleJumpLanding() {
        var before = magicGame("1n5k/8/8/2R5/8/8/8/K7 w - - 0 1");
        var firstBlocked = cast(before, wall(before, "c5", "c6"));
        reject(firstBlocked, move("b8c6"));
        rejectCast(firstBlocked, jump(firstBlocked, "c6", "e5"), ILLEGAL_MOVE);

        var another = magicGame("1n5k/8/8/5R2/8/8/8/K7 w - - 0 1");
        var lastBlocked = cast(another, wall(another, "f5", "e5"));
        play(lastBlocked, "b8c6");
        rejectCast(lastBlocked, jump(lastBlocked, "c6", "e5"), ILLEGAL_MOVE);
    }

    @ParameterizedTest
    @CsvSource({"w, f1, e1g1", "w, b1, e1c1", "b, f8, e8g8", "b, b8, e8c8"})
    void wallBlocksAllFourCastlesIncludingARookOnlyTransitSquare(String side, String wallCell, String castle) {
        var fen = "r3k2r/8/8/8/8/8/8/R3K2R " + side + " KQkq - 0 1";
        var noWall = magicGame(fen);
        play(noWall, castle);
        var owner = noWall.position().activeColor().opponent();
        var wall = new Effect(Effect.Kind.STONE_WALL, owner, new Effect.CellTarget(square(wallCell)), 0);
        var state = ENGINE.newGame(withMagic(noWall, new MagicState(new Mana(6, 6), Map.of(), Set.of(wall)), 1),
                GameMode.MAGIC);
        reject(state, move(castle));
        var distantWall = new Effect(Effect.Kind.STONE_WALL, owner, new Effect.CellTarget(square("d4")), 0);
        var unobstructed = ENGINE.newGame(withMagic(noWall,
                new MagicState(new Mana(6, 6), Map.of(), Set.of(distantWall)), 1), GameMode.MAGIC);
        play(unobstructed, castle);
    }

    @Test
    void wallOnEnPassantCrossedSquareBlocksCaptureAndMakesRightIneffectiveForRepetition() {
        var withRight = magicGame("4k3/8/8/3Pp3/8/8/8/4K3 w - e6 0 1");
        var withoutRight = magicGame("4k3/8/8/3Pp3/8/8/8/4K3 w - - 0 1");
        play(withRight, "d5e6");
        var magic = new MagicState(new Mana(6, 5), Map.of(), Set.of(expiringWall("e6")));
        var blocked = withMagic(withRight, magic, 1);
        var absent = withMagic(withoutRight, magic, 1);
        assertEquals(MagicRepetitionKey.of(absent), MagicRepetitionKey.of(blocked));
        var state = ENGINE.newGame(blocked, GameMode.MAGIC);
        assertTrue(state.position().enPassant().isPresent());
        reject(state, move("d5e6"));
    }

    private static AbilityAction jump(GameState state, String middle, String target) {
        return new AbilityAction(id(state, "b8"), DOUBLE_JUMP, square(target), Optional.of(square(middle)), Optional.empty());
    }
}
