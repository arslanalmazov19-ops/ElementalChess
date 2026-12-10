package com.elementalchess.engine.api;

import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MagicState;
import com.elementalchess.engine.model.Mana;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.ReadyPosition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.elementalchess.engine.api.ChessFixtures.*;
import static com.elementalchess.engine.model.Piece.Color.BLACK;

/** Standalone engine timing, separate from the UI acceptance protocol and from timed JUnit runs. */
public final class MagicEngineBenchmark {
    private static final int WARMUP_PER_POSITION = 4;
    private static final int SAMPLES_PER_POSITION = 60;
    private static final String MIDDLEGAME =
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";

    private MagicEngineBenchmark() {
    }

    public static void main(String[] args) {
        var middle = fixture(MIDDLEGAME);
        var scenarios = List.of(
                scenario("opening", ENGINE.newGame(GameMode.MAGIC)),
                scenario("dense middlegame", middle),
                scenario("effect-heavy", effectHeavy(middle)),
                scenario("in check", fixture("7b/8/8/8/8/1k2P3/3n4/K7 w - - 0 1")),
                scenario("endgame promotion", fixture("7k/P7/8/8/8/8/8/7K w - - 149 1")));
        for (int i = 0; i < WARMUP_PER_POSITION; i++) {
            for (var scenario : scenarios) {
                timing(scenario, i);
            }
        }
        for (var scenario : scenarios) {
            var generation = new long[SAMPLES_PER_POSITION];
            var submission = new long[SAMPLES_PER_POSITION];
            for (int i = 0; i < SAMPLES_PER_POSITION; i++) {
                var sample = timing(scenario, i);
                generation[i] = sample.generation();
                submission[i] = sample.submission();
            }
            System.out.printf(java.util.Locale.ROOT, "%s | %d legal casts | %d samples/operation | %s | %s%n",
                    scenario.name(), scenario.legalCasts(), SAMPLES_PER_POSITION, stats("generation", generation),
                    stats("submission", submission));
        }
    }

    private static Scenario scenario(String name, GameState state) {
        var legal = ENGINE.allLegalActions(state);
        var attempts = new ArrayList<Attempt>();
        legal.stream().filter(Move.class::isInstance).map(Move.class::cast)
                .filter(move -> move.promotion().isPresent()).findFirst()
                .or(() -> legal.stream().filter(Move.class::isInstance).map(Move.class::cast).findFirst())
                .ifPresent(move -> attempts.add(new Attempt(move, true)));
        legal.stream().filter(AbilityAction.class::isInstance).findFirst()
                .ifPresent(action -> attempts.add(new Attempt(action, true)));
        attempts.add(new Attempt(new Move(square("a1"), square("a1")), false));
        return new Scenario(name, state, List.copyOf(attempts), ENGINE.legalAbilityActions(state).size());
    }

    private static Sample timing(Scenario scenario, int sample) {
        var attempt = scenario.attempts().get(sample % scenario.attempts().size());
        long start = System.nanoTime();
        var legal = ENGINE.legalAbilityActions(scenario.state());
        long generated = System.nanoTime() - start;
        start = System.nanoTime();
        var submitted = ENGINE.submit(scenario.state(), attempt.action());
        long finished = System.nanoTime() - start;
        if (legal.size() != scenario.legalCasts() || submitted.accepted() != attempt.accepted()) {
            throw new IllegalStateException("Unexpected benchmark result: " + scenario.name());
        }
        return new Sample(generated, finished);
    }

    private static String stats(String label, long[] timings) {
        Arrays.sort(timings);
        int p95 = (int) Math.ceil(0.95 * timings.length) - 1;
        return String.format(java.util.Locale.ROOT, "%s p95=%.3f ms max=%.3f ms", label,
                timings[p95] / 1_000_000.0, timings[timings.length - 1] / 1_000_000.0);
    }

    private static GameState fixture(String fen) {
        return ENGINE.newGame(ReadyPosition.start(position(fen)), GameMode.MAGIC);
    }

    private static GameState effectHeavy(GameState state) {
        var ready = state.readyPosition();
        // Multiple effects from the same owner are deliberately staged for a dense synthetic workload.
        var magic = new MagicState(new Mana(9, 7), Map.of(id(state, "f3"), 3, id(state, "a6"), 2), Set.of(
                new Effect(Effect.Kind.STONE_WALL, BLACK, new Effect.CellTarget(square("c4")), 0),
                new Effect(Effect.Kind.FREEZE, BLACK, new Effect.PieceTarget(id(state, "e5")), 0),
                new Effect(Effect.Kind.SHIELD, BLACK, new Effect.PieceTarget(id(state, "b6")), 0)));
        return ENGINE.newGame(new ReadyPosition(ready.board(), ready.pieceIds(), ready.enPassantPawn(), magic, 1),
                GameMode.MAGIC);
    }

    private record Scenario(String name, GameState state, List<Attempt> attempts, int legalCasts) {
    }

    private record Attempt(Action action, boolean accepted) {
    }

    private record Sample(long generation, long submission) {
    }
}
