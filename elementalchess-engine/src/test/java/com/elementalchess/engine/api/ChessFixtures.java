package com.elementalchess.engine.api;

import com.elementalchess.engine.model.CastlingRight;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.Position.EnPassantRight;
import com.elementalchess.engine.model.Position.Square;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChessFixtures {
    static final GameEngine ENGINE = new GameEngine();

    private ChessFixtures() {
    }

    static GameState game(String fen) {
        return ENGINE.newGame(position(fen));
    }

    // Only used to set up deterministic rule fixtures.
    static Position position(String fen) {
        String[] fields = fen.split(" ");
        var pieces = new HashMap<Square, Piece>();
        String[] ranks = fields[0].split("/");
        for (int row = 0; row < ranks.length; row++) {
            int file = 0;
            for (char cell : ranks[row].toCharArray()) {
                if (Character.isDigit(cell)) {
                    file += cell - '0';
                } else {
                    Color color = Character.isUpperCase(cell) ? Color.WHITE : Color.BLACK;
                    Type type = switch (Character.toLowerCase(cell)) {
                        case 'k' -> Type.KING;
                        case 'q' -> Type.QUEEN;
                        case 'r' -> Type.ROOK;
                        case 'b' -> Type.BISHOP;
                        case 'n' -> Type.KNIGHT;
                        case 'p' -> Type.PAWN;
                        default -> throw new IllegalArgumentException("Unexpected fixture piece " + cell);
                    };
                    pieces.put(new Square(file++, 7 - row), new Piece(type, color));
                }
            }
        }

        Color active = fields[1].equals("w") ? Color.WHITE : Color.BLACK;
        var rights = EnumSet.noneOf(CastlingRight.class);
        for (char right : fields[2].toCharArray()) {
            switch (right) {
                case 'K' -> rights.add(CastlingRight.WHITE_SHORT);
                case 'Q' -> rights.add(CastlingRight.WHITE_LONG);
                case 'k' -> rights.add(CastlingRight.BLACK_SHORT);
                case 'q' -> rights.add(CastlingRight.BLACK_LONG);
                case '-' -> { }
                default -> throw new IllegalArgumentException("Unexpected fixture castling right " + right);
            }
        }
        Optional<EnPassantRight> enPassant = Optional.empty();
        if (!fields[3].equals("-")) {
            Square crossed = square(fields[3]);
            Square landing = new Square(crossed.file(), crossed.rank() - active.pawnStep());
            enPassant = Optional.of(new EnPassantRight(landing, crossed));
        }
        return new Position(pieces, active, rights, enPassant, Integer.parseInt(fields[4]));
    }

    static Square square(String notation) {
        return new Square(notation.charAt(0) - 'a', notation.charAt(1) - '1');
    }

    static PieceId id(GameState state, String notation) {
        return state.readyPosition().pieceIdAt(square(notation)).orElseThrow();
    }

    static Move move(String notation) {
        return new Move(square(notation.substring(0, 2)), square(notation.substring(2)));
    }

    static GameState play(GameState state, String... moves) {
        for (String notation : moves) {
            state = play(state, move(notation));
        }
        return state;
    }

    static GameState play(GameState state, Move move) {
        var result = ENGINE.submit(state, move);
        assertTrue(result.accepted(), () -> "Expected legal move: " + move);
        return result.state();
    }

    static void reject(GameState state, Move move) {
        Position position = state.position();
        var history = state.history();
        var repetitions = state.repetitions();
        var result = ENGINE.submit(state, move);
        assertFalse(result.accepted());
        assertEquals(MoveResult.Status.ILLEGAL_MOVE, result.status());
        assertSame(state, result.state());
        assertSame(position, result.state().position());
        assertSame(history, result.state().history());
        assertSame(repetitions, result.state().repetitions());
    }

    static Set<String> destinations(GameState state, String from) {
        return ENGINE.legalActions(state).stream()
                .map(GameEngine.MoveOption::move)
                .filter(candidate -> candidate.from().equals(square(from)))
                .map(candidate -> candidate.to().notation())
                .collect(Collectors.toSet());
    }
}
