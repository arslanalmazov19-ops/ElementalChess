package com.elementalchess.engine.api;

public record MoveResult(GameState state, Status status) {
    public boolean accepted() {
        return status == Status.ACCEPTED;
    }

    public enum Status {
        ACCEPTED,
        ILLEGAL_MOVE,
        ABILITY_UNAVAILABLE,
        GAME_OVER
    }
}
