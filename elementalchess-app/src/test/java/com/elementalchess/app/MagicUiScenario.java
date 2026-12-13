package com.elementalchess.app;

import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.Square;
import com.elementalchess.engine.model.ReadyPosition;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.elementalchess.engine.model.Ability.*;
import static com.elementalchess.engine.model.Piece.Color.*;
import static com.elementalchess.engine.model.Piece.Type.*;

public final class MagicUiScenario {
    public static final List<Turn> TURNS = List.of(
            new Turn("e2", "e4", FIRE_DASH, null), move("d7", "d5"),
            move("h2", "h3"), move("b7", "b5"),
            move("a2", "a3"), new Turn("b8", "d4", DOUBLE_JUMP, "c6"),
            move("g2", "g3"), move("a7", "a5"),
            move("b2", "b3"), move("a5", "a4"),
            new Turn("d1", "f3", TELEPORTATION, null), new Turn("a8", "a3", PIERCING_STRIKE, null),
            move("c2", "c3"), move("h7", "h6"),
            move("g3", "g4"), move("h6", "h5"),
            new Turn("e1", "e4", ROYAL_SHIELD, null), move("f7", "f6"), move("h3", "h4"), move("c7", "c6"),
            move("e4", "e5"), move("e7", "e6"), move("b3", "b4"), move("h8", "h7"),
            new Turn("f1", "b5", ICE_FREEZE, null, "g2"));

    private MagicUiScenario() {
    }

    public static Turn move(String from, String to) {
        return new Turn(from, to, null, null);
    }

    public static Square at(String cell) {
        return new Square(cell.charAt(0) - 'a', cell.charAt(1) - '1');
    }

    public static GameState frozenPawn() throws Exception {
        var board = new Position(Map.of(at("h1"), new Piece(KING, WHITE), at("h8"), new Piece(KING, BLACK),
                at("e2"), new Piece(PAWN, WHITE), at("a7"), new Piece(PAWN, BLACK)));
        var ready = ReadyPosition.start(board);
        var pawn = new Effect.PieceTarget(ready.pieceIdAt(at("e2")).orElseThrow());
        return magicFixture(ready, Set.of(new Effect(Effect.Kind.FREEZE, BLACK, pawn, 0),
                new Effect(Effect.Kind.SHIELD, WHITE, pawn, 0)));
    }

    public static GameState shieldedBishop() throws Exception {
        var board = new Position(Map.of(at("h1"), new Piece(KING, WHITE), at("h8"), new Piece(KING, BLACK),
                at("c1"), new Piece(BISHOP, WHITE), at("f4"), new Piece(PAWN, BLACK), at("a1"), new Piece(ROOK, WHITE)));
        var ready = ReadyPosition.start(board);
        var bishop = new Effect.PieceTarget(ready.pieceIdAt(at("c1")).orElseThrow());
        return magicFixture(ready, Set.of(new Effect(Effect.Kind.SHIELD, WHITE, bishop, 0)));
    }

    private static GameState magicFixture(ReadyPosition ready, Set<Effect> effects) throws Exception {
        var seed = GameEngine.class.getDeclaredMethod("newGame", ReadyPosition.class, GameMode.class);
        seed.setAccessible(true);
        return (GameState) seed.invoke(new GameEngine(), new ReadyPosition(ready.board(), ready.pieceIds(), ready.enPassantPawn(),
                new MagicState(new Mana(6, 5), Map.of(), effects), 1), GameMode.MAGIC);
    }

    public record Turn(String from, String to, Ability ability, String firstLanding, String followUp) {
        public Turn(String from, String to, Ability ability, String firstLanding) {
            this(from, to, ability, firstLanding, null);
        }

        public String finalCell() {
            return followUp == null ? to : followUp;
        }
    }
}
