package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;
import com.elementalchess.engine.model.Piece.Type;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position;
import com.elementalchess.engine.model.ReadyPosition;
import com.elementalchess.engine.rules.AttackDetector;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;

import static com.elementalchess.engine.api.ChessFixtures.ENGINE;
import static org.junit.jupiter.api.Assertions.*;

class RandomMagicGameTest {
    private static final long FIRST_SEED = 20261210;
    private static final int GAME_COUNT = 100;
    private static final int PLY_LIMIT = 300;

    @Test
    void randomGamesPreserveSnapshotsAndAcceptEveryGeneratedAction() {
        int totalPlies = 0;
        long totalCandidates = 0;
        int limitedGames = 0;
        var outcomes = new EnumMap<Outcome, Integer>(Outcome.class);
        for (long seed = FIRST_SEED; seed < FIRST_SEED + GAME_COUNT; seed++) {
            var random = new SplittableRandom(seed);
            var game = ENGINE.newGame(GameMode.MAGIC);
            var replay = new ArrayList<Action>();
            try {
                verifyPosition(game);
                for (int ply = 0; ply < PLY_LIMIT && game.outcome() == Outcome.ONGOING; ply++) {
                    var offered = new ArrayList<>(ENGINE.allLegalActions(game));
                    assertFalse(offered.isEmpty());
                    assertEquals(offered.size(), new HashSet<>(offered).size());
                    // Immutable board maps do not promise an iteration order across JVMs.
                    offered.sort(Comparator.comparing(RandomMagicGameTest::orderingKey));
                    Action chosen = choose(offered, random);
                    var snapshot = independentCopy(game.readyPosition());
                    var history = new ArrayList<>(game.history());
                    var classicalCounts = new HashMap<>(game.repetitions());
                    var magicCounts = new HashMap<>(game.magicRepetitions());
                    GameState selected = null;
                    for (Action candidate : offered) {
                        var result = ENGINE.submit(game, candidate);
                        assertTrue(result.accepted(), () -> "Generated action rejected: " + candidate + " (" + result.status() + ")");
                        if (candidate.equals(chosen)) {
                            selected = result.state();
                        }
                    }
                    totalCandidates += offered.size();
                    assertEquals(snapshot, game.readyPosition());
                    assertEquals(history, game.history());
                    assertEquals(classicalCounts, game.repetitions());
                    assertEquals(magicCounts, game.magicRepetitions());
                    replay.add(chosen);
                    assertNotNull(selected);
                    verifyTransition(game, selected, chosen);
                    verifyPosition(selected);
                    game = selected;
                }
                totalPlies += replay.size();
                if (game.outcome() == Outcome.ONGOING) {
                    assertEquals(PLY_LIMIT, replay.size());
                    limitedGames++;
                } else {
                    assertTrue(ENGINE.allLegalActions(game).isEmpty());
                    outcomes.merge(game.outcome(), 1, Integer::sum);
                }
            } catch (RuntimeException | AssertionError failure) {
                throw new AssertionError("seed=" + seed + ", replay=" + replay, failure);
            }
        }
        assertEquals(GAME_COUNT, limitedGames + outcomes.values().stream().mapToInt(Integer::intValue).sum());
        System.out.printf("Magic simulation: seeds %d–%d, games=%d, plies=%d, accepted candidates=%d, limit=%d, outcomes=%s%n",
                FIRST_SEED, FIRST_SEED + GAME_COUNT - 1, GAME_COUNT, totalPlies, totalCandidates, limitedGames, outcomes);
    }

    private static Action choose(List<Action> offered, SplittableRandom random) {
        // Favor casts often enough to exercise magic even when ordinary moves dominate the list.
        if (random.nextBoolean()) {
            var abilities = offered.stream().filter(AbilityAction.class::isInstance).toList();
            if (!abilities.isEmpty()) {
                return abilities.get(random.nextInt(abilities.size()));
            }
        }
        return offered.get(random.nextInt(offered.size()));
    }

    private static String orderingKey(Action action) {
        return switch (action) {
            case Move move -> "M" + move.from().notation() + move.to().notation() + move.promotion();
            case AbilityAction cast -> "A" + cast.caster().value() + cast.ability() + cast.target().notation()
                    + cast.intermediate().map(Position.Square::notation).orElse("")
                    + cast.followUp().map(Position.Square::notation).orElse("") + cast.promotion();
        };
    }

    private static ReadyPosition independentCopy(ReadyPosition before) {
        var board = before.board();
        var copiedBoard = new Position(new HashMap<>(board.pieces()), board.activeColor(), new HashSet<>(board.castlingRights()),
                board.enPassant(), board.quietHalfTurns());
        var magic = before.magic();
        var copiedMagic = new com.elementalchess.engine.model.MagicState(magic.mana(), new HashMap<>(magic.cooldowns()),
                new HashSet<>(magic.effects()));
        return new ReadyPosition(copiedBoard, new HashMap<>(before.pieceIds()), before.enPassantPawn(), copiedMagic,
                before.halfTurn());
    }

    private static void verifyPosition(GameState state) {
        var ready = state.readyPosition();
        var pieces = ready.board().pieces();
        var ids = new HashSet<>(ready.pieceIds().values());
        assertEquals(pieces.keySet(), ready.pieceIds().keySet());
        assertEquals(pieces.size(), ids.size());
        assertTrue(pieces.size() >= 2 && pieces.size() <= 32);
        for (var square : pieces.keySet()) {
            assertTrue(square.file() >= 0 && square.file() < Position.SIZE);
            assertTrue(square.rank() >= 0 && square.rank() < Position.SIZE);
        }
        for (Color color : Color.values()) {
            assertEquals(1, pieces.values().stream().filter(p -> p.color() == color && p.type() == Type.KING).count());
            assertTrue(state.mana(color) >= 0 && state.mana(color) <= Mana.MAXIMUM);
        }
        assertTrue(ids.containsAll(ready.magic().cooldowns().keySet()));
        assertTrue(ready.magic().cooldowns().values().stream().allMatch(c -> c > 0 && c <= 5));
        for (Effect effect : ready.magic().effects()) {
            long remaining = effect.expiresAt() - ready.halfTurn();
            switch (effect.kind()) {
                case SHIELD -> assertTrue(remaining >= 1 && remaining <= 3);
                case FREEZE -> {
                    assertEquals(1, remaining);
                    assertEquals(ready.board().activeColor().opponent(), effect.owner());
                }
                case STUN -> assertTrue(remaining >= 1 && remaining <= 2);
                case STONE_WALL -> fail("A game must never create terrain");
            }
            var target = assertInstanceOf(Effect.PieceTarget.class, effect.target());
            var piece = pieces.get(ready.squareOf(target.id()).orElseThrow());
            if (effect.kind() != Effect.Kind.STUN) {
                assertNotEquals(Type.KING, piece.type());
            }
            assertEquals(effect.kind() == Effect.Kind.SHIELD ? effect.owner() : effect.owner().opponent(), piece.color());
        }
        var active = ready.board().activeColor();
        var king = AttackDetector.kingSquare(pieces, active);
        assertEquals(AttackDetector.isAttacked(pieces, king, active.opponent(), ready.magic().walls())
                ? Optional.of(king) : Optional.empty(), state.checkedKing());
    }

    private static void verifyTransition(GameState before, GameState after, Action action) {
        var outgoing = before.position().activeColor();
        var incoming = outgoing.opponent();
        var cast = action instanceof AbilityAction ability ? Optional.of(ability) : Optional.<AbilityAction>empty();
        var record = after.history().getLast();
        assertEquals(action, record.action());
        assertEquals(before.history().size() + 1, after.history().size());
        assertEquals(before.readyPosition().halfTurn() + 1, after.readyPosition().halfTurn());
        assertEquals(incoming, after.position().activeColor());
        assertEquals(before.mana(outgoing) - cast.map(a -> a.ability().manaCost()).orElse(0), after.mana(outgoing));
        assertEquals(Math.min(Mana.MAXIMUM, before.mana(incoming) + (before.readyPosition().halfTurn() == 0 ? 0 : 1)), after.mana(incoming));
        var pieces = after.position().pieces();
        var king = AttackDetector.kingSquare(pieces, outgoing);
        assertFalse(AttackDetector.isAttacked(pieces, king, incoming, after.readyPosition().magic().walls()));

        var prior = before.readyPosition();
        var expected = new HashMap<PieceId, Integer>();
        for (Map.Entry<Position.Square, PieceId> entry : after.readyPosition().pieceIds().entrySet()) {
            PieceId id = entry.getValue();
            assertTrue(prior.squareOf(id).isPresent());
            int old = before.cooldown(id);
            int turns = cast.filter(a -> a.caster().equals(id)).map(a -> a.ability().cooldown())
                    .orElseGet(() -> Math.max(0, old - (pieces.get(entry.getKey()).color() == outgoing ? 1 : 0)));
            if (turns > 0) {
                expected.put(id, turns);
            }
        }
        if (record.movement().flatMap(Move::promotion).isPresent()) {
            PieceId pawn = prior.pieceIdAt(record.origin()).orElseThrow();
            expected.merge(pawn, 1, Math::max);
        }
        assertEquals(expected, after.readyPosition().magic().cooldowns());
        assertEquals(before.position().pieces().size() - (record.capture().isPresent() ? 1 : 0), pieces.size());
        int quiet = record.capture().isPresent() || (record.movement().isPresent() && record.piece().type() == Type.PAWN)
                ? 0 : before.position().quietHalfTurns() + 1;
        assertEquals(quiet, after.position().quietHalfTurns());
        assertEquals(before.magicRepetitions().values().stream().mapToInt(Integer::intValue).sum() + 1,
                after.magicRepetitions().values().stream().mapToInt(Integer::intValue).sum());
    }
}
