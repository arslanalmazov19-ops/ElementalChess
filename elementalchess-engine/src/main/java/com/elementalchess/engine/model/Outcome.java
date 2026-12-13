package com.elementalchess.engine.model;

public enum Outcome {
    ONGOING,
    CHECKMATE,
    STALEMATE,
    BARE_KINGS,
    REPETITION,
    THREEFOLD_REPETITION,
    CLAIMED_REPETITION,
    MUTUAL_AGREEMENT,
    QUIET_LIMIT,
    RESIGNATION
}
